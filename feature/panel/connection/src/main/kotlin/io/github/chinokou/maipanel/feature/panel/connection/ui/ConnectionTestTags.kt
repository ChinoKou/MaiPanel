package io.github.chinokou.maipanel.feature.panel.connection.ui

/**
 * 界面测试使用的标记（docs/ARCHITECTURE.md §11.10）。
 *
 * 页面里的关键控件带一个稳定的标记，语义测试按它定位；标记不进入产品文案。
 */
internal object ConnectionTestTags {
    /** 登录页的提交按钮。 */
    const val LOGIN_SUBMIT: String = "connection-login-submit"

    /** 登录页的名称输入。 */
    const val LOGIN_NAME: String = "connection-login-name"

    /** 登录页的地址输入。 */
    const val LOGIN_ADDRESS: String = "connection-login-address"

    /** 登录页的令牌输入。 */
    const val LOGIN_TOKEN: String = "connection-login-token"

    /** 登录页的证书确认按钮。 */
    const val LOGIN_CERTIFICATE_CONFIRM: String = "connection-login-certificate-confirm"

    /** 登录页的证书取消按钮。 */
    const val LOGIN_CERTIFICATE_CANCEL: String = "connection-login-certificate-cancel"

    /** 登录页的证书重新读取按钮。 */
    const val LOGIN_CERTIFICATE_RETRY: String = "connection-login-certificate-retry"

    /** 登录页的本地网络授权按钮。 */
    const val LOGIN_LOCAL_NETWORK_ACTION: String = "connection-login-local-network-action"

    /** 登录页的查看证书按钮。 */
    const val LOGIN_VIEW_CERTIFICATE: String = "connection-login-view-certificate"

    /** 登录页的历史连接入口。 */
    const val LOGIN_HISTORY: String = "connection-login-history"

    /** 历史连接面板的新建连接入口。 */
    const val HISTORY_NEW: String = "connection-history-new"

    /** 历史连接面板中的条目；后接实例 id。 */
    const val HISTORY_ITEM_PREFIX: String = "connection-history-item-"

    /** 登录页的自动登录开关。 */
    const val LOGIN_AUTO_LOGIN: String = "connection-login-auto-login"

    /** 登录页的记住令牌开关。 */
    const val LOGIN_REMEMBER_TOKEN: String = "connection-login-remember-token"

    /** 实例编辑页的测试连接按钮。 */
    const val EDITOR_TEST: String = "connection-editor-test"

    /** 实例编辑页的地址输入。 */
    const val EDITOR_ADDRESS: String = "connection-editor-address"

    /** 实例编辑页的连接令牌输入。 */
    const val EDITOR_TOKEN: String = "connection-editor-token"

    /** 实例编辑页的删除实例按钮。 */
    const val EDITOR_DELETE: String = "connection-editor-delete"

    /** 实例编辑页的凭证未保存提示。 */
    const val EDITOR_CREDENTIAL_NOT_SAVED: String = "connection-editor-credential-not-saved"

    /** 实例编辑页的重试保存凭证按钮。 */
    const val EDITOR_RETRY_CREDENTIAL: String = "connection-editor-retry-credential"

    /** 维护区的新令牌输入。 */
    const val MAINTENANCE_TOKEN: String = "connection-maintenance-token"

    /** 维护区的更新服务器令牌按钮。 */
    const val MAINTENANCE_UPDATE: String = "connection-maintenance-update"

    /** 维护区的重置服务器令牌按钮。 */
    const val MAINTENANCE_REGENERATE: String = "connection-maintenance-regenerate"

    /** 维护区的重新运行配置向导按钮。 */
    const val MAINTENANCE_RESET: String = "connection-maintenance-reset"

    /** 维护区的继续配置向导按钮。 */
    const val MAINTENANCE_CONTINUE_SETUP: String = "connection-maintenance-continue-setup"

    /** 维护区的不可用原因说明。 */
    const val MAINTENANCE_BLOCKED: String = "connection-maintenance-blocked"

    /** 维护区的结果提示。 */
    const val MAINTENANCE_FEEDBACK: String = "connection-maintenance-feedback"

    /** 维护区的重试保存按钮。 */
    const val MAINTENANCE_RETRY_SAVE: String = "connection-maintenance-retry-save"

    /** 维护区的重新连接按钮。 */
    const val MAINTENANCE_RECONNECT: String = "connection-maintenance-reconnect"

    /** 凭证展示的复制按钮。 */
    const val CREDENTIAL_COPY: String = "connection-credential-copy"

    /** 凭证展示的已保存按钮。 */
    const val CREDENTIAL_SAVED: String = "connection-credential-saved"

    /** 凭证展示的令牌文字。 */
    const val CREDENTIAL_VALUE: String = "connection-credential-value"

    /** 实例列表项的编辑按钮；后接实例 id。 */
    const val PROFILE_EDIT_PREFIX: String = "connection-profile-edit-"

    /** 实例列表项的状态标签；后接实例 id。 */
    const val PROFILE_STATUS_PREFIX: String = "connection-profile-status-"

    /** 实例切换面板中的条目；后接实例 id。 */
    const val SWITCHER_ITEM_PREFIX: String = "connection-switcher-item-"

    /** 实例切换面板中的管理实例入口。 */
    const val SWITCHER_MANAGE_PROFILES: String = "connection-switcher-manage-profiles"

    /** 登录页模式分段：地址直连。 */
    const val LOGIN_MODE_DIRECT: String = "connection-login-mode-direct"

    /** 登录页模式分段：隧道桥接。 */
    const val LOGIN_MODE_BRIDGE: String = "connection-login-mode-bridge"

    /** 登录页隧道桥接扫码按钮。 */
    const val LOGIN_BRIDGE_SCAN: String = "connection-login-bridge-scan"

    /** 登录页隧道桥接粘贴按钮。 */
    const val LOGIN_BRIDGE_PASTE: String = "connection-login-bridge-paste"

    /** 登录页隧道桥接开始配对按钮。 */
    const val LOGIN_BRIDGE_CONFIRM: String = "connection-login-bridge-confirm"

    /** 登录页隧道桥接终止配对按钮。 */
    const val LOGIN_BRIDGE_CANCEL: String = "connection-login-bridge-cancel"

    /** 登录页隧道桥接完成登录按钮。 */
    const val LOGIN_BRIDGE_COMPLETE_LOGIN: String = "connection-login-bridge-complete-login"

    /** 实例管理页底栏退出当前登录按钮。 */
    const val PROFILE_LIST_LOGOUT: String = "connection-profile-list-logout"
}
