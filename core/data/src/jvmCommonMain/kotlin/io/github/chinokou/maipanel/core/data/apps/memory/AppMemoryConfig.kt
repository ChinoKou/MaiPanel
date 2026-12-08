package io.github.chinokou.maipanel.core.data.apps.memory

/** 长期记忆应用设备全局配置（`app_memory_config`）。 */
public data class AppMemoryConfig(
    public val lastSection: String = DEFAULT_SECTION,
    public val recordIncludeInactive: Boolean = false,
    public val recordSearchLimit: Int = DEFAULT_RECORD_SEARCH_LIMIT,
    public val timelineQuickRange: String = DEFAULT_TIMELINE_RANGE,
    public val timelinePageSize: Int = DEFAULT_TIMELINE_PAGE_SIZE,
    public val graphNodeLimit: Int = DEFAULT_GRAPH_NODE_LIMIT,
    public val graphViewMode: String = DEFAULT_GRAPH_VIEW_MODE,
    public val imageSearchThreshold: Double = DEFAULT_IMAGE_SEARCH_THRESHOLD,
    public val showTuningRawToml: Boolean = false,
) {
    public companion object {
        public const val DEFAULT_SECTION: String = "search"
        public const val DEFAULT_RECORD_SEARCH_LIMIT: Int = 80
        public const val DEFAULT_TIMELINE_RANGE: String = "7d"
        public const val DEFAULT_TIMELINE_PAGE_SIZE: Int = 30
        public const val DEFAULT_GRAPH_NODE_LIMIT: Int = 120
        public const val DEFAULT_GRAPH_VIEW_MODE: String = "entity"
        public const val DEFAULT_IMAGE_SEARCH_THRESHOLD: Double = 0.72
    }
}
