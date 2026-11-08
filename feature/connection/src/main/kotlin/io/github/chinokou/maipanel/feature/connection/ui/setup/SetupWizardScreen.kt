package io.github.chinokou.maipanel.feature.connection.ui.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.textValue
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.form.ui.MaiFieldDiff
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 首次配置向导的页面（docs/ARCHITECTURE.md §10.1、§11.8）。
 *
 * 按步骤渲染编辑器模板：设置令牌、Bot 资料与人格、模型提供商与模型。草稿差异与基线变化提示
 * 复用同一模板；令牌输入包在 [SecureWindow] 中。
 *
 * @param state 页面状态。
 * @param modifier 修饰符。
 * @param callbacks 页面事件。
 */
@Composable
internal fun SetupWizardScreen(
    state: SetupWizardUiState,
    modifier: Modifier = Modifier,
    callbacks: SetupWizardCallbacks = SetupWizardCallbacks(),
) {
    val draftPrompt: DraftPromptUiState? = state.pendingDraft
    if (draftPrompt != null) {
        EditorPage(
            title = stringResource(R.string.connection_setup_draft_title),
            saveState = SubmitState.Idle,
            dirty = true,
            saveRequiresChanges = false,
            saveLabel = stringResource(R.string.connection_setup_keep_draft),
            onSave = callbacks.onKeepDraft,
            onDiscard = callbacks.onDiscardDraft,
            modifier = modifier,
        ) {
            MaiFieldDiff(entries = draftPrompt.entries)
        }
        return
    }
    val diffPrompt: DiffPromptUiState? = state.pendingDiff
    if (diffPrompt != null) {
        EditorPage(
            title = stringResource(R.string.connection_setup_diff_title),
            saveState = SubmitState.Idle,
            dirty = true,
            saveRequiresChanges = false,
            saveLabel = stringResource(R.string.connection_setup_diff_confirm),
            onSave = callbacks.onConfirmDiff,
            onDiscard = callbacks.onDismissDiff,
            modifier = modifier,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiText(
                    text = stringResource(R.string.connection_setup_diff_summary),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                MaiFieldDiff(entries = diffPrompt.entries)
            }
        }
        return
    }
    // 步骤切换按前进/返回方向移动 24dp，配合透明度；数据刷新不触发整页运动。
    val forwardTransform: ContentTransform = wizardStepTransform(forward = true)
    val backwardTransform: ContentTransform = wizardStepTransform(forward = false)
    AnimatedContent(
        targetState = state.step,
        transitionSpec = {
            val forward: Boolean = state.steps.indexOf(targetState) > state.steps.indexOf(initialState)
            if (forward) forwardTransform else backwardTransform
        },
        label = "wizardStep",
    ) { step: SetupStep ->
        when (step) {
            SetupStep.Token -> TokenStep(state = state, callbacks = callbacks, modifier = modifier)
            SetupStep.Bot -> BotStep(state = state, callbacks = callbacks, modifier = modifier)
            SetupStep.Models -> ModelsStep(state = state, callbacks = callbacks, modifier = modifier)
        }
    }
}

/** 向导步骤的移动关系：按方向移动 24dp 并辅以透明度（docs/ARCHITECTURE.md §11.4）。 */
@Composable
private fun wizardStepTransform(forward: Boolean): ContentTransform {
    val slideSpec = tween<IntOffset>(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing)
    val fadeSpec = tween<Float>(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing)
    val shiftPx: Int = with(LocalDensity.current) { WIZARD_STEP_SHIFT.roundToPx() }
    val enterFrom: (Int) -> Int = { if (forward) shiftPx else -shiftPx }
    val exitTo: (Int) -> Int = { if (forward) -shiftPx else shiftPx }
    return slideInHorizontally(animationSpec = slideSpec, initialOffsetX = enterFrom) + fadeIn(animationSpec = fadeSpec) togetherWith
        slideOutHorizontally(animationSpec = slideSpec, targetOffsetX = exitTo) + fadeOut(animationSpec = fadeSpec)
}

/** 向导步骤切换的位移。 */
private val WIZARD_STEP_SHIFT: Dp = 24.dp

