package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 历史连接的选择通道（docs/ARCHITECTURE.md §10.1）。
 *
 * 历史连接是压在登录页之上的浮层条目，与登录页不是同一个条目；选中实例后经这里把 id 交给登录页的
 * ViewModel 填充表单。浮层关闭动画由导航场景提供，这里只传递选择结果。
 */
@Singleton
internal class ConnectionHistorySelection
    @Inject
    constructor() {
        private val mutableEvents: MutableSharedFlow<String?> =
            MutableSharedFlow(
                replay = 0,
                extraBufferCapacity = 1,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

        /** 选中实例 id 或新建连接的 null 事件。 */
        val events: SharedFlow<String?> = mutableEvents.asSharedFlow()

        /** 发出一次选择；登录页的 ViewModel 收到后替换表单内容；null 表示新建连接。 */
        fun select(profileId: String?) {
            mutableEvents.tryEmit(profileId)
        }
    }
