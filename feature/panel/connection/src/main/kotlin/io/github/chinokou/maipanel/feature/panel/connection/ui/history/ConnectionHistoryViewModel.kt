package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.addressText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 历史连接面板的 ViewModel（docs/ARCHITECTURE.md §10.1）。
 *
 * 读取已保存实例并按当前实例在前排列；选中后把 id 交给 [ConnectionHistorySelection]，由登录页填充
 * 名称、地址与自动登录、记住令牌选项，面板本身不切换会话。
 */
@HiltViewModel
internal class ConnectionHistoryViewModel
    @Inject
    constructor(
        profileRepository: ProfileRepository,
        private val selection: ConnectionHistorySelection,
    ) : ViewModel() {
        /** 面板状态。 */
        val state: StateFlow<ConnectionHistoryUiState> =
            combine(
                profileRepository.profiles,
                profileRepository.currentProfileId,
            ) { profiles, currentId ->
                ConnectionHistoryUiState(
                    items =
                        profiles
                            .sortedWith(
                                compareByDescending<BackendProfile> { profile -> profile.id == currentId }
                                    .thenBy { profile -> profile.displayName },
                            ).map { profile ->
                                ConnectionHistoryItemUi(
                                    id = profile.id.value,
                                    displayName = profile.displayName,
                                    address =
                                        if (profile.isBridge) {
                                            profile.bridgeConfig?.peers?.joinToString(" · ") ?: profile.displayAddress()
                                        } else {
                                            profile.endpoint.addressText()
                                        },
                                    autoLogin = profile.autoLogin,
                                    current = profile.id == currentId,
                                    isBridge = profile.isBridge,
                                )
                            },
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ConnectionHistoryUiState(),
            )

        /** 选中实例；登录页的 ViewModel 收到事件后替换表单内容；null 表示新建连接。 */
        fun select(profileId: String?) {
            selection.select(profileId)
        }
    }