@Composable
private fun TokenStep(
    state: SetupWizardUiState,
    callbacks: SetupWizardCallbacks,
    modifier: Modifier,
) {
    val tokenState: TextFieldState = remember { TextFieldState() }
    SecureWindow {
        EditorPage(
            title = stringResource(R.string.connection_setup_step_token),
            saveState = state.token.submitState,
            dirty = tokenState.text.isNotEmpty(),
            saveRequiresChanges = true,
            saveLabel = stringResource(R.string.connection_setup_next),
            onSave = {
                val text: String = tokenState.text.toString()
                if (text.isNotEmpty()) {
                    callbacks.onTokenSubmit(Secret.of(text))
                    tokenState.setTextAndPlaceCursorAtEnd("")
                }
            },
            onDiscard = null,
            modifier = modifier,
        ) {
            StepHeader(state = state)
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiText(
                    text = stringResource(R.string.connection_setup_token_hint),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                MaiSecretField(
                    state = tokenState,
                    label = stringResource(R.string.connection_setup_token_label),
                    modifier = Modifier.testTag(ConnectionTestTags.SETUP_TOKEN_INPUT),
                )
                MaiSubmitFeedback(state = state.token.submitState, onDismiss = callbacks.onDismissFeedback)
            }
        }
    }
}

@Composable
private fun BotStep(
    state: SetupWizardUiState,
    callbacks: SetupWizardCallbacks,
    modifier: Modifier,
) {
    val botForm: FormState? = state.bot.botForm
    val personalityForm: FormState? = state.bot.personalityForm
    val dirty: Boolean =
        (botForm?.modifiedPaths()?.isNotEmpty() == true) || (personalityForm?.modifiedPaths()?.isNotEmpty() == true)
    val diffEntries =
        buildList {
            botForm?.let { form -> addAll(form.diffEntries()) }
            personalityForm?.let { form -> addAll(form.diffEntries()) }
        }
    EditorPage(
        title = stringResource(R.string.connection_setup_step_bot),
        saveState = state.submitState,
        dirty = dirty,
        saveRequiresChanges = false,
        saveLabel = stringResource(R.string.connection_setup_next),
        onSave = callbacks.onBotSave,
        onDiscard = null,
        modifier = modifier,
        diff = if (diffEntries.isEmpty()) null else ({ MaiFieldDiff(entries = diffEntries) }),
    ) {
        StepHeader(state = state)
        if (state.bot.validationFailed) {
            ValidationLine()
        }
        MaiStateContainer(
            state = state.bot.contentState,
            onRetry = callbacks.onRetry,
            empty = {},
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiSection(title = stringResource(R.string.connection_setup_bot_section)) {
                    if (botForm != null) {
                        MaiForm(
                            state = botForm,
                            onChange = callbacks.onBotChange,
                        )
                    }
                }
                MaiSection(title = stringResource(R.string.connection_setup_personality_section)) {
                    if (personalityForm != null) {
                        MaiForm(
                            state = personalityForm,
                            onChange = callbacks.onPersonalityChange,
                        )
                    }
                }
            }
        }
        SkipButton(label = stringResource(R.string.connection_setup_skip), onClick = callbacks.onBotSkip, enabled = true)
        MaiSubmitFeedback(state = state.submitState, onDismiss = callbacks.onDismissFeedback)
    }
}

@Composable
private fun ModelsStep(
    state: SetupWizardUiState,
    callbacks: SetupWizardCallbacks,
    modifier: Modifier,
) {
    val models: ModelsStepUiState = state.models
    EditorPage(
        title = stringResource(R.string.connection_setup_step_models),
        saveState = state.submitState,
        dirty = true,
        saveRequiresChanges = false,
        saveLabel = stringResource(R.string.connection_setup_finish),
        onSave = callbacks.onModelsSave,
        onDiscard = null,
        modifier = modifier,
    ) {
        StepHeader(state = state)
        if (models.validationFailed) {
            ValidationLine()
        }
        if (models.savedNotApplied) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiText(
                    text = stringResource(R.string.connection_setup_saved_not_applied),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Danger,
                )
                MaiButton(
                    text = stringResource(R.string.connection_setup_saved_not_applied_confirm),
                    onClick = callbacks.onConfirmSavedNotApplied,
                    modifier = Modifier.testTag(ConnectionTestTags.SETUP_SAVED_NOT_APPLIED_CONFIRM),
                )
            }
        }
        MaiStateContainer(
            state = models.contentState,
            onRetry = callbacks.onRetry,
            empty = {},
        ) {
            ModelsEditor(models = models, callbacks = callbacks)
        }
        SkipButton(label = stringResource(R.string.connection_setup_skip), onClick = callbacks.onModelsSkip, enabled = true)
        MaiSubmitFeedback(state = state.submitState, onDismiss = callbacks.onDismissFeedback)
    }
}

