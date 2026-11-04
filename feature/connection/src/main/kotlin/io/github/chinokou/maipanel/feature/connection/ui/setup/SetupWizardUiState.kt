package io.github.chinokou.maipanel.feature.connection.ui.setup

import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState

/** 首次配置向导的步骤（docs/ARCHITECTURE.md §10.1）。 */
internal enum class SetupStep {
    /** 设置访问令牌。 */
    Token,

    /** Bot 资料与人格。 */
    Bot,

    /** 模型提供商与模型。 */
    Models,
}

/**
 * 首次配置向导的状态（docs/ARCHITECTURE.md §10.1、§11.1 第 4 条）。
 *
 * 不含 `Secret`、contract DTO 与网络类型；步骤条件来自会话状态，表单值在 [FormState] 中。
 */
internal data class SetupWizardUiState(
    val customTokenRequired: Boolean = false,
    val firstSetup: Boolean = false,
    val steps: List<SetupStep> = emptyList(),
    val step: SetupStep = SetupStep.Token,
    val token: TokenStepUiState = TokenStepUiState(),
    val bot: BotStepUiState = BotStepUiState(),
    val models: ModelsStepUiState = ModelsStepUiState(),
    val submitState: SubmitState = SubmitState.Idle,
    val contentState: ContentState<Unit> = ContentState.Content(Unit),
    val pendingDraft: DraftPromptUiState? = null,
    val pendingDiff: DiffPromptUiState? = null,
    val completed: Boolean = false,
)

/** 设置访问令牌一步的状态。 */
internal data class TokenStepUiState(
    val message: String? = null,
    val submitState: SubmitState = SubmitState.Idle,
)

/** Bot 资料与人格一步的状态。 */
internal data class BotStepUiState(
    val contentState: ContentState<Unit> = ContentState.Loading,
    val botForm: FormState? = null,
    val personalityForm: FormState? = null,
    val validationFailed: Boolean = false,
)

/** 模型提供商与模型一步的状态。 */
internal data class ModelsStepUiState(
    val contentState: ContentState<Unit> = ContentState.Loading,
    val templates: List<ProviderTemplateUi> = emptyList(),
    val selectedTemplateId: String? = null,
    val providerName: String = "",
    val baseUrl: String = "",
    val existingProviders: List<ProviderSummaryUi> = emptyList(),
    val modelOptions: List<String> = emptyList(),
    val manualModels: Boolean = false,
    val listState: ModelListUiState = ModelListUiState.Idle,
    val plannerModel: String = "",
    val replyerModel: String = "",
    val validationFailed: Boolean = false,
    val savedNotApplied: Boolean = false,
    /** 模板切换后递增，界面据此清空密钥输入。 */
    val keyInputGeneration: Long = 0L,
)

/** 提供商模板的显示信息。 */
internal data class ProviderTemplateUi(
    val id: String,
    val displayName: String,
    val providerName: String,
    val baseUrl: String,
)

/** 已保存提供商的摘要；不含密钥。 */
internal data class ProviderSummaryUi(
    val name: String,
    val hasApiKey: Boolean,
    val authType: String,
    val authHeaderName: String?,
    val authHeaderPrefix: String?,
    val authQueryName: String?,
)

/** 模型列表的读取状态。 */
internal sealed interface ModelListUiState {
    /** 还没有请求。 */
    data object Idle : ModelListUiState

    /** 正在请求。 */
    data object Loading : ModelListUiState

    /** 请求成功。 */
    data class Loaded(
        val count: Int,
    ) : ModelListUiState

    /** 请求失败；允许手动填写模型标识符。 */
    data class Failed(
        val manual: Boolean = true,
    ) : ModelListUiState
}

/** 草稿与服务端基线不一致时的提示：逐字段显示差异，由用户选择保留或放弃。 */
internal data class DraftPromptUiState(
    val entries: List<FieldDiff>,
)

/** 保存前服务端基线已变化时的提示：显示差异，由用户决定是否继续保存。 */
internal data class DiffPromptUiState(
    val entries: List<FieldDiff>,
    val summary: List<String> = emptyList(),
)
