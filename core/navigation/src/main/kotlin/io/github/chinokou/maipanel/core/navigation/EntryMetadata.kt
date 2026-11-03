package io.github.chinokou.maipanel.core.navigation

/**
 * 条目的窗格与浮层 metadata（docs/ARCHITECTURE.md §10.3 第 2、3 条）。
 *
 * 底层是 Navigation 3 的 `Map<String, Any>`；构造器为 internal，feature 经 `MaiPanes`、
 * `MaiOverlays` 与 `destination` 生成，公开 API 不出现 `Any`。
 */
public class EntryMetadata
    internal constructor(
        @PublishedApi internal val values: Map<String, Any>,
    ) {
        /** 合并两组 metadata；同一键以后者为准。 */
        public operator fun plus(other: EntryMetadata): EntryMetadata = EntryMetadata(values + other.values)

        /** 空 metadata。 */
        public companion object {
            public val None: EntryMetadata = EntryMetadata(emptyMap())
        }
    }
