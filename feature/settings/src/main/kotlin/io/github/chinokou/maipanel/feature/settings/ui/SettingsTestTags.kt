package io.github.chinokou.maipanel.feature.settings.ui

/**
 * 界面测试使用的标记（docs/ARCHITECTURE.md §11.10）。
 *
 * 页面里的关键控件带一个稳定的标记，语义测试按它定位；标记不进入产品文案。
 */
internal object SettingsTestTags {
    /** 应用锁开关所在的节点。 */
    const val APP_LOCK_SWITCH: String = "settings-app-lock-switch"

    /** 应用锁超时的选择。 */
    const val LOCK_TIMEOUT: String = "settings-app-lock-timeout"

    /** 设置页的外观入口。 */
    const val APPEARANCE_ROW: String = "settings-appearance"

    /** 设置页的语言入口。 */
    const val LANGUAGE_ROW: String = "settings-language"

    /** 设置页的应用锁入口。 */
    const val APP_LOCK_ROW: String = "settings-app-lock"

    /** 设置页的开发者工具入口。 */
    const val DEVELOPER_TOOLS_ROW: String = "settings-developer-tools"

    /** 语言页的一个选项。 */
    fun languageOption(name: String): String = "settings-language-$name"

    /** 主题风格分组的标题。 */
    const val THEME_STYLE_LABEL: String = "settings-theme-style-label"

    /** 动态色彩开关。 */
    const val DYNAMIC_COLOR_SWITCH: String = "settings-dynamic-color-switch"

    /** 千禧下动态色彩不可用的说明。 */
    const val DYNAMIC_COLOR_HINT: String = "settings-dynamic-color-hint"

    /** 高对比度说明。 */
    const val HIGH_CONTRAST_HINT: String = "settings-high-contrast-hint"

    /** 实例管理入口。 */
    const val INSTANCE_ROW: String = "settings-instance"

    /** 关于入口。 */
    const val ABOUT_ROW: String = "settings-about"

    /** 开源许可入口。 */
    const val LICENSE_ROW: String = "settings-about-license"

    /** 解锁失败后的说明。 */
    const val UNLOCK_FAILED: String = "settings-app-lock-unlock-failed"

    /** 项目文档入口。 */
    const val ABOUT_DOCS_ROW: String = "settings-about-docs"

    /** 许可全文的正文。 */
    const val LICENSE_TEXT_BODY: String = "settings-license-text"
}
