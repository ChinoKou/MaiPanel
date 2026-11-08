package io.github.chinokou.maipanel.feature.connection.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/**
 * 实例列表页的 ViewModel（docs/ARCHITECTURE.md §6.1）。
 *
 * 列表按显示名的本地化顺序排列；当前实例带会话状态标签，只有会话 `Ready` 的当前实例显示为已连接。
 * 点击其他实例切换连接；重复点击已经连接的当前实例不改变任何状态。编辑与删除在实例编辑页完成。
 */
@HiltViewModel
internal class ProfileListViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val localWriteFailed: MutableStateFlow<Boolean> = MutableStateFlow(false)

        /** 页面状态。 */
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
            viewModelScope.launch {
                try {
                    sessionController.selectProfile(ProfileId(id))
                } catch (_: IOException) {
                    localWriteFailed.value = true
                }
            }
        }

        /** 关闭本机写入失败的提示。 */
        fun dismissFeedback() {
            localWriteFailed.value = false
        }
    }
