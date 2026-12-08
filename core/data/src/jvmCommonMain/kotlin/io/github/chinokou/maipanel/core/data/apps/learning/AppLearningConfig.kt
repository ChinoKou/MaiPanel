package io.github.chinokou.maipanel.core.data.apps.learning

/** 学习应用设备全局配置（`app_learning_config`）。 */
public data class AppLearningConfig(
    public val lastSection: String = DEFAULT_SECTION,
    public val expressionSortBy: String = DEFAULT_SORT_BY,
    public val expressionPageSize: Int = DEFAULT_LIST_PAGE_SIZE,
    public val expressionIncludeLegacy: Boolean = true,
    public val jargonSortBy: String = DEFAULT_SORT_BY,
    public val jargonPageSize: Int = DEFAULT_LIST_PAGE_SIZE,
    public val emojiStatusFilter: String = DEFAULT_EMOJI_STATUS,
    public val emojiSortBy: String = DEFAULT_EMOJI_SORT_BY,
    public val emojiSortOrder: String = DEFAULT_EMOJI_SORT_ORDER,
    public val emojiPageSize: Int = DEFAULT_EMOJI_PAGE_SIZE,
) {
    public companion object {
        public const val DEFAULT_SECTION: String = "expression"
        public const val DEFAULT_SORT_BY: String = "time"
        public const val DEFAULT_LIST_PAGE_SIZE: Int = 20
        public const val DEFAULT_EMOJI_STATUS: String = "adopted"
        public const val DEFAULT_EMOJI_SORT_BY: String = "register_time"
        public const val DEFAULT_EMOJI_SORT_ORDER: String = "desc"
        public const val DEFAULT_EMOJI_PAGE_SIZE: Int = 24
    }
}
