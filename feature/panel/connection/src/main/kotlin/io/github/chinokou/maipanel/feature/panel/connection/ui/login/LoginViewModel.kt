package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import android.os.Build
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingClient
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingCodec
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingOutcome
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingPayload
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingStage
import io.github.chinokou.maipanel.core.network.bridge.BridgePendingPairingSession
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionConclusion
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointInput
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointParseResult
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.panel.connection.domain.TokenRules
import io.github.chinokou.maipanel.feature.panel.connection.domain.isLocalLoopbackHost
import io.github.chinokou.maipanel.feature.panel.connection.ui.history.ConnectionHistorySelection
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.TokenInputError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.addressText
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.toUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.validateDisplayName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Duration
import java.util.UUID
import javax.inject.Inject

/**
 * 登录一级页的 ViewModel（docs/ARCHITECTURE.md §6.1 第 5 条、§6.3 第 2 条、§10.1）。
 *
 * 承载双区一级列表（自动登录单槽 + 可持久化重排顺序的已保存实例列表）、弹窗形态的「新建连接」流程、
 * 实例统一批量删除与左滑单删、已保存实例原地展开编辑、精准字段错误归因以及防抖/失焦 HTTP 检测。
 */
@HiltViewModel
internal class LoginViewModel
    @Inject
    constructor(
        private val sessionController: SessionController,
        private val profileRepository: ProfileRepository,
        private val connectionTester: ConnectionTester,
        private val historySelection: ConnectionHistorySelection,
        private val bridgePairingClient: BridgePairingClient,
        private val preferencesStore: PreferencesStore,
    ) : ViewModel() {
        /** 新建连接对话框（直连与隧道桥阶段 2 共用）的访问令牌输入；明文仅存在于 ViewModel 内存。 */
        val createTokenState: TextFieldState = TextFieldState()

        /** 已保存实例原地展开编辑时的访问令牌输入；留空表示保留原令牌，输入新值即替换。 */
        val editTokenState: TextFieldState = TextFieldState()

        private val createForm: MutableStateFlow<CreateFormLocalState> = MutableStateFlow(CreateFormLocalState())
        private val editForm: MutableStateFlow<EditFormLocalState> = MutableStateFlow(EditFormLocalState())
        private val feedback: MutableStateFlow<LoginFeedbackState> = MutableStateFlow(LoginFeedbackState())
        private val bridgeState: MutableStateFlow<BridgeLocalState> = MutableStateFlow(BridgeLocalState())

        private var pendingCertificate: PresentedCertificate? = null
        private var pendingCertificateProfileId: String? = null
        private var pendingPairingPayload: BridgePairingPayload? = null
        private var pendingBridgeSession: BridgePendingPairingSession? = null
        private var activeLoginJob: Job? = null
        private var errorFeedbackClearJob: Job? = null
        private var pairingJob: Job? = null
        private var createCleartextJob: Job? = null
        private var editCleartextJob: Job? = null

        val state: StateFlow<LoginUiState> =
            combine(
                profileRepository.profiles,
                profileRepository.currentProfileId,
                sessionController.state,
                combine(createForm, editForm) { create, edit -> create to edit },
                combine(feedback, bridgeState) { fb, br -> fb to br },
            ) { profiles, currentId, session, (create, edit), (fb, bridge) ->
                val activeConnectingId: String? =
                    fb.connectingProfileId
                        ?: (currentId?.value?.takeIf { session is SessionState.Connecting })
                val effectiveErrorProfileId: String? =
                    fb.errorProfileId
                        ?: currentId?.value?.takeIf {
                            !fb.noticeDismissed &&
                                (
                                    session is SessionState.Unreachable ||
                                        session is SessionState.NotMaiBot ||
                                        session is SessionState.Incompatible ||
                                        session is SessionState.LocalNetworkPermissionRequired ||
                                        (
                                            session is SessionState.NeedsLogin &&
                                                (!session.message.isNullOrBlank() || session.retryAfter != null)
                                        )
                                )
                        }

                val mappedItems: List<SavedInstanceUi> =
                    profiles.map { profile ->
                        val idValue: String = profile.id.value
                        val isCurrent: Boolean = idValue == currentId?.value
                        SavedInstanceUi(
                            id = idValue,
                            displayName = profile.displayName,
                            address =
                                if (profile.isBridge) {
                                    profile.bridgeConfig
                                        ?.peers
                                        ?.firstOrNull()
                                        .orEmpty()
                                } else {
                                    profile.endpoint.addressText()
                                },
                            autoLogin = profile.autoLogin,
                            isBridge = profile.isBridge,
                            isCurrent = isCurrent,
                            isConnected = isCurrent && session is SessionState.Ready,
                            isConnecting = activeConnectingId == idValue,
                            isExpanded = edit.expandedProfileId == idValue,
                            hasSavedToken = profile.accessToken != null,
                            cleartext =
                                !profile.isBridge &&
                                    profile.endpoint.scheme == Scheme.Http &&
                                    !isLocalLoopbackHost(profile.endpoint.host),
                            deviceId = profile.bridgeConfig?.deviceId,
                            peersSummary = profile.bridgeConfig?.peers?.joinToString(" · "),
                        )
                    }

                val autoInstance: SavedInstanceUi? = mappedItems.firstOrNull { item -> item.autoLogin }
                val restInstances: List<SavedInstanceUi> =
                    if (autoInstance != null) {
                        mappedItems.filterNot { item -> item.id == autoInstance.id }
                    } else {
                        mappedItems
                    }

                val sessionNotice: ConnectionNoticeUi? =
                    if (!fb.noticeDismissed && effectiveErrorProfileId != null) {
                        session.toNotice()
                    } else {
                        null
                    }
                val needsLoginSession: SessionState.NeedsLogin? = session as? SessionState.NeedsLogin
                val errorProfile: BackendProfile? =
                    effectiveErrorProfileId?.let { id -> profiles.firstOrNull { profile -> profile.id.value == id } }
                val resolvedErrorField: InstanceErrorField =
                    if (effectiveErrorProfileId == null) {
                        InstanceErrorField.CardOnly
                    } else {
                        resolveInstanceErrorField(
                            profile = errorProfile,
                            session = session,
                            submitState = fb.submitState,
                            explicitField = fb.explicitErrorField,
                            clearedFields = fb.clearedErrorFields,
                        )
                    }

                LoginUiState(
                    savedInstances = mappedItems,
                    autoLoginInstance = autoInstance,
                    otherInstances = restInstances,
                    currentProfileId = currentId?.value,
                    connectingProfileId = activeConnectingId,
                    errorProfileId = effectiveErrorProfileId,
                    errorField = resolvedErrorField,
                    setupRequired = session is SessionState.SetupRequired,
                    selectionMode = fb.selectionMode && mappedItems.isNotEmpty(),
                    selectedProfileIds = fb.selectedProfileIds,
                    pendingDeleteProfileIds = fb.pendingDeleteProfileIds,
                    pendingDeleteProfileName = fb.pendingDeleteProfileName,
                    createDialogOpen = create.dialogOpen,
                    createMode = bridge.mode,
                    createDisplayName = create.displayName,
                    createAddress = create.address,
                    createDisplayNameError = create.displayNameError,
                    createAddressError = create.addressError,
                    createTokenError = create.tokenError,
                    createCleartext = create.cleartextWarning,
                    createSaving = create.saving,
                    pairingCodeInput = bridge.pairingCodeInput,
                    pairingCodeError = bridge.pairingCodeError,
                    pendingPairPeersSummary = bridge.pendingPairPeersSummary,
                    pendingPairFingerprintShort = bridge.pendingPairFingerprintShort,
                    pairingStep = bridge.pairingStep,
                    pairingErrorMessage = bridge.pairingErrorMessage,
                    scannerOpen = bridge.scannerOpen,
                    awaitingBridgeLogin = bridge.awaitingBridgeLogin,
                    pendingBridgeServerName = bridge.pendingBridgeServerName,
                    createBridgeDisplayName = bridge.createBridgeDisplayName,
                    createBridgeDisplayNameError = bridge.createBridgeDisplayNameError,
                    pendingBridgeDeviceId = bridge.pendingBridgeDeviceId,
                    pendingBridgePeersSummary = bridge.pendingBridgePeersSummary,
                    pendingBridgeFingerprintShort = bridge.pendingBridgeFingerprintShort,
                    bridgeLoginTokenError = bridge.bridgeLoginTokenError,
                    bridgeLoginRetryAfter = bridge.bridgeLoginRetryAfter,
                    bridgeLoginAttempt = bridge.bridgeLoginAttempt,
                    expandedProfileId = edit.expandedProfileId,
                    editIsBridge = edit.isBridge,
                    editDisplayName = edit.displayName,
                    editAddress = edit.address,
                    editHasSavedToken = edit.hasSavedToken,
                    editDisplayNameError = edit.displayNameError,
                    editAddressError = edit.addressError,
                    editTokenError = edit.tokenError,
                    editCleartext = !edit.isBridge && edit.cleartextWarning,
                    editSaving = edit.saving,
                    editBridgeDeviceId = edit.bridgeDeviceId,
                    editBridgePeers = edit.bridgePeers,
                    retryAfter = needsLoginSession?.retryAfter,
                    attempt = fb.attempt,
                    sessionMessage = needsLoginSession?.message?.takeIf { !fb.noticeDismissed },
                    submitState = fb.submitState,
                    notice = sessionNotice,
                    certificate = fb.certificate,
                    certificateLoading = fb.certificateLoading,
                    certificateFailed = fb.certificateFailed,
                    localWriteFailed = fb.localWriteFailed,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = LoginUiState(),
            )

        init {
            viewModelScope.launch {
                historySelection.pairingCodeEvents.collect { rawCode ->
                    releasePendingBridgeSession(sendCancel = true)
                    collapseExpandedEditor()
                    feedback.update { it.copy(selectionMode = false, selectedProfileIds = emptySet()) }
                    createForm.update { it.copy(dialogOpen = true) }
                    parseAndStagePairingCode(rawCode)
                }
            }
            viewModelScope.launch {
                profileRepository.profiles.collect { profiles ->
                    val validIds: Set<String> = profiles.map { profile -> profile.id.value }.toSet()
                    val expandedId: String? = editForm.value.expandedProfileId
                    if (expandedId != null && expandedId !in validIds) {
                        collapseExpandedEditor()
                    }
                    feedback.update { current ->
                        val nextSelected: Set<String> = current.selectedProfileIds.filterTo(linkedSetOf()) { id -> id in validIds }
                        val nextPendingDelete: Set<String> =
                            current.pendingDeleteProfileIds.filterTo(linkedSetOf()) { id -> id in validIds }
                        current.copy(
                            selectionMode = current.selectionMode && validIds.isNotEmpty(),
                            selectedProfileIds = nextSelected,
                            pendingDeleteProfileIds = nextPendingDelete,
                            pendingDeleteProfileName = if (nextPendingDelete.isEmpty()) "" else current.pendingDeleteProfileName,
                        )
                    }
                }
            }
            viewModelScope.launch {
                sessionController.state.collect { session ->
                    if (session is SessionState.Connecting) {
                        feedback.update { current ->
                            if (current.noticeDismissed) current.copy(noticeDismissed = false) else current
                        }
                    }
                }
            }
            viewModelScope.launch {
                combine(sessionController.state, feedback) { session, fb ->
                    resolveAutoDismissFeedbackSignature(session = session, fb = fb)
                }.distinctUntilChanged().collect { signature ->
                    errorFeedbackClearJob?.cancel()
                    errorFeedbackClearJob = null
                    if (signature != null) {
                        errorFeedbackClearJob =
                            viewModelScope.launch {
                                delay(ERROR_FEEDBACK_AUTO_DISMISS_MILLIS)
                                errorFeedbackClearJob = null
                                feedback.update { current ->
                                    if (
                                        resolveAutoDismissFeedbackSignature(
                                            session = sessionController.state.value,
                                            fb = current,
                                        ) == signature
                                    ) {
                                        current.copy(
                                            errorProfileId = null,
                                            explicitErrorField = null,
                                            submitState =
                                                if (current.submitState is SubmitState.Failed) {
                                                    SubmitState.Idle
                                                } else {
                                                    current.submitState
                                                },
                                            localWriteFailed = false,
                                            noticeDismissed = true,
                                        )
                                    } else {
                                        current
                                    }
                                }
                            }
                    }
                }
            }
        }

        override fun onCleared() {
            activeLoginJob?.cancel()
            activeLoginJob = null
            errorFeedbackClearJob?.cancel()
            errorFeedbackClearJob = null
            createCleartextJob?.cancel()
            editCleartextJob?.cancel()
            pairingJob?.cancel()
            pairingJob = null
            pendingBridgeSession?.close()
            pendingBridgeSession = null
        }

        // ---- 新建连接对话框 ----

        /** 打开右上角触发的「新建连接」对话框。 */
        fun openCreateDialog() {
            collapseExpandedEditor()
            feedback.update { it.copy(selectionMode = false, selectedProfileIds = emptySet()) }
            createForm.update {
                it.copy(
                    dialogOpen = true,
                    displayNameError = null,
                    addressError = null,
                    tokenError = null,
                )
            }
        }

        /** 关闭并重置「新建连接」对话框；若有进行中的隧道配对会向宿主机发送取消通知。 */
        fun dismissCreateDialog() {
            createCleartextJob?.cancel()
            if (bridgeState.value.pairingStep != null || bridgeState.value.awaitingBridgeLogin || pendingPairingPayload != null) {
                cancelBridgePairing()
            }
            createTokenState.setTextAndPlaceCursorAtEnd("")
            createForm.value = CreateFormLocalState(dialogOpen = false)
            bridgeState.update {
                it.copy(
                    pairingCodeInput = "",
                    pairingCodeError = false,
                    pendingPairPeersSummary = null,
                    pendingPairFingerprintShort = null,
                    pairingErrorMessage = null,
                    createBridgeDisplayName = "",
                    createBridgeDisplayNameError = null,
                )
            }
        }

        /** 切换新建连接对话框的接入模式（地址直连 / 隧道桥接）。 */
        fun onCreateModeChange(mode: LoginMode) {
            if (bridgeState.value.pairingStep != null) {
                return
            }
            createForm.update { it.copy(tokenError = null, addressError = null, displayNameError = null) }
            bridgeState.update { current -> current.copy(mode = mode, pairingErrorMessage = null) }
        }

        fun onCreateDisplayNameChange(text: String) {
            createForm.update { it.copy(displayName = text, displayNameError = null) }
        }

        /** 地址输入变更时采用防抖检测明文 HTTP，避免键入过程高频触发提醒。 */
        fun onCreateAddressChange(text: String) {
            createCleartextJob?.cancel()
            val shouldClearImmediately: Boolean = !isRemoteCleartextAddress(text)
            createForm.update { current ->
                current.copy(
                    address = text,
                    addressError = null,
                    cleartextWarning = if (shouldClearImmediately) false else current.cleartextWarning,
                )
            }
            if (!shouldClearImmediately) {
                createCleartextJob =
                    viewModelScope.launch {
                        delay(CLEARTEXT_DETECT_DEBOUNCE_MILLIS)
                        createForm.update { current ->
                            if (current.address == text) {
                                current.copy(cleartextWarning = isRemoteCleartextAddress(text))
                            } else {
                                current
                            }
                        }
                    }
            }
        }

        /** 新建地址输入框失焦时立即完成明文 HTTP 检测并更新提醒。 */
        fun onCreateAddressFocusLost() {
            createCleartextJob?.cancel()
            createForm.update { current ->
                current.copy(cleartextWarning = isRemoteCleartextAddress(current.address))
            }
        }

        fun onCreateBridgeDisplayNameChange(text: String) {
            bridgeState.update { it.copy(createBridgeDisplayName = text, createBridgeDisplayNameError = null) }
        }

        /**
         * 保存新建的直连实例；访问令牌为必填项，无令牌不允许保存。
         *
         * @param loginAfterSave true 表示「保存并登录」，false 表示「仅保存」后关闭弹窗等待列表内登录。
         */
        fun saveNewDirect(loginAfterSave: Boolean) {
            if (createForm.value.saving || feedback.value.connectingProfileId != null) {
                return
            }
            val currentForm: CreateFormLocalState = createForm.value
            val name: String = currentForm.displayName.trim()
            val nameError: DisplayNameError? = validateDisplayName(name)
            val parsedEndpoint = EndpointInput.parse(currentForm.address)
            val addressError: EndpointFieldError? = (parsedEndpoint as? EndpointParseResult.Invalid)?.error

            val tokenText: String = createTokenState.text.toString()
            val tokenError: TokenInputError? = validateRequiredToken(tokenText)

            if (nameError != null || addressError != null || tokenError != null) {
                createForm.update {
                    it.copy(
                        displayNameError = nameError,
                        addressError = addressError,
                        tokenError = tokenError,
                    )
                }
                return
            }
            val endpoint: ServerEndpoint = (parsedEndpoint as EndpointParseResult.Parsed).endpoint
            val tokenSecret: Secret = Secret.of(tokenText)

            viewModelScope.launch {
                createCleartextJob?.cancel()
                createForm.update { it.copy(saving = true) }
                feedback.update { it.copy(localWriteFailed = false) }
                try {
                    val outcome =
                        profileRepository.save(
                            profileId = null,
                            displayName = name.ifEmpty { endpoint.host },
                            endpoint = endpoint,
                            trustPolicy = TrustPolicy.System,
                            cleartextAcknowledged = endpoint.scheme == Scheme.Http,
                            connectionToken = tokenSecret,
                            autoLogin = false,
                            rememberToken = true,
                            connectImmediately = false,
                        )
                    createTokenState.setTextAndPlaceCursorAtEnd("")
                    createForm.value = CreateFormLocalState(dialogOpen = false)
                    if (loginAfterSave) {
                        launchProfileLogin(
                            profileId = outcome.profile.id.value,
                            overrideToken = tokenSecret,
                        )
                    }
                } catch (_: IOException) {
                    createForm.update { it.copy(saving = false) }
                    feedback.update { it.copy(localWriteFailed = true) }
                }
            }
        }

        // ---- 隧道桥接新建与两阶段配对 ----

        fun openScanner() {
            bridgeState.update { it.copy(scannerOpen = true, pairingErrorMessage = null, pairingCodeError = false) }
        }

        fun dismissScanner() {
            bridgeState.update { it.copy(scannerOpen = false) }
        }

        fun onQrScanned(rawText: String) {
            bridgeState.update { it.copy(scannerOpen = false, mode = LoginMode.Bridge) }
            parseAndStagePairingCode(rawText)
        }

        fun onPairingCodeInputChange(text: String) {
            bridgeState.update { it.copy(pairingCodeInput = text, pairingCodeError = false, pairingErrorMessage = null) }
        }

        fun parsePairingCodeInput() {
            parseAndStagePairingCode(bridgeState.value.pairingCodeInput)
        }

        fun pastePairingCode(rawText: String) {
            bridgeState.update { it.copy(pairingCodeInput = rawText, pairingCodeError = false, pairingErrorMessage = null) }
            parseAndStagePairingCode(rawText)
        }

        fun clearPendingPairing() {
            pendingPairingPayload = null
            bridgeState.update {
                it.copy(
                    pairingCodeInput = "",
                    pairingCodeError = false,
                    pendingPairPeersSummary = null,
                    pendingPairFingerprintShort = null,
                    pairingStep = null,
                    pairingErrorMessage = null,
                )
            }
        }

        /** 阶段 1：确认待配对载荷，拉起临时安全隧道并与宿主机完成设备握手。 */
        fun confirmPairing() {
            val payload: BridgePairingPayload = pendingPairingPayload ?: return
            if (bridgeState.value.pairingStep != null || bridgeState.value.awaitingBridgeLogin) {
                return
            }
            pairingJob =
                viewModelScope.launch {
                    val alias = "maipanel-bridge-${UUID.randomUUID()}"
                    val clientId: String = preferencesStore.ensureClientDeviceId()
                    val deviceModel: String = defaultDeviceModel()
                    bridgeState.update {
                        it.copy(
                            pairingStep = BridgePairingStepUi.GeneratingKey,
                            pairingErrorMessage = null,
                            bridgeLoginTokenError = null,
                            bridgeLoginRetryAfter = null,
                        )
                    }
                    try {
                        val result: ApiResult<BridgePendingPairingSession> =
                            bridgePairingClient.beginPairing(
                                payload = payload,
                                clientId = clientId,
                                deviceModel = deviceModel,
                                keystoreAlias = alias,
                                onStage = { stage ->
                                    val uiStep: BridgePairingStepUi? =
                                        when (stage) {
                                            BridgePairingStage.GeneratingKey -> BridgePairingStepUi.GeneratingKey
                                            BridgePairingStage.StartingTunnel -> BridgePairingStepUi.StartingTunnel
                                            BridgePairingStage.Handshaking -> BridgePairingStepUi.Handshaking
                                            BridgePairingStage.AwaitingLogin -> null
                                            BridgePairingStage.VerifyingLogin -> BridgePairingStepUi.VerifyingLogin
                                            BridgePairingStage.Completed -> BridgePairingStepUi.Completed
                                        }
                                    if (uiStep != null) {
                                        bridgeState.update { current -> current.copy(pairingStep = uiStep) }
                                    }
                                },
                            )
                        when (result) {
                            is ApiResult.Failure -> {
                                bridgeState.update {
                                    it.copy(
                                        pairingStep = null,
                                        pairingErrorMessage = formatPairingError(result.error),
                                    )
                                }
                            }

                            is ApiResult.Success -> {
                                val session: BridgePendingPairingSession = result.value
                                pendingBridgeSession?.close()
                                pendingBridgeSession = session
                                pendingPairingPayload = null
                                createTokenState.setTextAndPlaceCursorAtEnd("")
                                val serverLabel: String = session.serverName.ifBlank { DEFAULT_BRIDGE_INSTANCE_NAME }
                                createForm.update { it.copy(tokenError = null) }
                                bridgeState.update {
                                    it.copy(
                                        mode = LoginMode.Bridge,
                                        pairingCodeInput = "",
                                        pairingCodeError = false,
                                        pendingPairPeersSummary = null,
                                        pendingPairFingerprintShort = null,
                                        pairingStep = null,
                                        pairingErrorMessage = null,
                                        awaitingBridgeLogin = true,
                                        pendingBridgeServerName = serverLabel,
                                        createBridgeDisplayName = serverLabel,
                                        createBridgeDisplayNameError = null,
                                        pendingBridgeDeviceId = session.deviceId,
                                        pendingBridgePeersSummary = session.peers.joinToString(" · "),
                                        pendingBridgeFingerprintShort = session.certFingerprintShort,
                                        bridgeLoginTokenError = null,
                                        bridgeLoginRetryAfter = null,
                                    )
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        pairingJob = null
                    }
                }
        }

        /** 主动终止阶段 1 握手或阶段 2 等待验证流程，通知宿主机释放会话并清理临时密钥。 */
        fun cancelBridgePairing() {
            pairingJob?.cancel()
            pairingJob = null
            pendingPairingPayload = null
            val activeSession: BridgePendingPairingSession? = pendingBridgeSession
            pendingBridgeSession = null
            createTokenState.setTextAndPlaceCursorAtEnd("")
            createForm.update { it.copy(tokenError = null) }
            bridgeState.update { current ->
                current.copy(
                    pairingCodeInput = "",
                    pairingCodeError = false,
                    pendingPairPeersSummary = null,
                    pendingPairFingerprintShort = null,
                    pairingStep = null,
                    pairingErrorMessage = null,
                    awaitingBridgeLogin = false,
                    pendingBridgeServerName = "",
                    createBridgeDisplayName = "",
                    createBridgeDisplayNameError = null,
                    pendingBridgeDeviceId = "",
                    pendingBridgePeersSummary = null,
                    pendingBridgeFingerprintShort = null,
                    bridgeLoginTokenError = null,
                    bridgeLoginRetryAfter = null,
                )
            }
            if (activeSession != null) {
                viewModelScope.launch {
                    activeSession.cancel()
                }
            }
        }

        /**
         * 阶段 2：校验 WebUI 访问令牌并双端原子完成配对入库；无令牌不允许保存。
         *
         * @param loginAfterSave true 表示「保存并登录」（复用当前已连通的 EasyTier 隧道直接登录），
         *   false 表示「仅保存」（关闭临时隧道并关闭对话框）。
         */
        fun completeBridgePairing(loginAfterSave: Boolean) {
            val session: BridgePendingPairingSession = pendingBridgeSession ?: return
            if (bridgeState.value.pairingStep == BridgePairingStepUi.VerifyingLogin) {
                return
            }
            val customName: String = bridgeState.value.createBridgeDisplayName.trim()
            val nameError: DisplayNameError? = validateDisplayName(customName)
            val tokenText: String = createTokenState.text.toString()
            val tokenError: TokenInputError? = validateRequiredToken(tokenText)
            if (nameError != null || tokenError != null) {
                bridgeState.update { it.copy(createBridgeDisplayNameError = nameError) }
                createForm.update { it.copy(tokenError = tokenError) }
                return
            }
            val tokenSecret: Secret = Secret.of(tokenText)
            createForm.update { it.copy(tokenError = null) }
            bridgeState.update { current ->
                current.copy(
                    pairingStep = BridgePairingStepUi.VerifyingLogin,
                    createBridgeDisplayNameError = null,
                    bridgeLoginTokenError = null,
                    bridgeLoginRetryAfter = null,
                    bridgeLoginAttempt = current.bridgeLoginAttempt + 1,
                )
            }
            viewModelScope.launch {
                when (
                    val result: ApiResult<BridgePairingOutcome> =
                        session.complete(
                            webuiToken = tokenSecret,
                            keepTunnelOpen = loginAfterSave,
                        )
                ) {
                    is ApiResult.Failure -> {
                        val error: ApiError = result.error
                        bridgeState.update { current ->
                            when (error) {
                                is ApiError.RateLimited -> {
                                    current.copy(
                                        pairingStep = null,
                                        bridgeLoginRetryAfter = error.retryAfter ?: DEFAULT_RETRY_AFTER,
                                        bridgeLoginTokenError = null,
                                    )
                                }

                                is ApiError.Business -> {
                                    current.copy(
                                        pairingStep = null,
                                        bridgeLoginTokenError = error.message ?: "访问令牌校验未通过，请重新输入",
                                    )
                                }

                                is ApiError.Unauthorized -> {
                                    current.copy(
                                        pairingStep = null,
                                        bridgeLoginTokenError = "访问令牌无效，请重新输入",
                                    )
                                }

                                else -> {
                                    current.copy(
                                        pairingStep = null,
                                        bridgeLoginTokenError = formatPairingError(error),
                                    )
                                }
                            }
                        }
                    }

                    is ApiResult.Success -> {
                        val outcome: BridgePairingOutcome = result.value
                        val resolvedName: String =
                            customName.ifEmpty {
                                outcome.serverName.ifBlank { DEFAULT_BRIDGE_INSTANCE_NAME }
                            }
                        pendingBridgeSession = null
                        try {
                            val saved =
                                profileRepository.saveBridge(
                                    profileId = null,
                                    displayName = resolvedName,
                                    bridgeConfig = outcome.bridgeConfig,
                                    connectionToken = outcome.sessionToken,
                                    autoLogin = false,
                                    rememberToken = true,
                                    connectImmediately = loginAfterSave,
                                    reuseTunnelHandle = if (loginAfterSave) outcome.activeTunnelHandle else null,
                                )
                            createTokenState.setTextAndPlaceCursorAtEnd("")
                            createForm.value = CreateFormLocalState(dialogOpen = false)
                            bridgeState.update { current ->
                                current.copy(
                                    mode = LoginMode.Bridge,
                                    pairingStep = null,
                                    awaitingBridgeLogin = false,
                                    pendingBridgeServerName = "",
                                    createBridgeDisplayName = "",
                                    createBridgeDisplayNameError = null,
                                    pendingBridgeDeviceId = "",
                                    pendingBridgePeersSummary = null,
                                    pendingBridgeFingerprintShort = null,
                                    bridgeLoginTokenError = null,
                                    bridgeLoginRetryAfter = null,
                                )
                            }
                            if (loginAfterSave) {
                                completeLoginAfterSessionHandshake(
                                    profileId = saved.profile.id.value,
                                    submitToken = outcome.sessionToken,
                                )
                            }
                        } catch (_: IOException) {
                            outcome.activeTunnelHandle?.close()
                            bridgeState.update { current ->
                                current.copy(
                                    pairingStep = null,
                                    awaitingBridgeLogin = false,
                                    pairingErrorMessage = "设备授权已完成，但写入本机档案失败，请重试",
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- 已保存实例：原地展开编辑、登录、拖拽排序、自动登录槽位与批量/单删 ----

        /** 点击实例卡片展开或收起原地编辑面板。 */
        fun toggleExpandProfile(profileId: String) {
            if (feedback.value.selectionMode) {
                toggleSelectProfile(profileId)
                return
            }
            if (editForm.value.expandedProfileId == profileId) {
                collapseExpandedEditor()
                return
            }
            if (createForm.value.dialogOpen) {
                dismissCreateDialog()
            }
            viewModelScope.launch {
                editCleartextJob?.cancel()
                val profile: BackendProfile = profileRepository.profile(ProfileId(profileId)) ?: return@launch
                val addressText: String = if (profile.isBridge) "" else profile.endpoint.addressText()
                editTokenState.setTextAndPlaceCursorAtEnd("")
                editForm.value =
                    EditFormLocalState(
                        expandedProfileId = profile.id.value,
                        isBridge = profile.isBridge,
                        displayName = profile.displayName,
                        address = addressText,
                        cleartextWarning = !profile.isBridge && isRemoteCleartextAddress(addressText),
                        hasSavedToken = profile.accessToken != null,
                        bridgeDeviceId = profile.bridgeConfig?.deviceId,
                        bridgePeers = profile.bridgeConfig?.peers.orEmpty(),
                    )
            }
        }

        /** 收起当前展开的已保存实例编辑面板。 */
        fun collapseExpandedEditor() {
            editCleartextJob?.cancel()
            editTokenState.setTextAndPlaceCursorAtEnd("")
            editForm.value = EditFormLocalState()
        }

        fun onEditDisplayNameChange(text: String) {
            editForm.update { it.copy(displayName = text, displayNameError = null) }
        }

        /** 展开编辑中的实例地址变更：防抖检测非回环 HTTP，同时清除地址错误高亮。 */
        fun onEditAddressChange(text: String) {
            editCleartextJob?.cancel()
            val shouldClearImmediately: Boolean = !isRemoteCleartextAddress(text)
            editForm.update { current ->
                current.copy(
                    address = text,
                    addressError = null,
                    cleartextWarning = if (shouldClearImmediately) false else current.cleartextWarning,
                )
            }
            feedback.update { current ->
                current.copy(clearedErrorFields = current.clearedErrorFields + InstanceErrorField.Address)
            }
            if (!shouldClearImmediately) {
                editCleartextJob =
                    viewModelScope.launch {
                        delay(CLEARTEXT_DETECT_DEBOUNCE_MILLIS)
                        editForm.update { current ->
                            if (current.address == text) {
                                current.copy(cleartextWarning = isRemoteCleartextAddress(text))
                            } else {
                                current
                            }
                        }
                    }
            }
        }

        /** 展开编辑中的地址输入框失焦时立即完成明文 HTTP 检测。 */
        fun onEditAddressFocusLost() {
            editCleartextJob?.cancel()
            editForm.update { current ->
                current.copy(cleartextWarning = !current.isBridge && isRemoteCleartextAddress(current.address))
            }
        }

        /** 用户在展开卡片中输入新令牌时清除令牌框错误高亮。 */
        fun onEditTokenChanged() {
            editForm.update { it.copy(tokenError = null) }
            feedback.update { current ->
                current.copy(clearedErrorFields = current.clearedErrorFields + InstanceErrorField.Token)
            }
        }

        /**
         * 保存当前展开编辑的已保存实例；无有效访问令牌不允许保存。
         *
         * @param loginAfterSave true 表示「保存并登录」，false 表示仅保存。
         */
        fun saveExpandedProfile(loginAfterSave: Boolean = false) {
            val currentEdit: EditFormLocalState = editForm.value
            val targetId: String = currentEdit.expandedProfileId ?: return
            if (currentEdit.saving || (loginAfterSave && feedback.value.connectingProfileId != null)) {
                return
            }
            val name: String = currentEdit.displayName.trim()
            val nameError: DisplayNameError? = validateDisplayName(name)
            val typedTokenText: String = editTokenState.text.toString()
            val tokenError: TokenInputError? =
                when {
                    typedTokenText.isEmpty() && !currentEdit.hasSavedToken -> {
                        TokenInputError.Required
                    }

                    typedTokenText.isNotEmpty() && currentEdit.isBridge && !loginAfterSave -> {
                        TokenInputError.BridgeRequiresOnlineLogin
                    }

                    typedTokenText.isNotEmpty() && TokenRules.validateConnectionToken(typedTokenText) != null -> {
                        TokenInputError.NotTransportable
                    }

                    else -> {
                        null
                    }
                }

            val parsedEndpoint: EndpointParseResult? =
                if (currentEdit.isBridge) null else EndpointInput.parse(currentEdit.address)
            val addressError: EndpointFieldError? = (parsedEndpoint as? EndpointParseResult.Invalid)?.error

            if (nameError != null || addressError != null || tokenError != null) {
                editForm.update {
                    it.copy(
                        displayNameError = nameError,
                        addressError = addressError,
                        tokenError = tokenError,
                    )
                }
                return
            }

            viewModelScope.launch {
                val existing: BackendProfile = profileRepository.profile(ProfileId(targetId)) ?: return@launch
                val typedSecret: Secret? = typedTokenText.takeIf(String::isNotEmpty)?.let(Secret::of)
                val tokenToUse: Secret? = typedSecret ?: existing.accessToken
                if (tokenToUse == null) {
                    editForm.update { it.copy(tokenError = TokenInputError.Required) }
                    return@launch
                }
                editForm.update { it.copy(saving = true) }
                feedback.update { it.copy(localWriteFailed = false) }
                try {
                    if (existing.isBridge) {
                        val bridgeConfig: BridgeConfig = existing.bridgeConfig ?: return@launch
                        // 隧道桥接档案只持久化网关签发的 mpbs1. 密文；更换令牌经后续联网登录流程换发后再入库。
                        profileRepository.saveBridge(
                            profileId = existing.id,
                            displayName = name.ifEmpty { existing.displayName },
                            bridgeConfig = bridgeConfig,
                            connectionToken = null,
                            autoLogin = existing.autoLogin,
                            rememberToken = true,
                            connectImmediately = false,
                        )
                    } else {
                        val endpoint: ServerEndpoint = (parsedEndpoint as EndpointParseResult.Parsed).endpoint
                        val resolvedPolicy: TrustPolicy =
                            if (endpoint == existing.endpoint) existing.trustPolicy else TrustPolicy.System
                        profileRepository.save(
                            profileId = existing.id,
                            displayName = name.ifEmpty { endpoint.host },
                            endpoint = endpoint,
                            trustPolicy = resolvedPolicy,
                            cleartextAcknowledged = existing.cleartextAcknowledged || endpoint.scheme == Scheme.Http,
                            connectionToken = tokenToUse,
                            autoLogin = existing.autoLogin,
                            rememberToken = true,
                            connectImmediately = false,
                        )
                    }
                    collapseExpandedEditor()
                    if (loginAfterSave) {
                        launchProfileLogin(profileId = existing.id.value, overrideToken = tokenToUse)
                    }
                } catch (_: IOException) {
                    editForm.update { it.copy(saving = false) }
                    feedback.update { it.copy(localWriteFailed = true) }
                }
            }
        }

        /** 点击列表卡片右侧的「登录」按钮发起该实例登录。 */
        fun loginProfile(profileId: String) {
            if (feedback.value.connectingProfileId != null || state.value.setupRequired || feedback.value.selectionMode) {
                return
            }
            viewModelScope.launch {
                val profile: BackendProfile = profileRepository.profile(ProfileId(profileId)) ?: return@launch
                val inlineEditedToken: Secret? =
                    if (editForm.value.expandedProfileId == profileId) {
                        val raw: String = editTokenState.text.toString()
                        when {
                            raw.isEmpty() -> {
                                null
                            }

                            TokenRules.validateConnectionToken(raw) != null -> {
                                editForm.update { it.copy(tokenError = TokenInputError.NotTransportable) }
                                return@launch
                            }

                            else -> {
                                Secret.of(raw)
                            }
                        }
                    } else {
                        null
                    }
                val tokenToUse: Secret? = inlineEditedToken ?: profile.accessToken
                if (tokenToUse == null) {
                    toggleExpandProfile(profileId)
                    editForm.update { it.copy(tokenError = TokenInputError.Required) }
                    feedback.update {
                        it.copy(
                            errorProfileId = profileId,
                            explicitErrorField = InstanceErrorField.Token,
                            clearedErrorFields = emptySet(),
                        )
                    }
                    return@launch
                }
                if (createForm.value.dialogOpen) {
                    dismissCreateDialog()
                }
                launchProfileLogin(profileId = profileId, overrideToken = tokenToUse)
            }
        }

        /** 主动取消正在进行的连接或登录流程，立即释放连接状态且不显示失败提示。 */
        fun cancelLogin() {
            val job: Job? = activeLoginJob
            activeLoginJob = null
            job?.cancel()
            sessionController.cancelConnection()
            errorFeedbackClearJob?.cancel()
            errorFeedbackClearJob = null
            feedback.update { current ->
                current.copy(
                    connectingProfileId = null,
                    errorProfileId = null,
                    explicitErrorField = null,
                    clearedErrorFields = emptySet(),
                    submitState = SubmitState.Idle,
                    noticeDismissed = true,
                )
            }
        }

        /** 拖拽或无障碍切换全局唯一的自动登录实例；传入 null 取消自动登录。 */
        fun setAutoLoginProfile(profileId: String?) {
            viewModelScope.launch {
                try {
                    profileRepository.setAutoLoginProfile(profileId?.let(::ProfileId))
                } catch (_: IOException) {
                    feedback.update { it.copy(localWriteFailed = true) }
                } catch (_: IllegalArgumentException) {
                    // 目标实例已被删除时忽略此次拖拽落点
                }
            }
        }

        /** 持久化实例列表内拖拽重排后的顺序。 */
        fun reorderOtherInstances(orderedOtherIds: List<String>) {
            viewModelScope.launch {
                try {
                    val autoId: String? = state.value.autoLoginInstance?.id
                    val fullOrder: List<ProfileId> =
                        buildList {
                            if (autoId != null && autoId !in orderedOtherIds) {
                                add(ProfileId(autoId))
                            }
                            orderedOtherIds.forEach { id -> add(ProfileId(id)) }
                        }
                    profileRepository.reorderProfiles(fullOrder)
                } catch (_: IOException) {
                    feedback.update { it.copy(localWriteFailed = true) }
                }
            }
        }

        /** 将自动登录槽位中的实例移回下方列表并按落点顺序持久化。 */
        fun moveOutOfAutoLogin(
            profileId: String,
            orderedOtherIds: List<String>,
        ) {
            viewModelScope.launch {
                try {
                    profileRepository.setAutoLoginProfile(null)
                    val finalIds: List<String> =
                        if (profileId in orderedOtherIds) {
                            orderedOtherIds
                        } else {
                            listOf(profileId) + orderedOtherIds
                        }
                    profileRepository.reorderProfiles(finalIds.map(::ProfileId))
                } catch (_: IOException) {
                    feedback.update { it.copy(localWriteFailed = true) }
                } catch (_: IllegalArgumentException) {
                    // 目标实例已被删除时忽略
                }
            }
        }

        // ---- 统一批量删除与左滑单删 ----

        /** 切换实例列表批量删除管理模式。 */
        fun toggleSelectionMode() {
            val entering: Boolean = !feedback.value.selectionMode
            if (entering) {
                collapseExpandedEditor()
                if (createForm.value.dialogOpen) {
                    dismissCreateDialog()
                }
            }
            feedback.update {
                it.copy(
                    selectionMode = entering && state.value.savedInstances.isNotEmpty(),
                    selectedProfileIds = emptySet(),
                )
            }
        }

        /** 在批量管理模式下切换单个实例的勾选状态。 */
        fun toggleSelectProfile(profileId: String) {
            feedback.update { current ->
                if (!current.selectionMode) {
                    return@update current
                }
                val next: MutableSet<String> = current.selectedProfileIds.toMutableSet()
                if (!next.add(profileId)) {
                    next.remove(profileId)
                }
                current.copy(selectedProfileIds = next)
            }
        }

        /** 批量管理模式下点击删除已选实例，弹出统一确认弹窗。 */
        fun requestBatchDelete() {
            val selected: Set<String> = feedback.value.selectedProfileIds
            if (selected.isEmpty()) {
                return
            }
            val singleName: String =
                if (selected.size == 1) {
                    val onlyId: String = selected.single()
                    state.value.savedInstances
                        .firstOrNull { item -> item.id == onlyId }
                        ?.displayName
                        .orEmpty()
                } else {
                    ""
                }
            feedback.update {
                it.copy(
                    pendingDeleteProfileIds = selected,
                    pendingDeleteProfileName = singleName,
                )
            }
        }

        /** 左滑单个卡片点击删除按钮触发单删确认弹窗。 */
        fun requestDeleteProfile(profileId: String) {
            val targetName: String =
                state.value.savedInstances
                    .firstOrNull { item -> item.id == profileId }
                    ?.displayName
                    .orEmpty()
            feedback.update {
                it.copy(
                    pendingDeleteProfileIds = setOf(profileId),
                    pendingDeleteProfileName = targetName,
                )
            }
        }

        fun dismissDeleteProfiles() {
            feedback.update { it.copy(pendingDeleteProfileIds = emptySet(), pendingDeleteProfileName = "") }
        }

        fun confirmDeleteProfiles() {
            val targets: Set<String> = feedback.value.pendingDeleteProfileIds
            if (targets.isEmpty()) {
                return
            }
            feedback.update {
                it.copy(
                    pendingDeleteProfileIds = emptySet(),
                    pendingDeleteProfileName = "",
                    selectionMode = false,
                    selectedProfileIds = emptySet(),
                )
            }
            viewModelScope.launch {
                try {
                    val expandedId: String? = editForm.value.expandedProfileId
                    if (expandedId != null && expandedId in targets) {
                        collapseExpandedEditor()
                    }
                    profileRepository.deleteAll(targets.map(::ProfileId))
                    if (feedback.value.errorProfileId in targets) {
                        feedback.update {
                            it.copy(
                                errorProfileId = null,
                                explicitErrorField = null,
                                clearedErrorFields = emptySet(),
                                submitState = SubmitState.Idle,
                            )
                        }
                    }
                } catch (_: IOException) {
                    feedback.update { it.copy(localWriteFailed = true) }
                }
            }
        }

        // ---- 证书确认与本地网络权限 ----

        /** 读取最近一次因证书不受信任而失败的直连实例的服务端证书。 */
        fun loadCertificate() {
            if (feedback.value.certificateLoading) {
                return
            }
            val targetProfileId: String? = feedback.value.errorProfileId ?: state.value.currentProfileId
            viewModelScope.launch {
                val profile: BackendProfile? = targetProfileId?.let { id -> profileRepository.profile(ProfileId(id)) }
                val endpoint: ServerEndpoint =
                    profile?.takeIf { !it.isBridge }?.endpoint
                        ?: (EndpointInput.parse(createForm.value.address) as? EndpointParseResult.Parsed)?.endpoint
                        ?: return@launch
                pendingCertificateProfileId = profile?.id?.value
                feedback.update { it.copy(certificateLoading = true, certificateFailed = false) }
                when (
                    val result =
                        connectionTester.test(
                            endpoint = endpoint,
                            trustPolicy = profile?.trustPolicy ?: TrustPolicy.System,
                            cleartextAcknowledged = profile?.cleartextAcknowledged ?: (endpoint.scheme == Scheme.Http),
                        )
                ) {
                    is ApiResult.Success -> {
                        val conclusion: ConnectionConclusion = result.value
                        if (conclusion is ConnectionConclusion.UntrustedCertificate) {
                            pendingCertificate = conclusion.certificate
                            feedback.update {
                                it.copy(
                                    certificateLoading = false,
                                    certificate = conclusion.certificate.toUi(),
                                    certificateFailed = false,
                                )
                            }
                        } else {
                            pendingCertificate = null
                            feedback.update { it.copy(certificateLoading = false, certificateFailed = true) }
                        }
                    }

                    is ApiResult.Failure -> {
                        pendingCertificate = null
                        feedback.update { it.copy(certificateLoading = false, certificateFailed = true) }
                    }
                }
            }
        }

        /** 信任展示的证书指纹，更新对应实例信任策略并重新登录。 */
        fun confirmCertificate() {
            val certificate: PresentedCertificate = pendingCertificate ?: return
            if (!certificate.hostMatches) {
                return
            }
            val targetId: String? = pendingCertificateProfileId
            val pinnedPolicy = TrustPolicy.PinnedCertificate(sha256 = certificate.sha256)
            pendingCertificate = null
            pendingCertificateProfileId = null
            feedback.update { it.copy(certificate = null, certificateFailed = false) }
            if (targetId == null) {
                return
            }
            viewModelScope.launch {
                val existing: BackendProfile = profileRepository.profile(ProfileId(targetId)) ?: return@launch
                try {
                    profileRepository.save(
                        profileId = existing.id,
                        displayName = existing.displayName,
                        endpoint = existing.endpoint,
                        trustPolicy = pinnedPolicy,
                        cleartextAcknowledged = existing.cleartextAcknowledged,
                        connectionToken = existing.accessToken,
                        autoLogin = existing.autoLogin,
                        rememberToken = true,
                        connectImmediately = false,
                    )
                    launchProfileLogin(profileId = targetId, overrideToken = existing.accessToken)
                } catch (_: IOException) {
                    feedback.update { it.copy(localWriteFailed = true) }
                }
            }
        }

        fun dismissCertificate() {
            pendingCertificate = null
            pendingCertificateProfileId = null
            feedback.update { it.copy(certificate = null, certificateFailed = false) }
        }

        fun retryHandshake() {
            feedback.update { it.copy(noticeDismissed = false) }
            val session: SessionState = sessionController.state.value
            if (session is SessionState.Ready || session is SessionState.SetupRequired) {
                return
            }
            val targetId: String? = feedback.value.errorProfileId ?: state.value.currentProfileId
            if (targetId != null) {
                viewModelScope.launch {
                    val token: Secret? = profileRepository.storedCredential(ProfileId(targetId))
                    launchProfileLogin(profileId = targetId, overrideToken = token)
                }
            } else {
                activeLoginJob?.cancel()
                val job: Job =
                    viewModelScope.launch {
                        try {
                            sessionController.retry()
                        } catch (_: CancellationException) {
                            // 用户主动取消重连时保持静默退出
                        }
                    }
                activeLoginJob = job
                job.invokeOnCompletion {
                    if (activeLoginJob === job) {
                        activeLoginJob = null
                    }
                }
            }
        }

        fun dismissNotice() {
            feedback.update { it.copy(noticeDismissed = true, errorProfileId = null) }
        }

        fun dismissFeedback() {
            feedback.update { it.copy(submitState = SubmitState.Idle, localWriteFailed = false) }
        }

        // ---- 内部登录执行与辅助方法 ----

        private fun launchProfileLogin(
            profileId: String,
            overrideToken: Secret?,
        ) {
            activeLoginJob?.cancel()
            val job: Job =
                viewModelScope.launch {
                    performProfileLogin(profileId = profileId, overrideToken = overrideToken)
                }
            activeLoginJob = job
            job.invokeOnCompletion {
                if (activeLoginJob === job) {
                    activeLoginJob = null
                }
            }
        }

        private suspend fun performProfileLogin(
            profileId: String,
            overrideToken: Secret?,
        ) {
            errorFeedbackClearJob?.cancel()
            errorFeedbackClearJob = null
            feedback.update {
                it.copy(
                    connectingProfileId = profileId,
                    errorProfileId = null,
                    explicitErrorField = null,
                    clearedErrorFields = emptySet(),
                    submitState = SubmitState.Submitting,
                    attempt = it.attempt + 1,
                    certificate = null,
                    certificateFailed = false,
                    localWriteFailed = false,
                    noticeDismissed = false,
                )
            }
            try {
                val targetId = ProfileId(profileId)
                val currentId: ProfileId? = profileRepository.currentProfileId.first()
                if (currentId != targetId) {
                    sessionController.selectProfile(targetId)
                } else {
                    val currentSession: SessionState = sessionController.state.value
                    if (currentSession !is SessionState.NeedsLogin && currentSession !is SessionState.Ready) {
                        sessionController.connect()
                    }
                }
                completeLoginAfterSessionHandshake(
                    profileId = profileId,
                    submitToken = overrideToken ?: profileRepository.storedCredential(targetId),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                feedback.update { current ->
                    current.copy(
                        connectingProfileId = if (current.connectingProfileId == profileId) null else current.connectingProfileId,
                        submitState = if (current.submitState is SubmitState.Submitting) SubmitState.Idle else current.submitState,
                    )
                }
            }
        }

        private suspend fun completeLoginAfterSessionHandshake(
            profileId: String,
            submitToken: Secret?,
        ) {
            feedback.update { current ->
                current.copy(
                    connectingProfileId = profileId,
                    submitState = SubmitState.Submitting,
                )
            }
            val session: SessionState = sessionController.state.value
            val loginFailure: ApiError? =
                if (session is SessionState.NeedsLogin && submitToken != null) {
                    when (val result = sessionController.login(submitToken, rememberToken = true)) {
                        is ApiResult.Success -> null
                        is ApiResult.Failure -> result.error
                    }
                } else {
                    null
                }
            val afterLogin: SessionState = sessionController.state.value
            val reachedTarget: Boolean =
                afterLogin is SessionState.Ready || afterLogin is SessionState.SetupRequired
            feedback.update { current ->
                current.copy(
                    connectingProfileId = null,
                    errorProfileId = if (reachedTarget) null else profileId,
                    explicitErrorField = null,
                    clearedErrorFields = emptySet(),
                    submitState = loginFailure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
                    localWriteFailed =
                        current.localWriteFailed ||
                            (loginFailure is ApiError.Business && loginFailure.request.method == "LOCAL"),
                )
            }
            if (reachedTarget) {
                collapseExpandedEditor()
            }
        }

        private fun parseAndStagePairingCode(rawText: String) {
            val trimmed: String = rawText.trim()
            if (trimmed.isEmpty()) {
                bridgeState.update { it.copy(pairingCodeError = true, pairingErrorMessage = null) }
                return
            }
            val parsed: BridgePairingPayload? =
                try {
                    BridgePairingCodec.decode(trimmed)
                } catch (_: IllegalArgumentException) {
                    null
                }
            if (parsed == null) {
                pendingPairingPayload = null
                bridgeState.update {
                    it.copy(
                        pairingCodeInput = trimmed,
                        pairingCodeError = true,
                        pendingPairPeersSummary = null,
                        pendingPairFingerprintShort = null,
                    )
                }
                return
            }
            pendingPairingPayload = parsed
            val shortFp: String =
                parsed.certFingerprintSha256
                    .take(16)
                    .uppercase()
                    .chunked(2)
                    .joinToString(":")
            bridgeState.update {
                it.copy(
                    mode = LoginMode.Bridge,
                    pairingCodeInput = trimmed,
                    pairingCodeError = false,
                    pairingErrorMessage = null,
                    pendingPairPeersSummary = parsed.peers.joinToString("\n"),
                    pendingPairFingerprintShort = shortFp,
                )
            }
        }

        private suspend fun releasePendingBridgeSession(sendCancel: Boolean) {
            pairingJob?.cancel()
            pairingJob = null
            val activeSession: BridgePendingPairingSession? = pendingBridgeSession
            pendingBridgeSession = null
            if (activeSession != null) {
                if (sendCancel) {
                    activeSession.cancel()
                } else {
                    activeSession.close()
                }
            }
        }

        private fun validateRequiredToken(tokenText: String): TokenInputError? =
            when {
                tokenText.isEmpty() -> TokenInputError.Required
                TokenRules.validateConnectionToken(tokenText) != null -> TokenInputError.NotTransportable
                else -> null
            }

        private fun isRemoteCleartextAddress(rawAddress: String): Boolean =
            (EndpointInput.parse(rawAddress) as? EndpointParseResult.Parsed)
                ?.endpoint
                ?.let { endpoint -> endpoint.scheme == Scheme.Http && !isLocalLoopbackHost(endpoint.host) } == true

        internal companion object {
            /** 地址输入停止后的明文 HTTP 检测延迟（5 秒）。 */
            internal const val CLEARTEXT_DETECT_DEBOUNCE_MILLIS: Long = 5_000L

            /** 非交互型登录失败提示的自动消失时长（5 秒）。 */
            internal const val ERROR_FEEDBACK_AUTO_DISMISS_MILLIS: Long = 5_000L

            private const val DEFAULT_BRIDGE_INSTANCE_NAME: String = "远程 MaiBot"
            private val DEFAULT_RETRY_AFTER: Duration = Duration.ofSeconds(30)

            private fun defaultDeviceModel(): String =
                Build.MODEL
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "MaiPanel Android"

            private fun formatPairingError(error: ApiError): String =
                when (error) {
                    is ApiError.Business -> error.message ?: "配对码已过期或已被使用，请重新生成"
                    is ApiError.Http -> error.message ?: "网关拒绝了配对请求（${error.status}）"
                    is ApiError.Network -> "无法通过远程隧道连接到网关，请检查 MaiPanel-Bridge 插件是否处于运行状态"
                    is ApiError.Contract -> error.reason
                    is ApiError.Unauthorized -> "设备身份校验未通过"
                    is ApiError.RateLimited -> "请求过于频繁，请稍后重试"
                    is ApiError.Validation -> error.message ?: error.fieldErrors.firstOrNull()?.message ?: "配对参数不合法"
                }
        }
    }

private fun resolveInstanceErrorField(
    profile: BackendProfile?,
    session: SessionState,
    submitState: SubmitState,
    explicitField: InstanceErrorField?,
    clearedFields: Set<InstanceErrorField>,
): InstanceErrorField {
    val raw: InstanceErrorField =
        when {
            explicitField != null -> {
                explicitField
            }

            submitState is SubmitState.Failed -> {
                when (val error: ApiError = submitState.error) {
                    is ApiError.Unauthorized,
                    is ApiError.RateLimited,
                    -> {
                        InstanceErrorField.Token
                    }

                    is ApiError.Business -> {
                        if (error.request.method == "LOCAL") {
                            InstanceErrorField.CardOnly
                        } else {
                            InstanceErrorField.Token
                        }
                    }

                    is ApiError.Network -> {
                        if (profile?.isBridge == true) InstanceErrorField.CardOnly else InstanceErrorField.Address
                    }

                    is ApiError.Http,
                    is ApiError.Validation,
                    is ApiError.Contract,
                    -> {
                        InstanceErrorField.CardOnly
                    }
                }
            }

            session is SessionState.NeedsLogin -> {
                InstanceErrorField.Token
            }

            session is SessionState.Unreachable ||
                session is SessionState.NotMaiBot ||
                session is SessionState.Incompatible ||
                session is SessionState.LocalNetworkPermissionRequired -> {
                if (profile?.isBridge == true) InstanceErrorField.CardOnly else InstanceErrorField.Address
            }

            else -> {
                InstanceErrorField.CardOnly
            }
        }
    return if (raw in clearedFields) InstanceErrorField.CardOnly else raw
}

private data class CreateFormLocalState(
    val dialogOpen: Boolean = false,
    val displayName: String = "",
    val address: String = "",
    val cleartextWarning: Boolean = false,
    val displayNameError: DisplayNameError? = null,
    val addressError: EndpointFieldError? = null,
    val tokenError: TokenInputError? = null,
    val saving: Boolean = false,
)

private data class EditFormLocalState(
    val expandedProfileId: String? = null,
    val isBridge: Boolean = false,
    val displayName: String = "",
    val address: String = "",
    val cleartextWarning: Boolean = false,
    val hasSavedToken: Boolean = false,
    val displayNameError: DisplayNameError? = null,
    val addressError: EndpointFieldError? = null,
    val tokenError: TokenInputError? = null,
    val saving: Boolean = false,
    val bridgeDeviceId: String? = null,
    val bridgePeers: List<String> = emptyList(),
)

private data class LoginFeedbackState(
    val connectingProfileId: String? = null,
    val errorProfileId: String? = null,
    val explicitErrorField: InstanceErrorField? = null,
    val clearedErrorFields: Set<InstanceErrorField> = emptySet(),
    val selectionMode: Boolean = false,
    val selectedProfileIds: Set<String> = emptySet(),
    val pendingDeleteProfileIds: Set<String> = emptySet(),
    val pendingDeleteProfileName: String = "",
    val submitState: SubmitState = SubmitState.Idle,
    val attempt: Long = 0L,
    val certificate: CertificateUi? = null,
    val certificateLoading: Boolean = false,
    val certificateFailed: Boolean = false,
    val localWriteFailed: Boolean = false,
    val noticeDismissed: Boolean = false,
)

private data class BridgeLocalState(
    val mode: LoginMode = LoginMode.Direct,
    val pairingCodeInput: String = "",
    val pairingCodeError: Boolean = false,
    val pendingPairPeersSummary: String? = null,
    val pendingPairFingerprintShort: String? = null,
    val pairingStep: BridgePairingStepUi? = null,
    val pairingErrorMessage: String? = null,
    val scannerOpen: Boolean = false,
    val awaitingBridgeLogin: Boolean = false,
    val pendingBridgeServerName: String = "",
    val createBridgeDisplayName: String = "",
    val createBridgeDisplayNameError: DisplayNameError? = null,
    val pendingBridgeDeviceId: String = "",
    val pendingBridgePeersSummary: String? = null,
    val pendingBridgeFingerprintShort: String? = null,
    val bridgeLoginTokenError: String? = null,
    val bridgeLoginRetryAfter: Duration? = null,
    val bridgeLoginAttempt: Long = 0L,
)

private data class AutoDismissFeedbackSignature(
    val session: SessionState,
    val submitState: SubmitState,
    val errorProfileId: String?,
    val localWriteFailed: Boolean,
    val attempt: Long,
)

private fun resolveAutoDismissFeedbackSignature(
    session: SessionState,
    fb: LoginFeedbackState,
): AutoDismissFeedbackSignature? {
    if (fb.connectingProfileId != null || session is SessionState.Connecting) {
        return null
    }
    val hasPersistentBlocker: Boolean =
        session is SessionState.LocalNetworkPermissionRequired ||
            (session is SessionState.Unreachable && session.failure == NetworkFailure.UntrustedCertificate) ||
            (session is SessionState.NeedsLogin && session.retryAfter != null) ||
            (fb.submitState is SubmitState.Failed && fb.submitState.error is ApiError.RateLimited) ||
            fb.explicitErrorField == InstanceErrorField.Token
    if (hasPersistentBlocker) {
        return null
    }
    val hasSessionError: Boolean =
        !fb.noticeDismissed &&
            (
                session is SessionState.Unreachable ||
                    session is SessionState.NotMaiBot ||
                    session is SessionState.Incompatible ||
                    (session is SessionState.NeedsLogin && !session.message.isNullOrBlank())
            )
    val hasTransientError: Boolean =
        hasSessionError ||
            fb.submitState is SubmitState.Failed ||
            fb.localWriteFailed
    if (!hasTransientError) {
        return null
    }
    return AutoDismissFeedbackSignature(
        session = session,
        submitState = fb.submitState,
        errorProfileId = fb.errorProfileId,
        localWriteFailed = fb.localWriteFailed,
        attempt = fb.attempt,
    )
}

private fun SessionState.toNotice(): ConnectionNoticeUi? =
    when (this) {
        is SessionState.Unreachable -> {
            ConnectionNoticeUi.Unreachable(failure = failure?.toUi())
        }

        SessionState.NotMaiBot -> {
            ConnectionNoticeUi.NotMaiBot
        }

        is SessionState.Incompatible -> {
            ConnectionNoticeUi.Incompatible(
                serverVersion = serverVersion.toString(),
                minSupported = minSupported.toString(),
                maxSupported = maxSupported.toString(),
                excluded = excluded,
            )
        }

        SessionState.LocalNetworkPermissionRequired -> {
            ConnectionNoticeUi.LocalNetworkPermissionRequired
        }

        SessionState.NoProfile,
        SessionState.Connecting,
        is SessionState.NeedsLogin,
        is SessionState.SetupRequired,
        is SessionState.Ready,
        -> {
            null
        }
    }
