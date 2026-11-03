package io.github.chinokou.maipanel.feature.connection.ui.gate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 连接状态页的 ViewModel（docs/ARCHITECTURE.md §10.1）。
 *
 * 注入 `SessionController` 与 `ProfileRepository`；页面动作只发起会话操作，状态由
 * `SessionController` 的 `StateFlow` 决定。
 */
@HiltViewModel
internal class ConnectionGateViewModel
    @Inject
    constructor(
        private val sessionController: SessionController,
        profileRepository: ProfileRepository,
    ) : ViewModel() {
        /** 页面状态。 */
        val state: StateFlow<ConnectionGateUiState> =
            combine(
                sessionController.state,
                profileRepository.profiles,
                profileRepository.currentProfileId,
            ) { session, profiles, currentId ->
                session.toGateUiState(
                    hasProfiles = profiles.isNotEmpty(),
                    currentProfileId = currentId?.value,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue =
                    sessionController.state.value.toGateUiState(
                        hasProfiles = false,
                        currentProfileId = null,
                    ),
            )

        /** 重新握手；用于本地网络授权后、连接失败后与占位说明页的重试。 */
        fun retry() {
            viewModelScope.launch { sessionController.retry() }
        }

        /** 本地网络授权的系统对话框返回后重试；授权结果由下一次门禁判定读取。 */
        fun onLocalNetworkPermissionResult() {
            retry()
        }
    }
