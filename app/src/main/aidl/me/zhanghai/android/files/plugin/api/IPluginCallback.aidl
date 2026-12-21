// IPluginCallback.aidl —— 插件异步动作的回调通道（插件 → 宿主）
//
// 【逻辑脉络】
// performAction() 是异步的（提取 APK/归类等可能耗时），结果通过本接口
// 回传。宿主实现方运行在宿主进程；插件在工作线程回调即可，Binder 会
// 正确跨进程传递。回调对象生命周期由 Binder 管理——宿主侧持有
// RemoteCallbackList 或强引用直到 onResult/onError。
package me.zhanghai.android.files.plugin.api;

interface IPluginCallback {
    /** 进度上报（0-100；message 可为空或人类可读的阶段描述）。 */
    void onProgress(int percent, String message);

    /** 成功结束，携带结果 JSON（结构由具体动作定义，见 API 文档）。 */
    void onResult(String json);

    /**
     * 失败结束。
     * @param code 错误码（PluginContract.ERR_* 或插件自定义负值）
     * @param message 人类可读错误描述
     */
    void onError(int code, String message);
}
