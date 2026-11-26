package io.github.chinokou.maipanel.feature.panel.home.ui.cards.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsDashboard
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsRange
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 统计卡片共用的 ViewModel（docs/ARCHITECTURE.md §11.2、§11.6）。
 *
 * 全部统计卡按同一个范围订阅这一份响应；范围切换只发起一次请求，卡片共享当前范围标签。
 */
@HiltViewModel
internal class StatisticsCardsViewModel
    @Inject
    constructor(
        private val repository: StatisticsRepository,
    ) : ViewModel() {
        private val mutableRange: MutableStateFlow<StatisticsRange> = MutableStateFlow(StatisticsRange.Last24Hours)
        private val mutableState: MutableStateFlow<ContentState<StatisticsDashboard>> = MutableStateFlow(ContentState.Loading)
        private var loadedRange: StatisticsRange? = null
        private var handledRefreshToken: Int = 0

        /** 当前统计范围。 */
        val range: StateFlow<StatisticsRange> = mutableRange.asStateFlow()

        /** 当前范围的仪表盘数据。 */
        val state: StateFlow<ContentState<StatisticsDashboard>> = mutableState.asStateFlow()

        /** 切换范围；同一范围不重复读取。 */
        fun selectRange(range: StatisticsRange) {
            if (range == mutableRange.value) {
                return
            }
            mutableRange.value = range
            load()
        }

        /** 按当前范围读取；已有同范围请求进行中时由共享仓库合并。 */
        fun refresh() {
            if (loadedRange == mutableRange.value && mutableState.value is ContentState.Content) {
                return
            }
            load()
        }

        /** 下拉刷新：同一刷新计数只处理一次，跳过内存缓存。 */
        fun onRefreshSignal(token: Int) {
            if (token == handledRefreshToken) {
                return
            }
            handledRefreshToken = token
            load(force = true)
        }

        private fun load(force: Boolean = false) {
            val range: StatisticsRange = mutableRange.value
            viewModelScope.launch {
                val result = repository.dashboard(range = range, force = force)
                if (range != mutableRange.value) {
                    return@launch
                }
                when (result) {
                    is ApiResult.Success -> {
                        loadedRange = range
                        mutableState.value = ContentState.Content(result.value)
                    }

                    is ApiResult.Failure -> {
                        val current: ContentState<StatisticsDashboard> = mutableState.value
                        mutableState.value =
                            if (current is ContentState.Content) {
                                current.copy(partialErrors = listOf(result.error))
                            } else {
                                ContentState.Failed(result.error)
                            }
                    }
                }
            }
        }
    }
