package io.github.chinokou.maipanel.core.navigation.journal

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 麦麦日志的目的地（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public sealed interface JournalDestination : Destination {
    /**
     * 日志模块的入口。
     *
     * 挂载到底栏时是顶层目的地，首页格子与全局搜索打开同一个 key；未挂载时作为普通页面压进当前顶层。
     */
    @Serializable
    public data object Journal : JournalDestination
}
