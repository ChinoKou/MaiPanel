package io.github.chinokou.maipanel.core.navigation.chat

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 麦麦聊天的目的地（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public sealed interface ChatDestination : Destination {
    /**
     * 聊天模块的入口。
     *
     * 挂载到底栏时是顶层目的地，首页格子与全局搜索打开同一个 key；未挂载时作为普通页面压进当前顶层。
     */
    @Serializable
    public data object Chat : ChatDestination
}
