package io.github.chinokou.maipanel.feature.connection.ui.switcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.ui.profiles.toProfileItems
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 实例切换面板的 ViewModel（docs/ARCHITECTURE.md §10.2）。
 *
 * 点击条目切换实例后由 Route 关闭面板；面板底部提供管理实例入口。
 */
@HiltViewModel
internal class ProfileSwitcherViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val sessionController: SessionController,
    ) : ViewModel() {
        /** 面板状态。 */
        val state: StateFlow<ProfileSwitcherUiState> =
            combine(
                profileRepository.profiles,
                profileRepository.currentProfileId,
                sessionController.state,
            ) { profiles, currentId, session ->
                ProfileSwitcherUiState(
                    items = profiles.toProfileItems(currentId = currentId, session = session),
                    loaded = true,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ProfileSwitcherUiState(),
            )

        /** 切换到指定实例；握手结束后再关闭面板，避免面板 ViewModel 被清除时取消握手。 */
        fun selectProfile(
            id: String,
            onSelected: () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    sessionController.selectProfile(ProfileId(id))
                } finally {
                    onSelected()
                }
            }
        }
    }
