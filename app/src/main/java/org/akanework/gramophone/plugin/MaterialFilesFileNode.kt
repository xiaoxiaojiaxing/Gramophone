/*
 * MaterialFilesFileNode.kt —— 质感文件存储空间的 FileNode 树
 *
 * 【逻辑脉络】
 * Gramophone 的文件夹页渲染 FileNode 树（folderList 子目录 + songList 歌曲）。
 * 本文件把质感文件的存储空间映射为同一棵树：
 *
 *   MfRootNode            根包装：在 MediaStore 树旁挂一个"质感文件存储"入口
 *   ├─ MfStorageNode      每个存储空间（本地/WebDAV/OpenList…）
 *   │   └─ MfDirNode      子目录（逐级经宿主 listDirectory 展开）
 *   └─ …
 *
 * 懒加载：节点的子内容在 ensureLoaded()（挂起函数）里经 MaterialFilesBridge
 * 拉取；属性 getter 只读缓存（首次显示前由 DetailedFolderAdapter 的
 * combineTransform 在进入节点时触发加载——该处是挂起上下文，可安全等待）。
 *
 * songList 里的 MediaItem 直接带宿主授权过的 content:// URI，点击即可
 * 交给 ExoPlayer 播放（无需 MediaStore 条目）。
 */
package org.akanework.gramophone.plugin

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import uk.akane.libphonograph.items.FileNode

/** 播放器文件夹页中"质感文件存储"入口的显示名。 */
const val MF_ROOT_NAME = "质感文件存储"

/**
 * 存储树节点公共接口：children 在 ensureLoaded() 后才可见。
 */
sealed class MfNode : FileNode {
    @Volatile
    protected var loadedFolders: Map<String, FileNode> = emptyMap()

    @Volatile
    protected var loadedSongs: List<MediaItem> = emptyList()

    override val folderList: Map<String, FileNode>
        get() = loadedFolders

    override val songList: List<MediaItem>
        get() = loadedSongs

    override val albumId: Long?
        get() = null

    /** 拉取子内容（幂等；调用方为挂起上下文）。 */
    abstract suspend fun ensureLoaded(context: Context)

    /** 由宿主目录项构造子节点 / 歌曲项。 */
    protected fun childFor(context: Context, storageId: String, relPath: String, e: MaterialFilesBridge.DirEntry): Pair<String, FileNode>? =
        if (e.isDir) {
            e.name to MfDirNode(storageId, if (relPath.isEmpty()) e.name else "$relPath/${e.name}", e.name)
        } else {
            null
        }

    protected fun songFor(e: MaterialFilesBridge.DirEntry): MediaItem =
        MediaItem.Builder()
            .setMediaId("mf_file:${e.uri}")
            .setUri(e.uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(e.uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(e.name)
                    .setDisplayTitle(e.name)
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            )
            .build()

    /** 根包装节点：把"质感文件存储"挂在原始树根的 folderList 之前。 */
    class RootWrapper(private val inner: FileNode, private val mfRoot: MfNode) : FileNode {
        override val folderName: String
            get() = inner.folderName
        override val folderList: Map<String, FileNode>
            get() = linkedMapOf<String, FileNode>(MF_ROOT_NAME to mfRoot).apply { putAll(inner.folderList) }
        override val songList: List<MediaItem>
            get() = inner.songList
        override val albumId: Long?
            get() = inner.albumId
    }

    /** "质感文件存储"根节点：children = 各存储空间。 */
    class Root : MfNode() {
        override val folderName: String
            get() = MF_ROOT_NAME

        override suspend fun ensureLoaded(context: Context) {
            if (loadedFolders.isNotEmpty() || loadedSongs.isNotEmpty()) return
            val storages = MaterialFilesBridge.listStorages(context)
            loadedFolders = storages.associate { it.name to Storage(it.id, it.name) }
        }
    }

    /** 一个存储空间节点：children = 根目录内容。 */
    class Storage(private val storageId: String, override val folderName: String) : MfNode() {
        override suspend fun ensureLoaded(context: Context) {
            if (loadedFolders.isNotEmpty() || loadedSongs.isNotEmpty()) return
            val entries = MaterialFilesBridge.listDirectory(context, storageId, "")
            applyEntries(storageId, "", entries)
        }
    }

    /** 子目录节点：children = 该目录内容。 */
    class MfDirNode(
        private val storageId: String,
        private val relPath: String,
        override val folderName: String
    ) : MfNode() {
        override suspend fun ensureLoaded(context: Context) {
            if (loadedFolders.isNotEmpty() || loadedSongs.isNotEmpty()) return
            val entries = MaterialFilesBridge.listDirectory(context, storageId, relPath)
            applyEntries(storageId, relPath, entries)
        }
    }

    protected fun MfNode.applyEntries(storageId: String, relPath: String, entries: List<MaterialFilesBridge.DirEntry>) {
        val folders = linkedMapOf<String, FileNode>()
        val songs = mutableListOf<MediaItem>()
        for (e in entries) {
            if (e.isDir) {
                folders[e.name] = MfDirNode(storageId, if (relPath.isEmpty()) e.name else "$relPath/${e.name}", e.name)
            } else if (e.mimeType.startsWith("audio/") || e.name.substringAfterLast('.', "").lowercase() in AUDIO_EXT) {
                songs += songFor(e)
            }
        }
        loadedFolders = folders
        loadedSongs = songs
    }
}

private val AUDIO_EXT = setOf(
    "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma", "ape", "aiff", "dsf", "dff"
)
