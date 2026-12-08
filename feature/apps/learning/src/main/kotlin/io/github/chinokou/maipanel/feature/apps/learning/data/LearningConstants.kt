package io.github.chinokou.maipanel.feature.apps.learning.data

/** 学习应用模块的稳定标识与运行期常量。 */
public object LearningConstants {
    public const val APP_ID: String = "learning"

    public const val MAX_TEXT_LEARNING_LENGTH: Int = 200_000
    public const val QUICK_REVIEW_BATCH_SIZE: Int = 20
    public const val QUICK_REVIEW_PREFETCH_THRESHOLD: Int = 5
    public const val REVIEW_LOGS_DEFAULT_LIMIT: Int = 100
    public const val SEARCH_DEBOUNCE_MILLIS: Long = 300L
    public const val EMOJI_POLL_INTERVAL_MILLIS: Long = 10_000L
    public const val VECTOR_POLL_INTERVAL_MILLIS: Long = 5_000L
    public const val MAX_EMOJI_UPLOAD_COUNT: Int = 20
    public const val MAX_EMOJI_PAGE_SIZE: Int = 100
    public const val DEFAULT_PREHEAT_LIMIT: Int = 100
    public const val MAX_PREHEAT_LIMIT: Int = 1_000
}
