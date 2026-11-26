package io.github.chinokou.maipanel.platform.background

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程前后台可见状态跟踪器，供统一提醒路由器决定推送应用内轻提示还是系统状态栏通知。
 */
@Singleton
internal class AppForegroundTracker
    @Inject
    constructor() {
        private val mutableForeground: MutableStateFlow<Boolean> = MutableStateFlow(false)

        val isForeground: StateFlow<Boolean> = mutableForeground.asStateFlow()

        fun setForeground(foreground: Boolean) {
            mutableForeground.value = foreground
        }
    }
