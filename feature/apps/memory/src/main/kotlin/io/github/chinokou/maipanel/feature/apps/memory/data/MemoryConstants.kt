package io.github.chinokou.maipanel.feature.apps.memory.data

/** 长期记忆应用模块的稳定标识、通知渠道与运行期常量。 */
public object MemoryConstants {
    public const val APP_ID: String = "memory"
    public const val TASK_NOTIFICATION_CHANNEL_ID: String = "app_memory_tasks"

    public const val LAUNCH_ARG_SECTION: String = "section"
    public const val LAUNCH_ARG_TASK_ID: String = "taskId"
    public const val LAUNCH_ARG_PERSON_ID: String = "personId"
    public const val LAUNCH_ARG_PARAGRAPH_HASH: String = "paragraphHash"

    public const val DEFAULT_RECORD_SEARCH_LIMIT: Int = 80
    public const val DEFAULT_TIMELINE_LIMIT: Int = 60
    public const val DEFAULT_GRAPH_NODE_LIMIT: Int = 120
    public const val DEFAULT_IMAGE_PAGE_SIZE: Int = 24
    public const val DEFAULT_POLL_INTERVAL_MILLIS: Long = 3_000L
    public const val RUNTIME_POLL_INTERVAL_MILLIS: Long = 4_000L
}