@Composable
private fun ModelsEditor(
    models: ModelsStepUiState,
    callbacks: SetupWizardCallbacks,
) {
    val existing: ProviderSummaryUi? =
        models.existingProviders.firstOrNull { provider -> provider.name == models.providerName.trim() }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        if (models.templates.isNotEmpty()) {
            MaiSelectField(
                options = models.templates.map { template -> MaiSelectOption(id = template.id, label = template.displayName) },
                selectedId = models.selectedTemplateId,
                onSelect = callbacks.onTemplateSelect,
                label = stringResource(R.string.connection_setup_provider_template),
            )
        }
        MaiTextField(
            value = models.providerName,
            onValueChange = callbacks.onProviderNameChange,
            label = stringResource(R.string.connection_setup_provider_name),
            modifier = Modifier.testTag(ConnectionTestTags.SETUP_PROVIDER_NAME),
        )
        MaiTextField(
            value = models.baseUrl,
            onValueChange = callbacks.onBaseUrlChange,
            label = stringResource(R.string.connection_setup_base_url),
            modifier = Modifier.testTag(ConnectionTestTags.SETUP_BASE_URL),
        )
        if (existing != null) {
            MaiText(
                text = stringResource(R.string.connection_setup_existing_provider),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        ApiKeyInput(models = models, callbacks = callbacks)
        MaiButton(
            text = stringResource(R.string.connection_setup_fetch_models),
            onClick = callbacks.onFetchModels,
            style = MaiButtonStyle.Secondary,
            modifier = Modifier.testTag(ConnectionTestTags.SETUP_FETCH_MODELS),
        )
        ModelListStatus(models = models)
        ModelSelector(
            options = models.modelOptions,
            manual = models.manualModels,
            value = models.plannerModel,
            onValueChange = callbacks.onPlannerChange,
            label = stringResource(R.string.connection_setup_planner_model),
            tag = ConnectionTestTags.SETUP_PLANNER_MODEL,
        )
        ModelSelector(
            options = models.modelOptions,
            manual = models.manualModels,
            value = models.replyerModel,
            onValueChange = callbacks.onReplyerChange,
            label = stringResource(R.string.connection_setup_replyer_model),
            tag = ConnectionTestTags.SETUP_REPLYER_MODEL,
        )
    }
}

@Composable
private fun ApiKeyInput(
    models: ModelsStepUiState,
    callbacks: SetupWizardCallbacks,
) {
    val keyState: TextFieldState = remember(models.keyInputGeneration) { TextFieldState() }
    LaunchedEffect(models.keyInputGeneration) {
        snapshotFlow { keyState.text.toString() }.collect { text ->
            callbacks.onApiKeyChange(if (text.isEmpty()) null else Secret.of(text))
        }
    }
    MaiSecretField(
        state = keyState,
        label = stringResource(R.string.connection_setup_api_key),
        modifier = Modifier.testTag(ConnectionTestTags.SETUP_API_KEY),
    )
    MaiText(
        text = stringResource(R.string.connection_setup_api_key_hint),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
}

@Composable
private fun ModelListStatus(models: ModelsStepUiState) {
    when (val listState: ModelListUiState = models.listState) {
        ModelListUiState.Idle -> {
            Unit
        }

        ModelListUiState.Loading -> {
            MaiLoadingState(description = stringResource(R.string.connection_setup_models_loading))
        }

        is ModelListUiState.Loaded -> {
            MaiText(
                text = pluralStringResource(R.plurals.connection_setup_models_loaded, listState.count, listState.count),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }

        is ModelListUiState.Failed -> {
            MaiText(
                text = stringResource(R.string.connection_setup_models_failed),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
            )
        }
    }
}

@Composable
private fun ModelSelector(
    options: List<String>,
    manual: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
) {
    if (!manual && options.isNotEmpty()) {
        MaiSelectField(
            options = options.map { option -> MaiSelectOption(id = option, label = option) },
            selectedId = value.takeIf { it.isNotEmpty() },
            onSelect = onValueChange,
            label = label,
            modifier = Modifier.testTag(tag),
        )
    } else {
        MaiTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun EditorPage(
    title: String,
    saveState: SubmitState,
    dirty: Boolean,
    saveRequiresChanges: Boolean,
    saveLabel: String,
    onSave: () -> Unit,
    onDiscard: (() -> Unit)?,
    modifier: Modifier,
    diff: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    MaiEditorTemplate(
        title = title,
        saveState = saveState,
        dirty = dirty,
        saveLabel = saveLabel,
        onSave = onSave,
        onDiscard = onDiscard,
        modifier = modifier,
        saveRequiresChanges = saveRequiresChanges,
        diff = diff,
        editor = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                content()
            }
        },
    )
}

@Composable
private fun StepHeader(state: SetupWizardUiState) {
    if (state.steps.size > 1) {
        val index: Int = state.steps.indexOf(state.step).coerceAtLeast(0) + 1
        MaiText(
            text = stringResource(R.string.connection_setup_step_indicator, index, state.steps.size),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun ValidationLine() {
    MaiText(
        text = stringResource(R.string.connection_setup_validation_failed),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Danger,
    )
}

@Composable
private fun SkipButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    MaiButton(
        text = label,
        onClick = onClick,
        style = MaiButtonStyle.Text,
        enabled = enabled,
        modifier = Modifier.testTag(ConnectionTestTags.SETUP_SKIP),
    )
}

/** 向导的事件回调集合；页面测试按需覆盖。 */
internal data class SetupWizardCallbacks(
    val onTokenSubmit: (Secret) -> Unit = {},
    val onBotChange: (FieldPath, JsonElement) -> Unit = { _, _ -> },
    val onPersonalityChange: (FieldPath, JsonElement) -> Unit = { _, _ -> },
    val onBotSave: () -> Unit = {},
    val onBotSkip: () -> Unit = {},
    val onModelsSave: () -> Unit = {},
    val onModelsSkip: () -> Unit = {},
    val onConfirmSavedNotApplied: () -> Unit = {},
    val onTemplateSelect: (String) -> Unit = {},
    val onProviderNameChange: (String) -> Unit = {},
    val onBaseUrlChange: (String) -> Unit = {},
    val onApiKeyChange: (Secret?) -> Unit = {},
    val onPlannerChange: (String) -> Unit = {},
    val onReplyerChange: (String) -> Unit = {},
    val onFetchModels: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onKeepDraft: () -> Unit = {},
    val onDiscardDraft: () -> Unit = {},
    val onConfirmDiff: () -> Unit = {},
    val onDismissDiff: () -> Unit = {},
    val onDismissFeedback: () -> Unit = {},
)

@MaiPreviews
@Composable
private fun SetupWizardTokenPreview() {
    MaiPreviewSurface {
        SetupWizardScreen(
            state =
                SetupWizardUiState(
                    customTokenRequired = true,
                    steps = listOf(SetupStep.Token, SetupStep.Bot),
                    step = SetupStep.Token,
                ),
        )
    }
}

@MaiPreviews
@Composable
private fun SetupWizardBotPreview() {
    MaiPreviewSurface {
        SetupWizardScreen(state = previewBotState())
    }
}

@MaiPreviews
@Composable
private fun SetupWizardModelsPreview() {
    MaiPreviewSurface {
        SetupWizardScreen(state = previewModelsState())
    }
}

/** 预览与截图测试使用的 Bot 步骤状态。 */
internal fun previewBotState(): SetupWizardUiState {
    val fields: List<FormField> =
        listOf(
            FormField(
                path = FieldPath(listOf("bot", "nickname")),
                label = "机器人昵称",
                control = io.github.chinokou.maipanel.core.form.model.FormControl.Text,
            ),
        )
    val baseline: JsonObject = JsonObject(mapOf("bot" to JsonObject(mapOf("nickname" to JsonPrimitive("麦麦")))))
    return SetupWizardUiState(
        firstSetup = true,
        steps = listOf(SetupStep.Bot, SetupStep.Models),
        step = SetupStep.Bot,
        bot =
            BotStepUiState(
                contentState = ContentState.Content(Unit),
                botForm = FormState(baseline = baseline, fields = fields),
                personalityForm = FormState(baseline = JsonObject(emptyMap()), fields = emptyList()),
            ),
    )
}

/** 预览与截图测试使用的 Bot 步骤字段错误状态。 */
internal fun previewBotErrorState(): SetupWizardUiState {
    val fields: List<FormField> =
        listOf(
            FormField(
                path = FieldPath(listOf("bot", "nickname")),
                label = "机器人昵称",
                control = io.github.chinokou.maipanel.core.form.model.FormControl.Text,
                required = true,
            ),
        )
    val baseline: JsonObject = JsonObject(mapOf("bot" to JsonObject(mapOf("nickname" to JsonPrimitive("")))))
    val base: SetupWizardUiState = previewBotState()
    return base.copy(
        bot = base.bot.copy(botForm = FormState(baseline = baseline, fields = fields), validationFailed = true),
    )
}

/** 预览与截图测试使用的模型步骤状态。 */
internal fun previewModelsState(): SetupWizardUiState =
    SetupWizardUiState(
        firstSetup = true,
        steps = listOf(SetupStep.Bot, SetupStep.Models),
        step = SetupStep.Models,
        models =
            ModelsStepUiState(
                contentState = ContentState.Content(Unit),
                templates =
                    listOf(
                        ProviderTemplateUi(
                            id = "deepseek",
                            displayName = "DeepSeek",
                            providerName = "DeepSeek",
                            baseUrl = "https://api.deepseek.com",
                        ),
                    ),
                selectedTemplateId = "deepseek",
                providerName = "DeepSeek",
                baseUrl = "https://api.deepseek.com",
                modelOptions = listOf("deepseek-chat", "deepseek-reasoner"),
                listState = ModelListUiState.Loaded(count = 2),
                plannerModel = "deepseek-chat",
                replyerModel = "deepseek-reasoner",
            ),
    )
