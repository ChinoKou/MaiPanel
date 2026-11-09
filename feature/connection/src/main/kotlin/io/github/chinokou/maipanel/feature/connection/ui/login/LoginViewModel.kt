package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionConclusion
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.connection.domain.EndpointInput
import io.github.chinokou.maipanel.feature.connection.domain.EndpointParseResult
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.domain.TokenRules
import io.github.chinokou.maipanel.feature.connection.domain.isLocalLoopbackHost
import io.github.chinokou.maipanel.feature.connection.ui.history.ConnectionHistorySelection
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.DisplayNameError
import io.github.chinokou.maipanel.feature.connection.ui.model.TokenInputError
import io.github.chinokou.maipanel.feature.connection.ui.model.addressText
import io.github.chinokou.maipanel.feature.connection.ui.model.toUi
import io.github.chinokou.maipanel.feature.connection.ui.model.validateDisplayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/**
 * 登录页的 ViewModel（docs/ARCHITECTURE.md §6.1 第 5 条、§6.3 第 2 条、§10.1）。
 *
 * 页面同时负责首次连接的实例创建与已有实例的登录。提交时先校验输入与明文确认，经
 * [ProfileRepository.save] 保存档案并在需要时切换到选中的实例，会话落到 `NeedsLogin` 时再用输入的
 * 令牌执行 `auth/verify`。证书确认与本地网络授权都在这页完成；连接失败只会更新页面状态，不离开这一页。
 * 令牌只在 [tokenState] 与提交瞬间构造的 `Secret` 中，UiState 不含凭证。已保存的令牌在登录页回填到
 * [tokenState]，连接成功后清除。
 */
