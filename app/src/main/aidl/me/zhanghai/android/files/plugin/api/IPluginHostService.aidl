// IPluginHostService.aidl —— 宿主向插件开放的数据面接口（插件调用宿主）
//
// 【逻辑脉络】
// 契约 v1 的补充方向：IPluginService 是"宿主→插件"，本接口是"插件→宿主"。
// 用途：插件（如音乐播放器的文件夹页）需要浏览质感文件里配置的存储空间
// （WebDAV / OpenList / SMB …）。这些路径不是本地文件系统，插件无法直接
// 访问——宿主以 FileProvider content:// URI 形式提供枚举与读取。
//
// 安全：Service 声明 PERMISSION_PLUGIN_HOST（normal），并在 onBind 后
// 校验调用方是已注册插件（声明了 ACTION_PLUGIN 的包），再做存储枚举与
// URI 前缀授权。
//
// 使用模式：
//   1. bindService(ACTION_PLUGIN_HOST) → 本接口
//   2. listStorages() 取存储清单（宿主同时对每个根 URI 做 PREFIX 授权）
//   3. listDirectory(storageId, relPath) 逐级浏览（返回的文件 URI 已可读）
//   4. 播放/读取文件：直接用返回的 content:// URI（ExoPlayer/ContentResolver）
package me.zhanghai.android.files.plugin.api;

interface IPluginHostService {
    /** 握手：数据面契约版本（当前 1）。 */
    int getApiVersion();

    /**
     * 列出质感文件中已添加的存储空间。返回 JSON 数组：
     * [{"id":"1","name":"本地存储 (localtest)","type":"local",
     *   "rootUri":"content://me.zhanghai.android.files.file_provider/..."}]
     * 调用后宿主已对每个 rootUri 做带前缀的读写授权（覆盖整个子树）。
     */
    String listStorages();

    /**
     * 浏览一个存储下的目录。返回 JSON 数组（目录在前、名称排序）：
     * [{"name":"Music","isDir":true,"size":0,"uri":"content://...","mimeType":"vnd.android.document/directory"},
     *  {"name":"a.mp3","isDir":false,"size":123,"uri":"content://...","mimeType":"audio/mpeg"}]
     *
     * @param storageId listStorages 返回的 id
     * @param relativePath 相对存储根的路径（"" = 根目录；用 / 分隔）
     */
    String listDirectory(String storageId, String relativePath);
}
