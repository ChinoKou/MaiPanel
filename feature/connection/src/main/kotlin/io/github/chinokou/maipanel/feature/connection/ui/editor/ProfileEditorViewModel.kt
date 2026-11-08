package io.github.chinokou.maipanel.feature.connection.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionConclusion
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.connection.domain.EndpointInput
import io.github.chinokou.maipanel.feature.connection.domain.EndpointParseResult
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.ui.model.addressText
import io.github.chinokou.maipanel.feature.connection.ui.model.toUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * 实例编辑页的 ViewModel（docs/ARCHITECTURE.md §6.1 第 2 条、§6.7）。
 *
 * 页面负责连接信息（名称、地址、访问令牌）与测试连接。"测试连接"处理未保存的输入：先经本地网络门禁，
 * 再用匿名会话执行 health 与版本协商；证书不受信任时显示指纹，确认后以 `PinnedCertificate` 保存并重新
 * 测试。明文端点在使用前要求确认。保存经 [ProfileRepository.save]，本机档案、连接凭证与当前项在会话
 * 互斥量中一起写入；写入失败分步表达，页面保留输入并沿用已经固定的实例 id。
 *
 * 服务器维护动作由 `ConnectionMaintenanceController` 在页面之外执行，Route 把它的状态合并进页面状态。
 */
