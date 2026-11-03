package io.github.chinokou.maipanel.feature.connection.ui

/**
 * 界面测试使用的标记（docs/ARCHITECTURE.md §11.10）。
 *
 * 页面里的关键控件带一个稳定的标记，语义测试与截图测试按它定位；标记不进入产品文案。
 */
internal object ConnectionTestTags {
    /** 登录页的提交按钮。 */
    const val LOGIN_SUBMIT: String = "connection-login-submit"

    /** 实例编辑页的测试连接按钮。 */
    const val EDITOR_TEST: String = "connection-editor-test"

    /** 实例编辑页的地址输入。 */
    const val EDITOR_ADDRESS: String = "connection-editor-address"

    /** 访问令牌管理页的修改按钮。 */
    const val TOKEN_CHANGE: String = "connection-token-change"

    /** 访问令牌管理页的重新生成按钮。 */
    const val TOKEN_REGENERATE: String = "connection-token-regenerate"

    /** 凭证展示页的复制按钮。 */
    const val CREDENTIAL_COPY: String = "connection-credential-copy"

    /** 凭证展示页的已保存按钮。 */
    const val CREDENTIAL_SAVED: String = "connection-credential-saved"

    /** 实例列表页的添加实例按钮。 */
    const val PROFILE_ADD: String = "connection-profile-add"

    /** 实例列表项的编辑按钮；后接实例 id。 */
    const val PROFILE_EDIT_PREFIX: String = "connection-profile-edit-"

    /** 实例列表项的删除按钮；后接实例 id。 */
    const val PROFILE_DELETE_PREFIX: String = "connection-profile-delete-"

    /** 实例切换面板中的条目；后接实例 id。 */
    const val SWITCHER_ITEM_PREFIX: String = "connection-switcher-item-"

    /** 实例切换面板中的访问令牌管理入口。 */
    const val SWITCHER_MANAGE_TOKEN: String = "connection-switcher-manage-token"
}
