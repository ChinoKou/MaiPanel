package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 实例管理页的 ViewModel（docs/ARCHITECTURE.md §6.1）。
 */
@HiltViewModel
internal class ProfileListViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val localWriteFailed: MutableStateFlow<Boolean> = MutableStateFlow(false)

        val state: StateFlow<ProfileListUiState> =
            combine(
                profileRepository.profiles,
                profileRepository.currentProfileId,
                sessionController.state,
                localWriteFailed,
            ) { profiles, currentId, session, writeFailed ->
                ProfileListUiState(
                    items = profiles.toProfileItems(currentId = currentId, session = session),
                    localWriteFailed = writeFailed,
                    canLogout = session is SessionState.Ready,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ProfileListUiState(),
            )

        /** 切换当前实例；已经连接成功的当前实例不再重新连接，页面保持不变。 */
        fun selectProfile(id: String) {
            val item: ProfileListItem = state.value.items.firstOrNull { candidate -> candidate.id == id } ?: return
            if (sessionController.state.value is SessionState.Ready && item.isCurrent) {
                return
            }
            sessionController.selectProfileInBackground(ProfileId(id)) {
                localWriteFailed.update { true }
            }
        }

        /** 退出当前实例的登录，返回连接页。 */
        fun logout() {
            viewModelScope.launch {
                sessionController.logout()
            }
        }

        /** 关闭本机写入错误提示。 */
        fun dismissFeedback() {
            localWriteFailed.update { false }
        }
    }
