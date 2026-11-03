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
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionConclusion
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.connection.domain.EndpointInput
import io.github.chinokou.maipanel.feature.connection.domain.EndpointParseResult
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.ui.model.addressText
import io.github.chinokou.maipanel.feature.connection.ui.model.toUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/**
 * 实例编辑页的 ViewModel（docs/ARCHITECTURE.md §6.1 第 2 条、§6.7）。
 *
 * "测试连接"处理未保存的输入：先经本地网络门禁，再用匿名会话执行 health 与版本协商；证书不受信任时
 * 显示指纹，确认后以 `PinnedCertificate` 保存并重新测试。明文端点在使用前要求确认。保存与删除的
 * `IOException` 显示为"本机数据写入失败"，页面上的输入保持不变。
 */
@HiltViewModel(assistedFactory = ProfileEditorViewModel.Factory::class)
internal class ProfileEditorViewModel
    @AssistedInject
    constructor(
        private val profileRepository: ProfileRepository,
        private val connectionTester: ConnectionTester,
        @Assisted private val destination: ConnectionDestination.ProfileEditor,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ProfileEditorUiState> =
            MutableStateFlow(
                ProfileEditorUiState(
                    isNew = destination.profileId == null,
                    loading = destination.profileId != null,
                ),
            )

        /** 页面状态。 */
        val state: StateFlow<ProfileEditorUiState> = mutableState.asStateFlow()

        private var loaded: BackendProfile? = null

        private var trustPolicy: TrustPolicy = TrustPolicy.System

        private var cleartextAcknowledged: Boolean = false

        private var pendingCertificate: PresentedCertificate? = null

        private var pendingAction: EditorPendingAction? = null

        private var loadedAddress: String = ""

        private var loadedDisplayName: String = ""

        init {
            val profileId: String? = destination.profileId
            if (profileId != null) {
                viewModelScope.launch {
                    val profile: BackendProfile? = profileRepository.profile(ProfileId(profileId))
                    if (profile != null) {
                        loaded = profile
                        trustPolicy = profile.trustPolicy
                        cleartextAcknowledged = profile.cleartextAcknowledged
                        loadedAddress = profile.endpoint.addressText()
                        loadedDisplayName = profile.displayName
                        mutableState.update { current ->
                            current.copy(
                                loading = false,
                                address = loadedAddress,
                                displayName = loadedDisplayName,
                                dirty = false,
                            )
                        }
                    } else {
                        mutableState.update { current -> current.copy(loading = false) }
                    }
                }
            }
        }

        /** 地址输入变化。 */
        fun onAddressChange(text: String) {
            mutableState.update { current ->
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
            mutableState.update { current ->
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
                mutableState.update { current -> current.copy(pendingCleartext = true) }
                return
            }
            runTest(endpoint)
        }

        /** 确认明文连接；随后继续被暂停的操作。 */
        fun confirmCleartext() {
            cleartextAcknowledged = true
            mutableState.update { current -> current.copy(pendingCleartext = false) }
            val action: EditorPendingAction = pendingAction ?: return
            pendingAction = null
            when (action) {
                EditorPendingAction.Test -> testConnection()
                EditorPendingAction.Save -> save()
            }
        }

        /** 取消明文确认。 */
        fun dismissCleartext() {
            pendingAction = null
            mutableState.update { current -> current.copy(pendingCleartext = false) }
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

        /** 保存实例。 */
        fun save() {
            val endpoint: ServerEndpoint = parseEndpoint() ?: return
            val name: String = mutableState.value.displayName.trim()
            if (name.length > MAX_DISPLAY_NAME_LENGTH) {
                mutableState.update { current -> current.copy(displayNameError = DisplayNameError.TooLong) }
                return
            }
            if (endpoint.scheme == Scheme.Http && !cleartextAcknowledged) {
                pendingAction = EditorPendingAction.Save
                mutableState.update { current -> current.copy(pendingCleartext = true) }
                return
            }
            performSave(endpoint = endpoint, displayName = name.ifEmpty { endpoint.host })
        }

        /** 请求删除实例，等待确认。 */
        fun requestDelete() {
            if (mutableState.value.isNew) {
                return
            }
            mutableState.update { current -> current.copy(showDeleteConfirmation = true) }
        }

        /** 取消删除。 */
        fun dismissDelete() {
            mutableState.update { current -> current.copy(showDeleteConfirmation = false) }
        }

        /** 确认删除当前实例。 */
        fun confirmDelete() {
            val profileId: String = destination.profileId ?: return
            mutableState.update { current -> current.copy(showDeleteConfirmation = false) }
            viewModelScope.launch {
                try {
                    profileRepository.delete(ProfileId(profileId))
                    mutableState.update { current -> current.copy(finished = true) }
                } catch (_: IOException) {
                    mutableState.update { current -> current.copy(localWriteFailed = true) }
                }
            }
        }

        /** 页面处理完毕一次性导航后调用。 */
        fun consumeFinished() {
            mutableState.update { current -> current.copy(finished = false) }
        }

        /** 关闭提示。 */
        fun dismissFeedback() {
            mutableState.update { current -> current.copy(localWriteFailed = false, testState = SubmitState.Idle) }
        }

        private fun runTest(endpoint: ServerEndpoint) {
            viewModelScope.launch {
                mutableState.update { current -> current.copy(testState = SubmitState.Submitting, testResult = null) }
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
                        mutableState.update { current ->
                            current.copy(testState = SubmitState.Idle, testResult = conclusion.toUi())
                        }
                    }

                    is ApiResult.Failure -> {
                        pendingCertificate = null
                        mutableState.update { current ->
                            current.copy(testState = SubmitState.Failed(result.error))
                        }
                    }
                }
            }
        }

        private fun performSave(
            endpoint: ServerEndpoint,
            displayName: String,
        ) {
            viewModelScope.launch {
                mutableState.update { current -> current.copy(submitState = SubmitState.Submitting) }
                try {
                    profileRepository.save(
                        profileId = destination.profileId?.let { value -> ProfileId(value) },
                        displayName = displayName,
                        endpoint = endpoint,
                        trustPolicy = trustPolicy,
                        cleartextAcknowledged = cleartextAcknowledged,
                    )
                    mutableState.update { current ->
                        current.copy(submitState = SubmitState.Succeeded, finished = true, dirty = false)
                    }
                } catch (_: IOException) {
                    mutableState.update { current ->
                        current.copy(submitState = SubmitState.Idle, localWriteFailed = true)
                    }
                }
            }
        }

        private fun parseEndpoint(): ServerEndpoint? =
            when (val parsed = EndpointInput.parse(mutableState.value.address)) {
                is EndpointParseResult.Parsed -> {
                    parsed.endpoint
                }

                is EndpointParseResult.Invalid -> {
                    mutableState.update { current -> current.copy(addressError = parsed.error) }
                    null
                }
            }

        private fun isDirty(
            address: String,
            displayName: String,
        ): Boolean =
            if (mutableState.value.isNew) {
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
