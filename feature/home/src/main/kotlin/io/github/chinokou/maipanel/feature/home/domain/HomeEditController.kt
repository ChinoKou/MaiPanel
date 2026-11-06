package io.github.chinokou.maipanel.feature.home.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 首页编辑态的跨页面入口（docs/ARCHITECTURE.md §11.2）。
 *
 * "全部模块"页的"编辑"只发出编辑请求并把导航拉回首页；编辑态本身仍由首页维护，不复制第二套编辑器。
 */
@Singleton
internal class HomeEditController
    @Inject
    constructor() {
        private val mutableRequested: MutableStateFlow<Boolean> = MutableStateFlow(false)

        /** 是否有待处理的编辑请求。 */
        val requested: StateFlow<Boolean> = mutableRequested.asStateFlow()

        /** 请求进入编辑态。 */
        fun request() {
            mutableRequested.value = true
        }

        /** 首页处理完请求后清掉它。 */
        fun consume() {
            mutableRequested.value = false
        }
    }