@HiltViewModel
internal class LoginViewModel
    @Inject
    constructor(
        private val sessionController: SessionController,
        private val profileRepository: ProfileRepository,
        private val connectionTester: ConnectionTester,
        private val historySelection: ConnectionHistorySelection,
    ) : ViewModel() {
        /** 令牌输入；明文只在这个 ViewModel 的内存中。 */
        val tokenState: TextFieldState = TextFieldState()

        private val form: MutableStateFlow<LoginFormState> = MutableStateFlow(LoginFormState())
        private val feedback: MutableStateFlow<LoginFeedbackState> = MutableStateFlow(LoginFeedbackState())

        private var trustPolicy: TrustPolicy = TrustPolicy.System
        private var cleartextAcknowledged: Boolean = false
        private var pendingCertificate: PresentedCertificate? = null

        /**
         * 页面状态。
         *
         * `hasSavedToken` 表示表单背后存在可用的已保存令牌；当前实例需要登录时仍保留该值，
         * 令牌框为空时提交会使用它。
         */
        val state: StateFlow<LoginUiState> =
            combine(
                form,
                profileRepository.profiles,
                profileRepository.currentProfileId,
                sessionController.state,
                feedback,
            ) { form, profiles, currentId, session, feedback ->
                val sessionApplies: Boolean =
                    form.selectedProfileId != null && form.selectedProfileId == currentId?.value
                val needsLogin: Boolean = session is SessionState.NeedsLogin && sessionApplies
                LoginUiState(
                    savedInstances =
                        profiles
                            .sortedWith(
                                compareByDescending<BackendProfile> { profile -> profile.id.value == currentId?.value }
                                    .thenBy { profile -> profile.displayName },
                            ).map { profile ->
                                SavedInstanceUi(
                                    id = profile.id.value,
                                    displayName = profile.displayName,
                                    address = profile.endpoint.addressText(),
                                    autoLogin = profile.autoLogin,
                                )
                            },
                    currentProfileId = currentId?.value,
                    selectedProfileId = form.selectedProfileId,
                    displayName = form.displayName,
                    address = form.address,
                    addressError = form.addressError,
                    displayNameError = form.displayNameError,
                    tokenError = form.tokenError,
                    hasSavedToken = form.hasSavedToken,
                    tokenPrefilled = form.tokenPrefilled,
                    autoLogin = form.autoLogin,
                    rememberToken = form.rememberToken,
                    needsLogin = needsLogin,
                    retryAfter = (session as? SessionState.NeedsLogin)?.retryAfter?.takeIf { sessionApplies },
                    attempt = feedback.attempt,
                    sessionMessage = (session as? SessionState.NeedsLogin)?.message?.takeIf { sessionApplies },
                    submitState = feedback.submitState,
                    connecting = (session is SessionState.Connecting && sessionApplies) || feedback.submitState is SubmitState.Submitting,
                    setupRequired = session is SessionState.SetupRequired,
                    notice = if (sessionApplies && !feedback.noticeDismissed) session.toNotice() else null,
                    cleartext =
                        (EndpointInput.parse(form.address) as? EndpointParseResult.Parsed)
                            ?.endpoint
                            ?.let { endpoint -> endpoint.scheme == Scheme.Http && !isLocalLoopbackHost(endpoint.host) } ==
                            true,
                    certificate = feedback.certificate,
                    certificateLoading = feedback.certificateLoading,
                    certificateFailed = feedback.certificateFailed,
                    localWriteFailed = feedback.localWriteFailed,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = LoginUiState(),
            )

        init {
            viewModelScope.launch {
                historySelection.events.collect { profileId -> selectInstance(profileId) }
            }
            viewModelScope.launch {
                val profile: BackendProfile = profileRepository.currentProfile() ?: return@launch
                val storedToken: Secret? = profileRepository.storedCredential(profile.id)
                val untouched: Boolean =
                    form.value.selectedProfileId == null &&
                        form.value.address.isEmpty() &&
                        form.value.displayName.isEmpty()
                trustPolicy = profile.trustPolicy
                cleartextAcknowledged = profile.cleartextAcknowledged
                form.update { current ->
                    if (!untouched) {
                        current
                    } else {
                        current.copy(
                            selectedProfileId = profile.id.value,
                            displayName = profile.displayName,
                            address = profile.endpoint.addressText(),
                            hasSavedToken = storedToken != null,
                            autoLogin = profile.autoLogin && storedToken != null,
                            rememberToken = storedToken != null,
                            tokenPrefilled = storedToken != null,
                        )
                    }
                }
                if (untouched) {
                    tokenState.setTextAndPlaceCursorAtEnd(storedToken?.let(::revealStoredToken).orEmpty())
                }
            }
            // 实例被其他页面删除后，表单回到新建实例；名称与地址保留，可直接重新添加。
            viewModelScope.launch {
                profileRepository.profiles.collect { profiles ->
                    val selectedId: String = form.value.selectedProfileId ?: return@collect
                    if (profiles.none { profile -> profile.id.value == selectedId }) {
                        tokenState.setTextAndPlaceCursorAtEnd("")
                        form.update { current -> current.copy(selectedProfileId = null, hasSavedToken = false, tokenError = null) }
                        clearFeedback()
                    }
                }
            }
            // 其他页面切换当前实例后，登录页表单跟随新的当前实例，避免提交时又切回旧实例。
            viewModelScope.launch {
                profileRepository.currentProfileId.collect { currentId ->
                    val selectedId: String = form.value.selectedProfileId ?: return@collect
                    val newId: String = currentId?.value ?: return@collect
                    if (selectedId != newId) {
                        selectInstance(newId)
                    }
                }
            }
        }

        /** 选择历史连接中的实例；null 表示新建实例。 */
        fun selectInstance(id: String?) {
            viewModelScope.launch {
                if (id == null) {
                    trustPolicy = TrustPolicy.System
                    cleartextAcknowledged = false
                    tokenState.setTextAndPlaceCursorAtEnd("")
                    form.value =
                        form.value.copy(
                            selectedProfileId = null,
                            displayName = "",
                            address = "",
                            hasSavedToken = false,
                            autoLogin = false,
                            rememberToken = true,
                            tokenPrefilled = false,
                            addressError = null,
                            displayNameError = null,
                            tokenError = null,
                        )
                    clearFeedback()
                    return@launch
                }
                val profileId: ProfileId = ProfileId(id)
                val profile: BackendProfile = profileRepository.profile(profileId) ?: return@launch
                val storedToken: Secret? = profileRepository.storedCredential(profileId)
                trustPolicy = profile.trustPolicy
                cleartextAcknowledged = profile.cleartextAcknowledged
                tokenState.setTextAndPlaceCursorAtEnd(storedToken?.let(::revealStoredToken).orEmpty())
                form.value =
                    form.value.copy(
                        selectedProfileId = id,
                        displayName = profile.displayName,
                        address = profile.endpoint.addressText(),
                        hasSavedToken = storedToken != null,
                        autoLogin = profile.autoLogin && storedToken != null,
                        rememberToken = storedToken != null,
                        tokenPrefilled = storedToken != null,
                        addressError = null,
                        displayNameError = null,
                        tokenError = null,
                    )
                clearFeedback()
            }
        }

        /** 自动登录开关；开启时必须记住令牌。 */
        fun onAutoLoginChange(enabled: Boolean) {
            form.update { current ->
                current.copy(
                    autoLogin = enabled,
                    rememberToken = if (enabled) true else current.rememberToken,
                )
            }
        }

        /** 记住令牌开关；关闭时同时关闭自动登录。 */
        fun onRememberTokenChange(enabled: Boolean) {
            form.update { current ->
                current.copy(
                    rememberToken = enabled,
                    autoLogin = if (enabled) current.autoLogin else false,
                )
            }
        }

        /** 显示名称输入变化。 */
        fun onDisplayNameChange(text: String) {
            form.update { current -> current.copy(displayName = text, displayNameError = null) }
        }

        /** 地址输入变化；上一次连接得到的证书不再对应当前地址。 */
        fun onAddressChange(text: String) {
            pendingCertificate = null
            feedback.update { current -> current.copy(certificate = null, certificateFailed = false, localWriteFailed = false) }
            form.update { current -> current.copy(address = text, addressError = null) }
        }

        /** 提交连接或登录。 */
        fun connect() {
            val current: LoginUiState = state.value
            if (current.connecting || current.setupRequired) {
                return
            }
            val formState: LoginFormState = form.value
            val endpoint: ServerEndpoint =
                when (val parsed = EndpointInput.parse(formState.address)) {
                    is EndpointParseResult.Parsed -> {
                        parsed.endpoint
                    }

                    is EndpointParseResult.Invalid -> {
                        form.update { it.copy(addressError = parsed.error) }
                        return
                    }
                }
            val tokenText: String = tokenState.text.toString()
            val typedToken: Secret? = tokenText.takeIf { text -> text.isNotEmpty() }?.let(Secret::of)
            val rejection = typedToken?.let { TokenRules.validateConnectionToken(tokenText) }
            val tokenError: TokenInputError? =
                when {
                    typedToken == null && (formState.selectedProfileId == null || !current.hasSavedToken) -> {
                        TokenInputError.Required
                    }

                    rejection != null -> {
                        TokenInputError.NotTransportable
                    }

                    else -> {
                        null
                    }
                }
            if (tokenError != null) {
                form.update { it.copy(tokenError = tokenError) }
                return
            }
            val name: String = formState.displayName.trim()
            val nameError: DisplayNameError? = validateDisplayName(name)
            if (nameError != null) {
                form.update { it.copy(displayNameError = nameError) }
                return
            }
            if (endpoint.scheme == Scheme.Http) {
                cleartextAcknowledged = true
            }
            performConnect(endpoint = endpoint, connectionToken = typedToken)
        }

        /** 读取服务端证书的指纹；读取失败保留重试入口。 */
        fun loadCertificate() {
            if (feedback.value.certificateLoading) {
                return
            }
            val endpoint: ServerEndpoint =
                when (val parsed = EndpointInput.parse(form.value.address)) {
                    is EndpointParseResult.Parsed -> {
                        parsed.endpoint
                    }

                    is EndpointParseResult.Invalid -> {
                        form.update { it.copy(addressError = parsed.error) }
                        return
                    }
                }
            viewModelScope.launch {
                feedback.update { it.copy(certificateLoading = true, certificateFailed = false) }
                when (val result = connectionTester.test(endpoint, trustPolicy, cleartextAcknowledged)) {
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

        /** 确认证书指纹并重新连接；固定后的信任策略随档案保存。 */
        fun confirmCertificate() {
            val certificate: PresentedCertificate = pendingCertificate ?: return
            if (!certificate.hostMatches) {
                return
            }
            trustPolicy = TrustPolicy.PinnedCertificate(sha256 = certificate.sha256)
            pendingCertificate = null
            feedback.update { it.copy(certificate = null, certificateFailed = false) }
            connect()
        }

        /** 关闭证书确认。 */
        fun dismissCertificate() {
            pendingCertificate = null
            feedback.update { it.copy(certificate = null, certificateFailed = false) }
        }

        /** 本地网络授权返回后重新握手；其他连接失败由登录按钮重新提交。 */
        fun retryHandshake() {
            feedback.update { it.copy(noticeDismissed = false) }
            viewModelScope.launch {
                val session: SessionState = sessionController.state.value
                if (session is SessionState.Ready || session is SessionState.SetupRequired) {
                    return@launch
                }
                sessionController.retry()
            }
        }

        /** 关闭失败说明；下一次提交或重试时重新显示。 */
        fun dismissNotice() {
            feedback.update { it.copy(noticeDismissed = true) }
        }

        /** 关闭提交结果提示。 */
        fun dismissFeedback() {
            feedback.update { it.copy(submitState = SubmitState.Idle) }
        }

        /** 登录页重新显示时，令牌框为空就回填当前实例保存的令牌。 */
        fun refreshSavedToken() {
            viewModelScope.launch {
                if (tokenState.text.isNotEmpty()) {
                    return@launch
                }
                val profileId: ProfileId = form.value.selectedProfileId?.let(::ProfileId) ?: return@launch
                val storedToken: Secret = profileRepository.storedCredential(profileId) ?: return@launch
                tokenState.setTextAndPlaceCursorAtEnd(revealStoredToken(storedToken))
                form.update { it.copy(tokenPrefilled = true) }
            }
        }

        private fun performConnect(
            endpoint: ServerEndpoint,
            connectionToken: Secret?,
        ) {
            viewModelScope.launch {
                try {
                    val rememberToken: Boolean = form.value.rememberToken
                    val autoLogin: Boolean = form.value.autoLogin && rememberToken
                    feedback.update {
                        it.copy(
                            submitState = SubmitState.Submitting,
                            attempt = it.attempt + 1,
                            certificate = null,
                            certificateFailed = false,
                            localWriteFailed = false,
                            noticeDismissed = false,
                        )
                    }
                    form.update { it.copy(tokenError = null) }
                    val profileIdBeforeSave: ProfileId? = form.value.selectedProfileId?.let(::ProfileId)
                    val saveToken: Secret? =
                        connectionToken ?: profileIdBeforeSave?.let { id -> profileRepository.storedCredential(id) }
                    val saved: Boolean =
                        try {
                            val outcome =
                                profileRepository.save(
                                    profileId = profileIdBeforeSave,
                                    displayName =
                                        form.value.displayName
                                            .trim()
                                            .ifEmpty { endpoint.host },
                                    endpoint = endpoint,
                                    trustPolicy = trustPolicy,
                                    cleartextAcknowledged = cleartextAcknowledged,
                                    connectionToken = saveToken,
                                    autoLogin = autoLogin,
                                    rememberToken = rememberToken,
                                )
                            form.update { current ->
                                current.copy(
                                    selectedProfileId = outcome.profile.id.value,
                                    displayName = outcome.profile.displayName,
                                    address = outcome.profile.endpoint.addressText(),
                                    hasSavedToken =
                                        rememberToken &&
                                            !outcome.credentialSaveFailed &&
                                            (current.hasSavedToken || saveToken != null),
                                    autoLogin = current.autoLogin && rememberToken,
                                    rememberToken = current.rememberToken,
                                )
                            }
                            if (outcome.credentialSaveFailed) {
                                feedback.update { it.copy(localWriteFailed = true) }
                            }
                            val currentId: ProfileId? = profileRepository.currentProfileId.first()
                            if (currentId != outcome.profile.id) {
                                sessionController.selectProfile(outcome.profile.id)
                            }
                            true
                        } catch (_: IOException) {
                            feedback.update { it.copy(submitState = SubmitState.Idle, localWriteFailed = true) }
                            false
                        }
                    if (!saved) {
                        return@launch
                    }
                    val profileId: ProfileId? = form.value.selectedProfileId?.let(::ProfileId)
                    val submitToken: Secret? =
                        saveToken ?: profileId?.let { id -> profileRepository.storedCredential(id) }
                    val session: SessionState = sessionController.state.value
                    val loginFailure =
                        if (session is SessionState.NeedsLogin && submitToken != null) {
                            when (val result = sessionController.login(submitToken, rememberToken = rememberToken)) {
                                is ApiResult.Success -> null
                                is ApiResult.Failure -> result.error
                            }
                        } else {
                            null
                        }
                    feedback.update {
                        it.copy(
                            submitState = loginFailure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
                            localWriteFailed =
                                it.localWriteFailed ||
                                    (loginFailure is ApiError.Business && loginFailure.request.method == "LOCAL"),
                        )
                    }
                    val afterLogin: SessionState = sessionController.state.value
                    val loginReachedHome: Boolean =
                        afterLogin is SessionState.Ready || afterLogin is SessionState.SetupRequired
                    if (loginFailure == null && submitToken != null && loginReachedHome) {
                        tokenState.setTextAndPlaceCursorAtEnd("")
                    }
                } finally {
                    // 协程被取消或出现未预期的失败时也要停掉按钮的进度，避免页面一直转圈。
                    if (feedback.value.submitState is SubmitState.Submitting) {
                        feedback.update { it.copy(submitState = SubmitState.Idle) }
                    }
                }
            }
        }

        /** 清空上一次提交的本地结果，保留尝试计数。 */
        private fun clearFeedback() {
            feedback.update {
                it.copy(
                    submitState = SubmitState.Idle,
                    certificate = null,
                    certificateLoading = false,
                    certificateFailed = false,
                    localWriteFailed = false,
                    noticeDismissed = false,
                )
            }
        }
    }

/** 页面内表单的字段状态。 */
private data class LoginFormState(
    val selectedProfileId: String? = null,
    val displayName: String = "",
    val address: String = "",
    val hasSavedToken: Boolean = false,
    val autoLogin: Boolean = false,
    val rememberToken: Boolean = true,
    val addressError: EndpointFieldError? = null,
    val displayNameError: DisplayNameError? = null,
    val tokenError: TokenInputError? = null,
    val tokenPrefilled: Boolean = false,
)

/** 页面内与连接结果有关的状态。 */
private data class LoginFeedbackState(
    val submitState: SubmitState = SubmitState.Idle,
    val attempt: Long = 0L,
    val certificate: CertificateUi? = null,
    val certificateLoading: Boolean = false,
    val certificateFailed: Boolean = false,
    val localWriteFailed: Boolean = false,
    val noticeDismissed: Boolean = false,
)

/** 读取保存的访问令牌供登录页回填；准入位置由架构测试检查（docs/ARCHITECTURE.md R5）。 */
@ExposedSecretApi
private fun revealStoredToken(secret: Secret): String = secret.reveal()

/** 会话状态映射为页面说明。 */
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
