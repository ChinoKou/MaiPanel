package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 首页的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.2）。
 *
 * 布局来自 [HomeLayoutRepository]；页面只投影可见应用与可见小组件。更新提示只经共享来源
 * [UpdateNoticeRepository] 读取，角标随共享状态变化，整个首页只发出一次请求。
 *
 * @param layoutRepository 布局状态来源。
 * @param updateNoticeRepository 更新提示的共享来源。
 * @param profileStore 当前实例档案。
 * @param sessionController 会话状态。
 */
@HiltViewModel
internal class HomeViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        private val updateNoticeRepository: UpdateNoticeRepository,
        private val profileStore: ProfileStore,
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<HomeUiState> = MutableStateFlow(HomeUiState())

        /** 页面状态。 */
        val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout -> applyLayout(layout) }
            }
            viewModelScope.launch {
                updateNoticeRepository.state.collect { shared -> applyUpdateNotice(shared) }
            }
            viewModelScope.launch {
                sessionController.state.collect { session ->
                    mutableState.update { state ->
                        state.copy(
                            connection =
                                if (session is SessionState.Ready) {
                                    HomeConnection.Connected
                                } else {
                                    HomeConnection.Connecting
                                },
                        )
                    }
                }
            }
            viewModelScope.launch {
                combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                    profiles.firstOrNull { profile -> profile.id == currentId }
                }.collect { profile: BackendProfile? ->
                    mutableState.update { state -> state.copy(instanceName = profile?.displayName.orEmpty()) }
                }
            }
            updateNoticeRepository.refresh()
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    moduleOrder = layout.drawerModules,
                    cards = layout.cards,
                    layoutReady = true,
                )
            }
        }

        private fun applyUpdateNotice(shared: UpdateNoticeState) {
            val hasBadge: Boolean = shared.notice is ContentState.Content
            mutableState.update { state ->
                state.copy(
                    hasNoticeBadge = hasBadge,
                    updateNoticeReady = shared.notice != ContentState.Loading,
                    updateNoticeFailed =
                        shared.notice is ContentState.Failed ||
                            (shared.notice is ContentState.Content && shared.notice.partialErrors.isNotEmpty()),
                )
            }
        }
    }
