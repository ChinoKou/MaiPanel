package io.github.chinokou.maipanel.feature.connection.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.session.SessionController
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
 * 列表按显示名的本地化顺序排列；当前实例带状态标签。删除经 `ProfileRepository` 调用
 * `SessionController.deleteProfile`，本机写入失败时显示提示并保留列表。
 */
@HiltViewModel
internal class ProfileListViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val pendingDeleteId: MutableStateFlow<String?> = MutableStateFlow(null)
        private val localWriteFailed: MutableStateFlow<Boolean> = MutableStateFlow(false)

        /** 页面状态。 */
        val state: StateFlow<ProfileListUiState> =
            combine(
                profileRepository.profiles,
                profileRepository.currentProfileId,
                sessionController.state,
                pendingDeleteId,
                localWriteFailed,
            ) { profiles, currentId, session, deleteId, writeFailed ->
                ProfileListUiState(
                    items = profiles.toProfileItems(currentId = currentId, session = session),
                    pendingDeleteId = deleteId,
                    localWriteFailed = writeFailed,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ProfileListUiState(),
            )

        /** 切换当前实例。 */
        fun selectProfile(id: String) {
            viewModelScope.launch { sessionController.selectProfile(ProfileId(id)) }
        }

        /** 请求删除实例，等待用户确认。 */
        fun requestDelete(id: String) {
            pendingDeleteId.value = id
        }

        /** 取消删除。 */
        fun dismissDelete() {
            pendingDeleteId.value = null
        }

        /** 确认删除。 */
        fun confirmDelete() {
            val id: String = pendingDeleteId.value ?: return
            pendingDeleteId.value = null
            viewModelScope.launch {
                try {
                    profileRepository.delete(ProfileId(id))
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
