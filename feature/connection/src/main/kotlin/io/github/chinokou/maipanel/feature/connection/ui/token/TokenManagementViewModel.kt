package io.github.chinokou.maipanel.feature.connection.ui.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.domain.TokenRepository
import io.github.chinokou.maipanel.feature.connection.domain.TokenValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 访问令牌管理页的 ViewModel（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2）。
 *
 * 三个操作都要求存在已鉴权的会话，不满足时 `SessionController` 就地抛出；页面只在 `Ready` 或
 * `SetupRequired` 时显示入口。凭证展示值经 [issuedCredential] 提供，不进入 `UiState`。
 */
@HiltViewModel
internal class TokenManagementViewModel
    @Inject
    constructor(
        private val tokenRepository: TokenRepository,
        profileRepository: ProfileRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<TokenManagementUiState> = MutableStateFlow(TokenManagementUiState())

        /** 页面状态。 */
        val state: StateFlow<TokenManagementUiState> = mutableState.asStateFlow()

        /** 重新生成后的令牌；非空时页面整页显示凭证。 */
        val issuedCredential: StateFlow<Secret?> = tokenRepository.issuedCredential

        init {
            viewModelScope.launch {
                combine(
                    profileRepository.profiles,
                    profileRepository.currentProfileId,
                ) { profiles, currentId ->
                    profiles.firstOrNull { profile -> profile.id == currentId }
                }.collect { profile: BackendProfile? ->
                    mutableState.update { current -> current.copy(displayName = profile?.displayName) }
                }
            }
        }

        /** 用户修改了令牌输入；清除上一次的预校验提示。 */
        fun onNewTokenEdited() {
            mutableState.update { current -> current.copy(newTokenError = null) }
        }

        /** 提交新令牌；先做本地预校验，通过后才调用服务端。 */
        fun changeToken(text: String) {
            when (val validation: TokenValidation = tokenRepository.validate(text)) {
                is TokenValidation.Rejected -> {
                    mutableState.update { current -> current.copy(newTokenError = validation.reason) }
                }

                TokenValidation.Valid -> {
                    submit(operation = TokenOperationUi.ChangeToken) {
                        tokenRepository.changeToken(Secret.of(text))
                    }
                }
            }
        }

        /** 重新生成访问令牌。 */
        fun regenerateToken() {
            submit(operation = TokenOperationUi.Regenerate) {
                when (val result = tokenRepository.regenerateToken()) {
                    is ApiResult.Success -> ApiResult.Success(Unit)
                    is ApiResult.Failure -> result
                }
            }
        }

        /** 重置首次配置；[resetToken] 为 true 时同时换新临时令牌。 */
        fun resetSetup() {
            submit(operation = TokenOperationUi.ResetSetup) {
                tokenRepository.resetSetup(resetToken = mutableState.value.resetToken)
            }
        }

        /** 切换重置时是否换新令牌。 */
        fun onResetTokenChange(resetToken: Boolean) {
            mutableState.update { current -> current.copy(resetToken = resetToken) }
        }

        /** 凭证已保存：清除展示值。 */
        fun onCredentialSaved() {
            tokenRepository.clearIssuedCredential()
        }

        /** 关闭提示。 */
        fun dismissFeedback() {
            mutableState.update { current -> current.copy(submitState = SubmitState.Idle, lastOperation = null) }
        }

        override fun onCleared() {
            tokenRepository.clearIssuedCredential()
        }

        private fun submit(
            operation: TokenOperationUi,
            action: suspend () -> ApiResult<Unit>,
        ) {
            viewModelScope.launch {
                mutableState.update { current ->
                    current.copy(submitState = SubmitState.Submitting, newTokenError = null, lastOperation = null)
                }
                when (val result: ApiResult<Unit> = action()) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(submitState = SubmitState.Idle, lastOperation = operation)
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                    }
                }
            }
        }
    }
