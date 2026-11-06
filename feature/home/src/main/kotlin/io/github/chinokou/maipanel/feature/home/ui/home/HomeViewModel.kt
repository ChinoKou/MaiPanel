package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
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
 * 布局来自 [HomeLayoutRepository]；更新提示只经共享来源 [UpdateNoticeRepository] 读取，角标随共享状态
 * 变化，整个首页只发出一次请求。编辑态是本地草稿：完成时写入设置，取消时丢弃草稿。
 *
 * @param layoutRepository 布局状态来源。
 * @param updateNoticeRepository 更新提示的共享来源。
 * @param editController "全部模块"页请求进入编辑态的入口。
 * @param profileStore 当前实例档案。
 * @param sessionController 会话状态。
 */
@HiltViewModel
internal class HomeViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        private val updateNoticeRepository: UpdateNoticeRepository,
        private val editController: HomeEditController,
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
            viewModelScope.launch {
                editController.requested.collect { requested ->
                    if (requested) {
                        editController.consume()
                        startEditing()
                    }
                }
            }
            updateNoticeRepository.refresh()
        }

        /** 进入编辑态；草稿从当前布局开始。 */
        fun startEditing() {
            val current: HomeUiState = mutableState.value
            if (current.edit != null) {
                return
            }
            mutableState.update { state ->
                state.copy(
                    edit =
                        HomeEditState(
                            moduleOrder = state.moduleOrder,
                            hiddenModules = state.hiddenModules,
                        ),
                )
            }
        }

        /** 取消编辑：丢弃草稿并退出。 */
        fun cancelEditing() {
            mutableState.update { state -> state.copy(edit = null) }
        }

        /** 完成编辑：把草稿写入设置并退出。 */
        fun completeEditing() {
            val draft: HomeEditState = mutableState.value.edit ?: return
            mutableState.update { state -> state.copy(edit = null) }
            viewModelScope.launch {
                layoutRepository.update { preferences ->
                    preferences.copy(
                        homeModuleIds = draft.moduleOrder.map { module -> module.id },
                        hiddenModuleIds = draft.hiddenModules.map { module -> module.id }.toSet(),
                    )
                }
            }
        }

        /** 拖动排序：把可见模块从 [from] 移到 [to]。 */
        fun moveModule(
            from: Int,
            to: Int,
        ) {
            updateDraft { draft: HomeEditState ->
                draft.copy(moduleOrder = moveItem(draft.moduleOrder, from = from, to = to))
            }
        }

        /** 上移一个模块；已经位于顶部时不变。 */
        fun moveModuleUp(moduleId: String) {
            updateDraft { draft -> draft.moveUp(moduleId) }
        }

        /** 下移一个模块；已经位于末尾时不变。 */
        fun moveModuleDown(moduleId: String) {
            updateDraft { draft -> draft.moveDown(moduleId) }
        }

        /** 在可见与隐藏之间切换一个模块。 */
        fun toggleModuleHidden(moduleId: String) {
            updateDraft { draft -> draft.toggleHidden(moduleId) }
        }

        /** 切换隐藏模块面板的展开状态。 */
        fun setHiddenPanelExpanded(expanded: Boolean) {
            updateDraft { draft -> draft.copy(hiddenPanelExpanded = expanded) }
        }

        private fun updateDraft(transform: (HomeEditState) -> HomeEditState) {
            mutableState.update { state ->
                val draft: HomeEditState = state.edit ?: return@update state
                state.copy(edit = transform(draft))
            }
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    moduleOrder = layout.drawerModules,
                    hiddenModules = layout.hiddenModules,
                    cards = layout.cards,
                    hiddenCards = layout.hiddenCards,
                )
            }
        }

        private fun applyUpdateNotice(shared: UpdateNoticeState) {
            val hasBadge: Boolean = shared.notice is ContentState.Content
            mutableState.update { state -> state.copy(hasNoticeBadge = hasBadge) }
        }
    }
