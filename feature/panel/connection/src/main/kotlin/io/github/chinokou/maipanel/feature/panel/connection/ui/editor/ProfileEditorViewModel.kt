package io.github.chinokou.maipanel.feature.panel.connection.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyStore
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionConclusion
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointInput
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointParseResult
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.addressText
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.toUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.validateDisplayName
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
        private val bridgeKeyStore: BridgeKeyStore,
        @Assisted private val destination: ConnectionDestination.ProfileEditor,
    ) : ViewModel() {
        private val editingProfileId: String = destination.profileId

        private val mutableLocal: MutableStateFlow<ProfileEditorUiState> =
            MutableStateFlow(ProfileEditorUiState(loading = true))

        /** 页面状态；维护区的可用条件随会话状态与保存进度变化。 */
        val state: StateFlow<ProfileEditorUiState> =
            combine(
                mutableLocal,
                profileRepository.currentProfileId,
                profileRepository.sessionState,
            ) { local, currentId, session ->
                local.copy(
                    editingCurrentProfile = editingProfileId == currentId?.value,
                    sessionBlockedReason = session.maintenanceBlockedReason(),
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = mutableLocal.value,
            )

        private var trustPolicy: TrustPolicy = TrustPolicy.System

        private var cleartextAcknowledged: Boolean = false

        /** 编辑前的自动登录设置；保存连接信息时原样保留。 */
        private var autoLogin: Boolean = false

        private var pendingCertificate: PresentedCertificate? = null

        private var pendingAction: EditorPendingAction? = null

        /** 明文确认期间暂存的连接令牌；确认后继续保存。 */
        private var pendingToken: Secret? = null

        private var loadedAddress: String = ""

        private var loadedDisplayName: String = ""

        private var loadedBridgeConfig: BridgeConfig? = null

        init {
            viewModelScope.launch {
                val profile: BackendProfile? = profileRepository.profile(ProfileId(editingProfileId))
                if (profile != null) {
                    trustPolicy = profile.trustPolicy
                    cleartextAcknowledged = profile.cleartextAcknowledged
                    autoLogin = profile.autoLogin
                    loadedBridgeConfig = profile.bridgeConfig
                    loadedAddress = profile.endpoint.addressText()
                    loadedDisplayName = profile.displayName
                    val hasToken: Boolean = profileRepository.hasStoredCredential(profile.id)
                    val bridge: BridgeConfig? = profile.bridgeConfig
                    val pubKeyShort: String =
                        bridge?.let { cfg -> bridgeKeyStore.publicKeyFingerprintShort(cfg.keystoreAlias) }.orEmpty()
                    val certFpShort: String =
                        bridge
                            ?.pinnedCertSha256
                            ?.take(16)
                            ?.uppercase()
                            ?.chunked(2)
                            ?.joinToString(":")
                            .orEmpty()
                    mutableLocal.update { current ->
                        current.copy(
                            loading = false,
                            isBridge = profile.isBridge,
                            bridgeDeviceId = bridge?.deviceId.orEmpty(),
                            bridgePublicKeyShort = pubKeyShort,
                            bridgeCertFingerprintShort = certFpShort,
                            bridgePeers = bridge?.peers.orEmpty(),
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
            val bridge: BridgeConfig? = loadedBridgeConfig
            if (bridge != null) {
                runBridgeTest(bridge)
                return
            }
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

        /** 请求删除实例，等待确认。 */
        fun requestDelete() {
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = true) }
        }

        /** 取消删除。 */
        fun dismissDelete() {
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = false) }
        }

        /** 确认删除实例；删除集中在编辑页底部（docs/ARCHITECTURE.md §8 第 4 条）。 */
        fun confirmDelete() {
            mutableLocal.update { current -> current.copy(showDeleteConfirmation = false) }
            viewModelScope.launch {
                try {
                    profileRepository.delete(ProfileId(editingProfileId))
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
            val bridge: BridgeConfig? = loadedBridgeConfig
            val name: String = mutableLocal.value.displayName.trim()
            val nameError: DisplayNameError? = validateDisplayName(name)
            if (nameError != null) {
                mutableLocal.update { current -> current.copy(displayNameError = nameError) }
                return
            }
            if (bridge != null) {
                pendingToken = null
                performBridgeSave(
                    bridgeConfig = bridge,
                    displayName = name.ifEmpty { loadedDisplayName.ifBlank { "远程 MaiBot" } },
                )
                return
            }
            val endpoint: ServerEndpoint = parseEndpoint() ?: return
            if (endpoint.scheme == Scheme.Http && !cleartextAcknowledged) {
                pendingAction = EditorPendingAction.Save
                mutableLocal.update { current -> current.copy(pendingCleartext = true) }
                return
            }
            performSave(endpoint = endpoint, displayName = name.ifEmpty { endpoint.host }, connectionToken = pendingToken)
        }

        private fun runBridgeTest(config: BridgeConfig) {
            viewModelScope.launch {
                mutableLocal.update { current -> current.copy(testState = SubmitState.Submitting, testResult = null) }
                when (val result = connectionTester.testBridge(config)) {
                    is ApiResult.Success -> {
                        mutableLocal.update { current ->
                            current.copy(testState = SubmitState.Idle, testResult = result.value.toUi())
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableLocal.update { current ->
                            current.copy(testState = SubmitState.Failed(result.error))
                        }
                    }
                }
            }
        }

        private fun performBridgeSave(
            bridgeConfig: BridgeConfig,
            displayName: String,
        ) {
            viewModelScope.launch {
                mutableLocal.update { current -> current.copy(submitState = SubmitState.Submitting) }
                try {
                    // 隧道桥接档案只保留网关签发的设备会话凭证，编辑页不覆盖本地凭证。
                    val outcome: ProfileSaveOutcome =
                        profileRepository.saveBridge(
                            profileId = ProfileId(editingProfileId),
                            displayName = displayName,
                            bridgeConfig = bridgeConfig,
                            connectionToken = null,
                            autoLogin = autoLogin,
                            rememberToken = true,
                        )
                    pendingToken = null
                    mutableLocal.update { current ->
                        current.copy(
                            submitState = SubmitState.Succeeded,
                            finished = true,
                            dirty = false,
                            hasSavedToken = outcome.profile.accessToken != null,
                        )
                    }
                } catch (_: IOException) {
                    mutableLocal.update { current ->
                        current.copy(submitState = SubmitState.Idle, localWriteFailed = true)
                    }
                }
            }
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
                            profileId = ProfileId(editingProfileId),
                            displayName = displayName,
                            endpoint = endpoint,
                            trustPolicy = trustPolicy,
                            cleartextAcknowledged = cleartextAcknowledged,
                            connectionToken = connectionToken,
                            autoLogin = autoLogin,
                            rememberToken = true,
                        )
                    pendingToken = null
                    mutableLocal.update { current ->
                        current.copy(
                            submitState = SubmitState.Succeeded,
                            finished = true,
                            dirty = false,
                            hasSavedToken = outcome.profile.accessToken != null,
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
        ): Boolean = address != loadedAddress || displayName != loadedDisplayName

        /** 页面之外创建本 ViewModel 的工厂（docs/ARCHITECTURE.md §10.3 第 4 条）。 */
        @AssistedFactory
        internal interface Factory {
            /** 按目的地创建实例编辑的 ViewModel。 */
            fun create(destination: ConnectionDestination.ProfileEditor): ProfileEditorViewModel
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
