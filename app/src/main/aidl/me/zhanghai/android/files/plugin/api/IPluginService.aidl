// IPluginService.aidl —— 插件系统核心契约（宿主 ↔ 插件）
//
// 【逻辑脉络】
// 这是插件与宿主之间唯一的通信接口。插件 APK 实现本接口并在其
// AndroidManifest 中声明约定的 action/meta-data，宿主即可发现、绑定并调用。
//
// 通信模型：进程外 AIDL（插件跑独立进程），文件内容通过 FileProvider
// content:// URI 传递（宿主在调用前授予读写权限），不直接共享文件路径。
//
// 版本：API v1。getApiVersion() 在每次绑定后握手，宿主按兼容区间决定是否启用。
package me.zhanghai.android.files.plugin.api;

import android.net.Uri;
import android.os.Bundle;
import me.zhanghai.android.files.plugin.api.IPluginCallback;

interface IPluginService {
    /**
     * 握手：返回插件实现的契约版本（当前为 1）。
     * 宿主接受范围 [1, PluginContract.API_VERSION]；高于宿主版本时禁用插件。
     */
    int getApiVersion();

    /**
     * 插件能力自述（JSON 字符串，结构见 PluginContract.CAPABILITIES_JSON）。
     * 形如：
     * {"name":"PDF 阅读器","version":"1.0.0","capabilities":["viewer"],
     *  "mimeTypes":["application/pdf"],"actions":[...],"priority":100}
     * 宿主用它构建路由表（mime → 插件、动作 → 插件）。
     */
    String getCapabilities();

    /**
     * 打开一个文件（插件自行启动其 UI，如阅读器/播放器 Activity）。
     *
     * @param uri       FileProvider content:// URI（宿主已授予读写权限，插件
     *                  应即时消费，不要持久化 URI——授权仅覆盖本次调用）
     * @param mimeType  文件 MIME 类型（如 application/pdf）
     * @param options   可选参数（Bundle，基础类型；预留键见 PluginContract.OPT_*）
     * @return 0 = 插件已接管；负值 = 拒绝（宿主回退到系统打开）
     */
    int open(in Uri uri, String mimeType, in Bundle options);

    /**
     * 执行文件动作（如 extract_apk、classify），异步结果经 callback 回传。
     *
     * @param action   动作名（必须在 getCapabilities().actions 中声明过）
     * @param uris     目标文件的 FileProvider URI 列表（已授权读写）
     * @param callback 进度/结果/错误回调（可能跨进程，勿在其中做耗时操作）
     * @return 0 = 已受理（异步执行）；负值 = 拒绝（动作不支持/参数错误）
     */
    int performAction(String action, in List<Uri> uris, IPluginCallback callback);

    /**
     * 插件设置页 Activity 的类名（可空字符串表示无设置页）。
     * 宿主用显式 Intent 打开（插件应用上下文），不在宿主进程加载插件代码。
     */
    String getSettingsActivity();
}
