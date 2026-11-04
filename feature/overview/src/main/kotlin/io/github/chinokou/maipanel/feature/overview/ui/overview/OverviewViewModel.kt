package io.github.chinokou.maipanel.feature.overview.ui.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.OverviewRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 概览的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。
 *
 * 每张卡片各自读取，失败只影响该卡片。实例状态由 [statusUpdates] 驱动：页面在前台收集时立即读取一次，
 * 之后每 30 秒读取一次，离开前台时收集取消、轮询停止；ViewModel 不自行启动轮询。
 * 固定入口来自 `PreferencesStore` 与注入的 `AreaDescriptor` 集合，指向不存在区域时忽略。
 */
@HiltViewModel
internal class OverviewViewModel
    @Inject
    constructor(
        private val repository: OverviewRepository,
        private val preferencesStore: PreferencesStore,
        private val sessionController: SessionController,
        areas: Set<@JvmSuppressWildcards AreaDescriptor>,
    ) : ViewModel() {
        private val sortedAreas: List<AreaDescriptor> =
            areas.sortedWith(compareBy({ area -> area.group.ordinal }, { area -> area.id }))

        private val mutableState: MutableStateFlow<OverviewUiState> = MutableStateFlow(OverviewUiState())

        /** 页面状态。 */
        val state: StateFlow<OverviewUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                preferencesStore.preferences.collect { preferences -> applyPreferences(preferences) }
            }
            viewModelScope.launch {
                sessionController.state.collect { session -> applyCompatibility(session) }
            }
            refreshNews(force = false)
            refreshUpdateNotice()
        }

        /**
         * 实例状态的读取节奏：收集时立即读取一次，之后每 30 秒读取一次。
         *
         * 冷 Flow：每个收集方各有一份读取节奏，收集取消后不再读取。读取结果写入 [state]。
         */
        fun statusUpdates(): Flow<Unit> =
            flow {
                while (currentCoroutineContext().isActive) {
                    readStatus()
                    emit(Unit)
                    delay(STATUS_POLL_INTERVAL_MILLIS)
                }
            }

        /** 手动刷新：实例状态与公告；公告跳过服务端缓存。 */
        fun refresh() {
            viewModelScope.launch { readStatus() }
            refreshNews(force = true)
        }

        /** 打开一条公告的详情。 */
        fun openNews(entry: NewsEntry) {
            mutableState.update { state ->
                state.copy(sheet = OverviewSheet.NewsDetail(entry), sheetExpanded = false)
            }
        }

        /** 打开更新提示详情；上一次的提交结果不带到新的详情里。 */
        fun openUpdateNotice() {
            mutableState.update { state ->
                state.copy(
                    sheet = OverviewSheet.UpdateNoticeDetail,
                    sheetExpanded = false,
                    acknowledge = SubmitState.Idle,
                )
            }
        }

        /** 打开固定入口的选择与移除面板。 */
        fun openPinnedAreaPicker() {
            mutableState.update { state ->
                state.copy(sheet = OverviewSheet.PinnedAreaPicker, sheetExpanded = false)
            }
        }

        /** 切换底部面板的展开状态；切换时面板内容不离开组合。 */
        fun setSheetExpanded(expanded: Boolean) {
            mutableState.update { state -> state.copy(sheetExpanded = expanded) }
        }

        /** 关闭底部面板；上一次的提交结果随面板一起清空。 */
        fun dismissSheet() {
            mutableState.update { state ->
                state.copy(sheet = null, sheetExpanded = false, acknowledge = SubmitState.Idle)
            }
        }

        /** 在固定入口中添加或移除一个区域；面板打开期间改动立即生效。 */
        fun togglePinned(areaId: String) {
            if (sortedAreas.none { area -> area.id == areaId }) {
                return
            }
            viewModelScope.launch {
                preferencesStore.update { current ->
                    val pinnedIds: List<String> = current.pinnedAreaIds
                    current.copy(
                        pinnedAreaIds = if (areaId in pinnedIds) pinnedIds - areaId else pinnedIds + areaId,
                    )
                }
            }
        }

        /** 记录链接打开失败的结果，供页面显示提示。打开成功不产生提示。 */
        fun onLinkResult(result: LinkResult) {
            if (result == LinkResult.Opened) {
                return
            }
            mutableState.update { state -> state.copy(linkFeedback = result) }
        }

        /** 关闭链接结果提示。 */
        fun dismissLinkFeedback() {
            mutableState.update { state -> state.copy(linkFeedback = null) }
        }

        /** 关闭确认更新提示的提交结果。 */
        fun dismissAcknowledge() {
            mutableState.update { state -> state.copy(acknowledge = SubmitState.Idle) }
        }

        /**
         * 确认更新提示。
         *
         * 确认状态是服务端的全局状态，其他客户端随之不再显示这条提示；成功后卡片消失，失败时保留卡片并
         * 显示错误。
         */
        fun acknowledgeNotice() {
            if (mutableState.value.acknowledge == SubmitState.Submitting) {
                return
            }
            mutableState.update { state -> state.copy(acknowledge = SubmitState.Submitting) }
            viewModelScope.launch {
                when (val result = repository.acknowledgeUpdateNotice()) {
                    is ApiResult.Success -> {
                        mutableState.update { state ->
                            state.copy(
                                updateNotice = ContentState.Empty,
                                acknowledge = SubmitState.Succeeded,
                                sheet = null,
                                sheetExpanded = false,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { state -> state.copy(acknowledge = SubmitState.Failed(result.error)) }
                    }
                }
            }
        }

        private suspend fun readStatus() {
            when (val result = repository.instanceStatus()) {
                is ApiResult.Success -> {
                    mutableState.update { state -> state.copy(status = ContentState.Content(result.value)) }
                }

                is ApiResult.Failure -> {
                    mutableState.update { state -> state.copy(status = state.status.orFailure(result.error)) }
                }
            }
        }

        private fun refreshNews(force: Boolean) {
            viewModelScope.launch {
                when (val result = repository.news(force = force)) {
                    is ApiResult.Success -> {
                        mutableState.update { state ->
                            state.copy(
                                news =
                                    if (result.value.isEmpty()) {
                                        ContentState.Empty
                                    } else {
                                        ContentState.Content(result.value)
                                    },
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { state -> state.copy(news = state.news.orFailure(result.error)) }
                    }
                }
            }
        }

        /** 重新读取更新提示；更新提示失败后由卡片的重新加载操作调用。 */
        fun refreshUpdateNotice() {
            viewModelScope.launch {
                when (val result = repository.updateNotice()) {
                    is ApiResult.Success -> {
                        mutableState.update { state ->
                            state.copy(
                                updateNotice =
                                    result.value?.let { notice -> ContentState.Content(notice) }
                                        ?: ContentState.Empty,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { state ->
                            state.copy(updateNotice = state.updateNotice.orFailure(result.error))
                        }
                    }
                }
            }
        }

        private fun applyPreferences(preferences: AppPreferences) {
            val pinnedAreas: List<AreaDescriptor> =
                preferences.pinnedAreaIds.mapNotNull { id -> sortedAreas.firstOrNull { area -> area.id == id } }
            val availableGroups: List<AreaGroupAreas> =
                AreaGroup.entries.mapNotNull { group ->
                    val areas: List<AreaDescriptor> = sortedAreas.filter { area -> area.group == group }
                    if (areas.isEmpty()) null else AreaGroupAreas(group = group, areas = areas)
                }
            mutableState.update { state ->
                state.copy(pinnedAreas = pinnedAreas, availableGroups = availableGroups)
            }
        }

        private fun applyCompatibility(session: SessionState) {
            val ready: SessionState.Ready? = session as? SessionState.Ready
            if (ready == null) {
                mutableState.update { state -> state.copy(compatibility = null) }
                return
            }
            val verified: Boolean =
                when (ready.compatibility) {
                    CoreSupport.Supported -> {
                        true
                    }

                    CoreSupport.Unverified -> {
                        false
                    }

                    CoreSupport.BelowMinimum -> {
                        throw IllegalStateException("Ready 的兼容结论不能是 BelowMinimum（docs/ARCHITECTURE.md §6.2）")
                    }
                }
            mutableState.update { state ->
                state.copy(
                    compatibility =
                        CompatibilityUi(
                            verified = verified,
                            minSupported = CoreCompatibility.MIN_SUPPORTED.toString(),
                            maxSupported = CoreCompatibility.MAX_SUPPORTED.toString(),
                        ),
                )
            }
        }

        private companion object {
            /** 实例状态的轮询间隔：页面在前台时每 30 秒读取一次。 */
            private const val STATUS_POLL_INTERVAL_MILLIS: Long = 30_000L
        }
    }

/** 已有内容时保留旧数据并记录本次失败；没有内容时转为失败状态。 */
private fun <T> ContentState<T>.orFailure(error: ApiError): ContentState<T> =
    if (this is ContentState.Content) {
        copy(partialErrors = listOf(error))
    } else {
        ContentState.Failed(error)
    }