@HiltViewModel(assistedFactory = ProfileEditorViewModel.Factory::class)
internal class ProfileEditorViewModel
    @AssistedInject
    constructor(
        private val profileRepository: ProfileRepository,
        private val connectionTester: ConnectionTester,
        @Assisted private val destination: ConnectionDestination.ProfileEditor,
    ) : ViewModel() {
        private val mutableLocal: MutableStateFlow<ProfileEditorUiState> =
            MutableStateFlow(
                ProfileEditorUiState(
                    isNew = destination.profileId == null,
                    loading = destination.profileId != null,
                ),
            )

        /** 实例 id：新建实例写入成功后固定下来，重试沿用同一个实例与凭证引用。 */
        private val savedProfileId: MutableStateFlow<String?> = MutableStateFlow(destination.profileId)

        /** 页面状态；维护区的可用条件随会话状态与保存进度变化。 */
        val state: StateFlow<ProfileEditorUiState> =
            combine(
                mutableLocal,
                profileRepository.currentProfileId,
                profileRepository.sessionState,
                savedProfileId,
            ) { local, currentId, session, profileId ->
                local.copy(
                    editingCurrentProfile = profileId != null && profileId == currentId?.value,
                    sessionBlockedReason = session.maintenanceBlockedReason(),
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = mutableLocal.value,
            )

        private var trustPolicy: TrustPolicy = TrustPolicy.System

        private var cleartextAcknowledged: Boolean = false

        private var pendingCertificate: PresentedCertificate? = null

        private var pendingAction: EditorPendingAction? = null

        /** 明文确认期间暂存的连接令牌；确认后继续保存。 */
        private var pendingToken: Secret? = null

        private var loadedAddress: String = ""

        private var loadedDisplayName: String = ""

        init {
            val profileId: String? = destination.profileId
            if (profileId != null) {
                viewModelScope.launch {
                    val profile: BackendProfile? = profileRepository.profile(ProfileId(profileId))
                    if (profile != null) {
                        trustPolicy = profile.trustPolicy
                        cleartextAcknowledged = profile.cleartextAcknowledged
                        loadedAddress = profile.endpoint.addressText()
                        loadedDisplayName = profile.displayName
                        val hasToken: Boolean = profileRepository.hasStoredCredential(profile.id)
                        mutableLocal.update { current ->
                            current.copy(
                                loading = false,
                                address = loadedAddress,
                                displayName = loadedDisplayName,
                                hasSavedToken = hasToken,
                                dirty = false,
                            )
                        }
                    } else {
                        mutableLocal.update { current -> current.copy(loading = false) }
                    }
                }
            }
        }

        /** 地址输入变化。 */
        fun onAddressChange(text: String) {
            mutableLocal.update { current ->
                current.copy(
                    address = text,
                    addressError = null,
                    testResult = null,
                    dirty = isDirty(address = text, displayName = current.displayName),
                )
            }
        }

        /** 显示名称输入变化。 */
        fun onDisplayNameChange(text: String) {
            mutableLocal.update { current ->
                current.copy(
                    displayName = text,
                    displayNameError = null,
                    dirty = isDirty(address = current.address, displayName = text),
                )
            }
        }

        /** 测试连接。 */
        fun testConnection() {
            val endpoint: ServerEndpoint = parseEndpoint() ?: return
            if (endpoint.scheme == Scheme.Http && !cleartextAcknowledged) {
                pendingAction = EditorPendingAction.Test
                mutableLocal.update { current -> current.copy(pendingCleartext = true) }
                return
            }
            runTest(endpoint)
        }

        /** 确认明文连接；随后继续被暂停的操作。 */
        fun confirmCleartext() {
            cleartextAcknowledged = true
            mutableLocal.update { current -> current.copy(pendingCleartext = false) }
            val action: EditorPendingAction = pendingAction ?: return
            pendingAction = null
            when (action) {
                EditorPendingAction.Test -> testConnection()
                EditorPendingAction.Save -> submit()
            }
        }

        /** 取消明文确认。 */
        fun dismissCleartext() {
            pendingAction = null
            pendingToken = null
            mutableLocal.update { current -> current.copy(pendingCleartext = false) }
        }

        /** 确认证书指纹：固定指纹后重新测试。 */
        fun confirmCertificate() {
            val certificate: PresentedCertificate = pendingCertificate ?: return
            if (!certificate.hostMatches) {
                return
            }
            trustPolicy = TrustPolicy.PinnedCertificate(certificate.sha256)
            pendingCertificate = null
            val endpoint: ServerEndpoint = parseEndpoint() ?: return
            runTest(endpoint)
        }

        /**
         * 保存实例。
         *
         * [connectionToken] 为用户在安全输入里新填的连接令牌；为空表示保留已保存的值。明文令牌不进入
         * 页面状态，只在这个调用的参数与暂存字段中以 [Secret] 形式存在。
         */
        fun save(connectionToken: Secret?) {
            pendingToken = connectionToken
            submit()
        }

        /** 重试把已经生效的连接令牌写入本机存储；不发送服务器请求。 */
        fun retryCredentialSave() {
            val id: String = savedProfileId.value ?: return
            viewModelScope.launch {
                mutableLocal.update { current -> current.copy(submitState = SubmitState.Submitting) }
                when (val result: ApiResult<Unit> = profileRepository.retryCredentialSave(ProfileId(id))) {
                    is ApiResult.Success -> {
                        pendingToken = null
                        mutableLocal.update { current ->
                            current.copy(
                                submitState = SubmitState.Succeeded,
                                credentialNotSaved = false,
                                finished = true,
                                dirty = false,
                                hasSavedToken = true,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableLocal.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                    }
                }
            }
        }

        /** 请求删除实例，等待确认。 */
        fun requestDelete() {
            if (savedProfileId.value == null) {
                return
            }
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = true) }
        }

        /** 取消删除。 */
        fun dismissDelete() {
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = false) }
        }

        /** 确认删除实例；删除集中在编辑页底部（docs/ARCHITECTURE.md §8 第 4 条）。 */
        fun confirmDelete() {
            val profileId: String = savedProfileId.value ?: return
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = false) }
            viewModelScope.launch {
                try {
                    profileRepository.delete(ProfileId(profileId))
                    mutableLocal.update { current -> current.copy(finished = true) }
                } catch (_: IOException) {
                    mutableLocal.update { current -> current.copy(localWriteFailed = true) }
                }
            }
        }

        /** 页面处理完毕一次性导航后调用。 */
        fun consumeFinished() {
            mutableLocal.update { current -> current.copy(finished = false) }
        }

        /** 关闭提示。 */
        fun dismissFeedback() {
            mutableLocal.update { current -> current.copy(localWriteFailed = false, testState = SubmitState.Idle) }
        }

        private fun submit() {
            val endpoint: ServerEndpoint = parseEndpoint() ?: return
            val name: String = mutableLocal.value.displayName.trim()
            if (name.length > MAX_DISPLAY_NAME_LENGTH) {
                mutableLocal.update { current -> current.copy(displayNameError = DisplayNameError.TooLong) }
                return
            }
            if (endpoint.scheme == Scheme.Http && !cleartextAcknowledged) {
                pendingAction = EditorPendingAction.Save
                mutableLocal.update { current -> current.copy(pendingCleartext = true) }
                return
            }
            performSave(endpoint = endpoint, displayName = name.ifEmpty { endpoint.host }, connectionToken = pendingToken)
        }

        private fun runTest(endpoint: ServerEndpoint) {
            viewModelScope.launch {
                mutableLocal.update { current -> current.copy(testState = SubmitState.Submitting, testResult = null) }
                when (
                    val result =
                        connectionTester.test(
                            endpoint = endpoint,
                            trustPolicy = trustPolicy,
                            cleartextAcknowledged = cleartextAcknowledged,
                        )
                ) {
                    is ApiResult.Success -> {
                        val conclusion: ConnectionConclusion = result.value
                        pendingCertificate =
                            (conclusion as? ConnectionConclusion.UntrustedCertificate)?.certificate
                        mutableLocal.update { current ->
                            current.copy(testState = SubmitState.Idle, testResult = conclusion.toUi())
                        }
                    }

                    is ApiResult.Failure -> {
                        pendingCertificate = null
                        mutableLocal.update { current ->
                            current.copy(testState = SubmitState.Failed(result.error))
                        }
                    }
                }
            }
        }

        private fun performSave(
            endpoint: ServerEndpoint,
            displayName: String,
            connectionToken: Secret?,
        ) {
            viewModelScope.launch {
                mutableLocal.update { current -> current.copy(submitState = SubmitState.Submitting) }
                try {
                    val outcome: ProfileSaveOutcome =
                        profileRepository.save(
                            profileId = savedProfileId.value?.let { value -> ProfileId(value) },
                            displayName = displayName,
                            endpoint = endpoint,
                            trustPolicy = trustPolicy,
                            cleartextAcknowledged = cleartextAcknowledged,
                            connectionToken = connectionToken,
                        )
                    savedProfileId.value = outcome.profile.id.value
                    pendingToken = null
                    mutableLocal.update { current ->
                        current.copy(
                            submitState = if (outcome.credentialSaveFailed) SubmitState.Idle else SubmitState.Succeeded,
                            credentialNotSaved = outcome.credentialSaveFailed,
                            finished = !outcome.credentialSaveFailed,
                            dirty = false,
                            hasSavedToken = current.hasSavedToken || connectionToken != null,
                        )
                    }
                } catch (_: IOException) {
                    mutableLocal.update { current ->
                        current.copy(submitState = SubmitState.Idle, localWriteFailed = true)
                    }
                }
            }
        }

        private fun parseEndpoint(): ServerEndpoint? =
            when (val parsed = EndpointInput.parse(mutableLocal.value.address)) {
                is EndpointParseResult.Parsed -> {
                    parsed.endpoint
                }

                is EndpointParseResult.Invalid -> {
                    mutableLocal.update { current -> current.copy(addressError = parsed.error) }
                    null
                }
            }

        private fun isDirty(
            address: String,
            displayName: String,
        ): Boolean =
            if (savedProfileId.value == null) {
                address.isNotBlank() || displayName.isNotBlank()
            } else {
                address != loadedAddress || displayName != loadedDisplayName
            }

        /** 页面之外创建本 ViewModel 的工厂（docs/ARCHITECTURE.md §10.3 第 4 条）。 */
        @AssistedFactory
        internal interface Factory {
            /** 按目的地创建实例编辑的 ViewModel。 */
            fun create(destination: ConnectionDestination.ProfileEditor): ProfileEditorViewModel
        }

        private companion object {
            /** 显示名称的本地长度限制（§11.9 第 3 条之外的本地限制）。 */
            private const val MAX_DISPLAY_NAME_LENGTH: Int = 40
        }
    }

/** 明文确认后要继续的操作。 */
internal enum class EditorPendingAction {
    /** 测试连接。 */
    Test,

    /** 保存。 */
    Save,
}

/** 会话状态到维护区不可用原因的映射；`Ready` 返回 null。 */
internal fun SessionState.maintenanceBlockedReason(): MaintenanceBlockedReason? =
    when (this) {
        is SessionState.Ready -> null

        is SessionState.SetupRequired -> MaintenanceBlockedReason.SetupRequired

        is SessionState.NeedsLogin -> MaintenanceBlockedReason.NeedsLogin

        SessionState.Connecting, SessionState.LocalNetworkPermissionRequired -> MaintenanceBlockedReason.Connecting

        SessionState.NoProfile,
        SessionState.NotMaiBot,
        is SessionState.Unreachable,
        is SessionState.Incompatible,
        -> MaintenanceBlockedReason.Unreachable
    }
