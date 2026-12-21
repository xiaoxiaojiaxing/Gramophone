/*
 * Copyright (c) 2026 Material Files (enhance fork) contributors
 * All Rights Reserved.
 *
 * PluginContract.kt —— 插件契约常量（宿主与插件共同遵守的"协议字典"）
 *
 * 【逻辑脉络】
 * 所有硬编码的字符串约定集中在此：发现用的 action/permission、
 * meta-data 键、能力 JSON 键、错误码、可选参数键。插件开发者把
 * IPluginService.aidl / IPluginCallback.aidl 与本文件复制进自己的工程
 * 即可保持二进制与字符串层面的完全一致。
 */

package org.akanework.gramophone.plugin

object PluginContract {
    /** 当前契约版本。IPluginService.getApiVersion() 返回它；破坏性变更时 +1。 */
    const val API_VERSION = 1

    /**
     * 插件 Service 的 Intent action（宿主 <queries> 以此发现插件；
     * 插件 Service 的 intent-filter 必须声明它）。
     */
    const val ACTION_PLUGIN = "me.zhanghai.android.files.action.PLUGIN"

    /**
     * 宿主定义的签名级权限。插件 Service 必须 `android:permission` 引用它，
     * 防止任意应用绑定调用。
     */
    const val PERMISSION_PLUGIN = "me.zhanghai.android.files.permission.PLUGIN"

    // ---- AndroidManifest meta-data 键（插件 Service 节点下）----
    /** 契约版本（int）。与 getApiVersion() 双重校验。 */
    const val META_API_VERSION = "me.zhanghai.android.files.plugin.API_VERSION"
    /** 插件显示名（string，可中文）。 */
    const val META_NAME = "me.zhanghai.android.files.plugin.NAME"

    // ---- getCapabilities() JSON 的键 ----
    const val CAP_KEY_NAME = "name"
    const val CAP_KEY_VERSION = "version"
    const val CAP_KEY_CAPABILITIES = "capabilities"
    const val CAP_KEY_MIME_TYPES = "mimeTypes"
    const val CAP_KEY_ACTIONS = "actions"
    const val CAP_KEY_PRIORITY = "priority"
    const val CAP_KEY_SETTINGS = "settingsActivity"

    /** 能力类型：可作为文件查看器。 */
    const val CAP_VIEWER = "viewer"
    /** 能力类型：可对文件执行动作。 */
    const val CAP_ACTION = "action"
    /** 能力类型：可提供整页 UI（如分类管理器）。 */
    const val CAP_PAGE = "page"

    // ---- open() options Bundle 键（均为基础类型）----
    /** Long：宿主侧 Storage id（供插件展示来源，勿用于鉴权）。 */
    const val OPT_STORAGE_ID = "storage_id"
    /** String：宿主侧文件名（显示用）。 */
    const val OPT_FILE_NAME = "file_name"
    /** Long：文件大小（字节）。 */
    const val OPT_FILE_SIZE = "file_size"

    // ---- performAction() / 回调错误码（负值）----
    /** 未知错误。 */
    const val ERR_UNKNOWN = -1
    /** 动作名未声明。 */
    const val ERR_ACTION_UNSUPPORTED = -2
    /** URI 无效或无法打开。 */
    const val ERR_BAD_URI = -3
    /** 契约版本不兼容。 */
    const val ERR_VERSION = -4

    // ---- 数据面（插件 → 宿主，契约 v1 补充）----
    /**
     * 宿主数据面 Service 的 Intent action：插件 bindService 用它浏览质感文件
     * 里配置的存储空间（IPluginHostService）。
     */
    const val ACTION_PLUGIN_HOST = "me.zhanghai.android.files.action.PLUGIN_HOST"

    /**
     * 数据面 Service 的保护权限（normal 级，插件 uses-permission 引用）。
     * 宿主侧还会校验调用方是否为已注册插件（双重闸）。
     */
    const val PERMISSION_PLUGIN_HOST = "me.zhanghai.android.files.permission.PLUGIN_HOST"

    // ---- 默认偏好（打开路由的"记住选择"）----
    /** SharedPreferences 文件名：mime → 首选处理器的持久化。 */
    const val PREFS_NAME = "plugin_prefs"
    /** "记住我的选择"存的值：特定插件 id，或这些特殊值。 */
    const val HANDLER_BUILTIN = "builtin"
    const val HANDLER_SYSTEM = "system"
}
