/*
 * MaterialFilesBridge.kt —— 质感文件增强版数据面桥（插件 → 宿主）
 *
 * 【逻辑脉络】
 * 播放器的文件夹页需要浏览质感文件里配置的存储空间（WebDAV / OpenList / SMB…）。
 * 这些路径由宿主的文件系统体系承载，播放器经 IPluginHostService（AIDL）调用
 * 宿主枚举：listStorages / listDirectory。宿主在 listStorages 时已对每个
 * 存储根做带前缀的 content:// 授权，返回的文件 URI 可直接交给 ExoPlayer。
 *
 * 线程模型：全部方法在 Dispatchers.IO 上执行（可能触达网络存储）；结果缓存
 * 于内存（存储清单会话级缓存，目录列表由节点对象持有）。
 * 绑定失败/宿主未安装时返回空数据——播放器作为独立应用仍可正常使用本地库。
 */
package org.akanework.gramophone.plugin

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.plugin.api.IPluginHostService
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

object MaterialFilesBridge {
    private const val TAG = "MFHostBridge"

    /** 一个质感文件存储空间的根。 */
    data class StorageEntry(
        val id: String,
        val name: String,
        val type: String,
        val rootUri: Uri
    )

    /** 目录下的一项（目录或音频文件）。 */
    data class DirEntry(
        val name: String,
        val isDir: Boolean,
        val size: Long,
        val uri: Uri,
        val mimeType: String
    )

    private var cachedStorages: List<StorageEntry>? = null

    /** 是否可能连上宿主（已安装质感文件增强版）。 */
    fun isHostAvailable(context: Context): Boolean =
        runCatching {
            context.packageManager.resolveService(
                Intent(PluginContract.ACTION_PLUGIN_HOST),
                0
            )
        }.getOrNull() != null

    /**
     * 列出全部存储空间（缓存优先）。
     * 宿主侧同时完成 URI 前缀授权——之后可直接播放返回的文件 URI。
     */
    suspend fun listStorages(context: Context): List<StorageEntry> =
        withContext(Dispatchers.IO) {
            cachedStorages?.let { return@withContext it }
            val json = call(context) { it.listStorages() } ?: return@withContext emptyList()
            val out = runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    StorageEntry(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        type = o.optString("type"),
                        rootUri = Uri.parse(o.optString("rootUri"))
                    )
                }
            }.getOrDefault(emptyList())
            if (out.isNotEmpty()) cachedStorages = out
            out
        }

    /**
     * 浏览一个存储下的目录（"" = 根）。目录在前、名称排序由宿主保证。
     */
    suspend fun listDirectory(
        context: Context,
        storageId: String,
        relativePath: String
    ): List<DirEntry> = withContext(Dispatchers.IO) {
        val json = call(context) { it.listDirectory(storageId, relativePath) }
            ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                DirEntry(
                    name = o.optString("name"),
                    isDir = o.optBoolean("isDir"),
                    size = o.optLong("size"),
                    uri = Uri.parse(o.optString("uri")),
                    mimeType = o.optString("mimeType")
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * 一次性绑定宿主服务并执行 [block]，完成后解绑。
     * bindService 是异步的：用 suspendCancellableCoroutine 包一层。
     */
    private suspend fun <T> call(
        context: Context,
        block: (IPluginHostService) -> T
    ): T? = suspendCancellableCoroutine { cont ->
        val appContext = context.applicationContext
        var connection: ServiceConnection? = null
        val cleanup = {
            connection?.let { runCatching { appContext.unbindService(it) } }
        }
        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val api = service?.let { IPluginHostService.Stub.asInterface(it) }
                if (api == null) {
                    cleanup()
                    if (cont.isActive) cont.resume(null)
                    return
                }
                // 握手 + 调用都在 Binder 线程（不阻塞主线程）
                Thread {
                    val result = runCatching {
                        if (api.apiVersion != 1) null else block(api)
                    }.onFailure { Log.w(TAG, "host call failed", it) }.getOrNull()
                    cleanup()
                    if (cont.isActive) cont.resume(result)
                }.start()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                cleanup()
                if (cont.isActive) cont.resume(null)
            }

            override fun onBindingDied(name: ComponentName?) {
                cleanup()
                if (cont.isActive) cont.resume(null)
            }

            override fun onNullBinding(name: ComponentName?) {
                cleanup()
                if (cont.isActive) cont.resume(null)
            }
        }
        val bound = runCatching {
            appContext.bindService(
                Intent(PluginContract.ACTION_PLUGIN_HOST).setPackage("me.zhanghai.android.files"),
                connection!!,
                Context.BIND_AUTO_CREATE
            )
        }.getOrDefault(false)
        if (!bound) {
            cleanup()
            if (cont.isActive) cont.resume(null)
        }
        cont.invokeOnCancellation { cleanup() }
    }
}
