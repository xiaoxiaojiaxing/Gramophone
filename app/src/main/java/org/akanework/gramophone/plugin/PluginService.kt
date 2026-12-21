/*
 * PluginService.kt —— Gramophone 的质感文件增强版插件契约实现
 *
 * 【逻辑脉络】
 * 宿主绑定本 Service 通过 IPluginService 协商能力（viewer，audio/＋ 通配）；
 * 打开文件走 VIEW Intent 通道（宿主前台代发，规避 BAL 限制），本服务的
 * open() 作为兼容备用。MainActivity 从 intent.data 取 content:// URI 播放。
 */
package org.akanework.gramophone.plugin

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import me.zhanghai.android.files.plugin.api.IPluginCallback
import me.zhanghai.android.files.plugin.api.IPluginService
import org.akanework.gramophone.ui.MainActivity

class PluginService : Service() {

    private val binder = object : IPluginService.Stub() {

        override fun getApiVersion(): Int = 1

        override fun getCapabilities(): String = """
            {
              "name": "Gramophone 音乐播放器",
              "version": "1.0.0",
              "capabilities": ["viewer"],
              "mimeTypes": ["audio/mpeg", "audio/mp4", "audio/flac", "audio/*"],
              "actions": [],
              "priority": 100,
              "settingsActivity": ""
            }
        """.trimIndent()

        override fun open(uri: Uri?, mimeType: String?, options: Bundle?): Int {
            if (uri == null) return -3
            val intent = Intent(this@PluginService, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = uri
                putExtra("file_name", options?.getString("file_name") ?: "")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            runCatching { startActivity(intent) }
                .onFailure { return -1 }
            return 0
        }

        override fun performAction(
            action: String?,
            uris: MutableList<Uri>?,
            callback: IPluginCallback?
        ): Int {
            callback?.onError(-2, "action not supported: $action")
            return -2
        }

        override fun getSettingsActivity(): String = ""
    }

    override fun onBind(intent: Intent?): IBinder? = binder
}
