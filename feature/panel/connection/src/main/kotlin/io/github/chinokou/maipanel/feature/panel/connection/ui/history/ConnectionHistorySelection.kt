package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 历史连接与外部扫码入口到登录页的选择通道（docs/ARCHITECTURE.md §10.1）。
 *
 * 历史连接与实例列表页把选中的实例 id 或扫码配对码交给登录页的 ViewModel 统一处理。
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

        private val mutablePairingCodeEvents: MutableSharedFlow<String> =
            MutableSharedFlow(
                replay = 0,
                extraBufferCapacity = 1,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

        /** 选中实例 id 或新建连接的 null 事件。 */
        val events: SharedFlow<String?> = mutableEvents.asSharedFlow()

        /** 外部扫码入口递交的配对码，由登录页隧道桥接标签页承接两阶段配对与登录。 */
        val pairingCodeEvents: SharedFlow<String> = mutablePairingCodeEvents.asSharedFlow()

        /** 发出一次选择；登录页的 ViewModel 收到后替换表单内容；null 表示新建连接。 */
        fun select(profileId: String?) {
            mutableEvents.tryEmit(profileId)
        }

        /** 把扫码得到的配对码转交登录页隧道桥接标签页。 */
        fun deliverPairingCode(rawCode: String) {
            mutablePairingCodeEvents.tryEmit(rawCode)
        }
    }
