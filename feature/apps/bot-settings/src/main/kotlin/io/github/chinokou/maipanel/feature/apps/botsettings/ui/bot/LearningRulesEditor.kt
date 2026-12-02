package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSelect
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.toChoiceOptions
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.textValue
import io.github.chinokou.maipanel.core.form.model.wrapInRoot
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.FormFieldEditor
import io.github.chinokou.maipanel.core.form.ui.LocalFormFieldFocusEnhanced
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableField
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.form.ui.formFieldErrorText
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import io.github.chinokou.maipanel.core.form.R as FormR

/**
 * 表达与黑话的学习规则编辑（docs/ARCHITECTURE.md §11.8）。
 *
 * 复用 [MaiExpandableField] 呈现与其余表单项一致的可展开下拉行，长按标题行打开详情对话框展示说明与规则优先级；
 * 展开后提供全局默认开关与额外规则列表，点击条目或添加后在 [MaiEditorSheet] 中用 [MaiForm] 编辑单条规则。
 */
internal object LearningRulesEditor : FormFieldEditor {
    @Composable
    override fun Editor(
        view: FormFieldView,
        onChange: (JsonElement) -> Unit,
        context: FormEditorContext,
        showAdvanced: Boolean,
    ) {
        val rules: List<JsonObject> = learningRulesOf(view.state.current)
        val summary: LearningRulesSummary = summarizeLearningRules(rules)
        val customRules: List<Pair<Int, JsonObject>> =
            rules.withIndex().map { indexed -> indexed.index to indexed.value }.filter { (_, rule) -> !rule.learningRuleIsGlobal() }
        val platformOptions: List<String> = context[PlatformOptionsKey].orEmpty()
        val editable: Boolean = view.state.editable
        val errorText: String? = formFieldErrorText(view.state)
        val focusEnhanced: Boolean = LocalFormFieldFocusEnhanced.current
        val formFields: List<FormField> =
            learningRuleFormFields(
                platformDescription = stringResource(R.string.config_bot_learning_platform_hint),
                itemDescription = stringResource(R.string.config_bot_learning_item_hint),
            )

        var expanded by remember(view.field.path) { mutableStateOf(false) }
        var sheetIndex by remember(view.field.path) { mutableStateOf<Int?>(null) }
        var sheetSpecific by remember(view.field.path) { mutableStateOf(false) }
        var sheetForm by remember(view.field.path) { mutableStateOf<FormState?>(null) }
        var sheetError by remember(view.field.path) { mutableStateOf(false) }

        LaunchedEffect(focusEnhanced, errorText) {
            if (focusEnhanced || errorText != null) {
                expanded = true
            }
        }

        fun emit(updated: List<JsonObject>) {
            onChange(learningRulesJson(updated))
        }

        fun openSheet(index: Int?) {
            val existing: JsonObject? = index?.let { rules.getOrNull(it) }
            val draft: JsonObject =
                existing?.let { rule -> ruleDraft(rule) }
                    ?: createLearningRule(
                        platform = platformOptions.firstOrNull().orEmpty(),
                        itemId = "",
                        type = LEARNING_RULE_TYPE_GROUP,
                    )
            sheetForm = FormState(baseline = wrapInRoot(RULE_ROOT, draft), fields = formFields)
            sheetSpecific = existing?.learningRuleText(LEARNING_RULE_ITEM_ID)?.isNotBlank() == true
            sheetIndex = index ?: NEW_RULE_INDEX
            sheetError = false
        }

        fun closeSheet() {
            sheetIndex = null
            sheetForm = null
            sheetError = false
        }

        fun commitSheet() {
            val form: FormState = sheetForm ?: return
            val index: Int = sheetIndex ?: return
            val edited: JsonObject = form.toSubmission()[RULE_ROOT] as? JsonObject ?: JsonObject(emptyMap())
            val platform: String = edited.learningRuleText(LEARNING_RULE_PLATFORM).trim()
            val itemId: String = edited.learningRuleText(LEARNING_RULE_ITEM_ID).trim()
            val valid: Boolean =
                if (index >= 0) {
                    if (sheetSpecific) itemId.isNotBlank() else platform.isNotBlank()
                } else {
                    canConfirmLearningRule(platform = platform, specific = sheetSpecific, itemId = itemId)
                }
            if (!valid) {
                sheetError = true
                return
            }
            if (index >= 0) {
                val original: JsonObject = rules.getOrNull(index) ?: return
                val merged: JsonObject =
                    updateCustomLearningRule(
                        rule = original,
                        platform = platform,
                        itemId = if (sheetSpecific) itemId else "",
                        type = edited.learningRuleText(LEARNING_RULE_TYPE).ifBlank { LEARNING_RULE_TYPE_GROUP },
                        use = edited.learningRuleFlag(LEARNING_RULE_USE),
                        learn = edited.learningRuleFlag(LEARNING_RULE_LEARN),
                    )
                emit(replaceLearningRule(rules = rules, index = index, updated = merged))
            } else {
                emit(
                    rules +
                        createLearningRule(
                            platform = platform,
                            itemId = if (sheetSpecific) itemId else "",
                            type = edited.learningRuleText(LEARNING_RULE_TYPE).ifBlank { LEARNING_RULE_TYPE_GROUP },
                            use = edited.learningRuleFlag(LEARNING_RULE_USE),
                            learn = edited.learningRuleFlag(LEARNING_RULE_LEARN),
                        ),
                )
            }
            closeSheet()
        }

        val fieldTitle: String = view.field.label.ifBlank { stringResource(R.string.config_bot_learning_config_title) }
        val configHint: String = stringResource(R.string.config_bot_learning_config_hint)
        val fieldDescription: String? = view.field.description?.takeIf { description -> description.isNotBlank() }
        val statusSummary: String = ruleStatusText(use = summary.globalUse, learn = summary.globalLearn)
        val headerSummary: String =
            if (summary.extraCount == 0) {
                statusSummary
            } else {
                stringResource(R.string.config_bot_learning_summary_extra, summary.extraCount, statusSummary)
            }

        MaiExpandableField(
            title = fieldTitle,
            subtitle = fieldDescription ?: configHint,
            infoDetails = listOfNotNull(fieldDescription, configHint),
            expanded = expanded,
            onToggleExpanded = { expanded = !expanded },
            enabled = editable,
            modified = view.state.modified,
            advanced = view.field.advanced,
            focusEnhanced = focusEnhanced,
            errorText = errorText,
            trailingSummary = {
                MaiText(
                    text = headerSummary,
                    role = MaiTextRole.Caption,
                    tone = if (summary.customized) MaiTextTone.AccentText else MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
            },
        ) {
            GlobalDefaultRuleCard(
                use = summary.globalUse,
                learn = summary.globalLearn,
                editable = editable,
                onUseChange = { checked ->
                    emit(withGlobalLearningFlag(rules = rules, key = LEARNING_RULE_USE, checked = checked))
                },
                onLearnChange = { checked ->
                    emit(withGlobalLearningFlag(rules = rules, key = LEARNING_RULE_LEARN, checked = checked))
                },
            )

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.inline / 2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = stringResource(R.string.config_bot_learning_extra_title),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (customRules.isNotEmpty()) {
                    MaiText(
                        text = stringResource(FormR.string.form_object_count, customRules.size),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.AccentText,
                    )
                }
            }

            if (customRules.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = MaiSpacing.inline),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = stringResource(R.string.config_bot_learning_empty),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            } else {
                customRules.forEach { (index, rule) ->
                    LearningRuleRow(
                        rule = rule,
                        enabled = editable,
                        onClick = { openSheet(index) },
                    )
                }
            }

            MaiButton(
                text = stringResource(R.string.config_bot_learning_add),
                onClick = { openSheet(index = null) },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                icon = MaiIcons.Action.add,
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
            )
        }

        val form: FormState? = sheetForm
        val editingIndex: Int? = sheetIndex
        if (form != null && editingIndex != null) {
            val allowAllPlatforms: () -> Boolean = {
                sheetSpecific &&
                    editingIndex >= 0 &&
                    ((sheetForm?.currentValue(ITEM_PATH) as? JsonPrimitive)?.content?.isNotBlank() == true)
            }
            val platformText: String = (form.currentValue(PLATFORM_PATH) as? JsonPrimitive)?.content.orEmpty().trim()
            val itemText: String = (form.currentValue(ITEM_PATH) as? JsonPrimitive)?.content.orEmpty().trim()
            val confirmEnabled: Boolean =
                if (editingIndex >= 0) {
                    if (sheetSpecific) itemText.isNotBlank() else platformText.isNotBlank()
                } else {
                    canConfirmLearningRule(platform = platformText, specific = sheetSpecific, itemId = itemText)
                }
            MaiEditorSheet(
                visible = true,
                title =
                    stringResource(
                        if (editingIndex >= 0) R.string.config_bot_learning_edit else R.string.config_bot_learning_add,
                    ),
                onDismiss = ::closeSheet,
                confirmLabel = stringResource(io.github.chinokou.maipanel.core.ui.R.string.mai_editor_save),
                onConfirm = ::commitSheet,
                confirmEnabled = confirmEnabled,
                dirty = form.modifiedPaths().isNotEmpty(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                    MaiSegmentedBar(
                        options =
                            listOf(
                                MaiSegmentedOption(
                                    id = SCOPE_PLATFORM_ID,
                                    label = stringResource(R.string.config_bot_learning_scope_platform),
                                ),
                                MaiSegmentedOption(
                                    id = SCOPE_CHAT_ID,
                                    label = stringResource(R.string.config_bot_learning_scope_chat),
                                ),
                            ),
                        selectedId = if (sheetSpecific) SCOPE_CHAT_ID else SCOPE_PLATFORM_ID,
                        onSelect = { selected ->
                            if (selected == SCOPE_PLATFORM_ID) {
                                sheetSpecific = false
                                var nextForm = sheetForm?.update(ITEM_PATH, JsonPrimitive(""))
                                val currentPlatform: String =
                                    (nextForm?.currentValue(PLATFORM_PATH) as? JsonPrimitive)?.content.orEmpty().trim()
                                if (currentPlatform.isBlank() && platformOptions.isNotEmpty()) {
                                    nextForm = nextForm?.update(PLATFORM_PATH, JsonPrimitive(platformOptions.first()))
                                }
                                sheetForm = nextForm
                                sheetError = false
                            } else {
                                sheetSpecific = true
                                sheetError = false
                            }
                        },
                        compact = true,
                    )
                    MaiForm(
                        state = form,
                        showAdvanced = true,
                        fieldEditors =
                            mapOf(
                                PLATFORM_PATH.toString() to
                                    LearningPlatformFieldEditor(allowAllPlatforms = allowAllPlatforms),
                            ),
                        editorContext = context,
                        fieldFilter = { fieldView ->
                            sheetSpecific || fieldView.field.path != ITEM_PATH
                        },
                        onChange = { path, value ->
                            sheetForm = form.update(path, value)
                            sheetError = false
                        },
                    )
                    if (sheetError) {
                        MaiText(
                            text = stringResource(R.string.config_bot_learning_invalid_rule),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.DangerText,
                        )
                    }
                    if (editingIndex >= 0) {
                        MaiButton(
                            text = stringResource(R.string.config_bot_learning_remove),
                            onClick = {
                                emit(removeLearningRule(rules = rules, index = editingIndex))
                                closeSheet()
                            },
                            style = MaiButtonStyle.Danger,
                            icon = MaiIcons.Action.delete,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalDefaultRuleCard(
    use: Boolean,
    learn: Boolean,
    editable: Boolean,
    onUseChange: (Boolean) -> Unit,
    onLearnChange: (Boolean) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(
                    width = 1.dp,
                    color = MaiColor.border.copy(alpha = 0.5f),
                    shape = MaiShape.field,
                ),
    ) {
        MaiText(
            text = stringResource(R.string.config_bot_learning_global),
            role = MaiTextRole.Body,
            tone = if (editable) MaiTextTone.Content else MaiTextTone.Disabled,
            modifier = Modifier.padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        )
        MaiDivider(engraved = false)
        MaiSwitch(
            checked = use,
            onCheckedChange = onUseChange,
            label = stringResource(R.string.config_bot_learning_use),
            enabled = editable,
        )
        MaiDivider(engraved = false)
        MaiSwitch(
            checked = learn,
            onCheckedChange = onLearnChange,
            label = stringResource(R.string.config_bot_learning_learn),
            enabled = editable,
        )
    }
}

@Composable
private fun LearningRuleRow(
    rule: JsonObject,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val isPrivate: Boolean = rule.learningRuleText(LEARNING_RULE_TYPE) == LEARNING_RULE_TYPE_PRIVATE
    val use: Boolean = rule.learningRuleFlag(LEARNING_RULE_USE)
    val learn: Boolean = rule.learningRuleFlag(LEARNING_RULE_LEARN)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(
                    width = 1.dp,
                    color = MaiColor.border.copy(alpha = 0.5f),
                    shape = MaiShape.field,
                ).clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MaiText(
                text = ruleRangeTitle(rule = rule),
                role = MaiTextRole.Body,
                tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiTag(
                    text =
                        stringResource(
                            if (isPrivate) R.string.config_bot_learning_private else R.string.config_bot_learning_group,
                        ),
                    tone = if (isPrivate) MaiTagTone.Accent else MaiTagTone.Neutral,
                )
                MaiText(
                    text = ruleStatusText(use = use, learn = learn),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MaiIcon(
            ref = MaiIcons.Navigation.forward,
            contentDescription = null,
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** 浮层里的平台字段：有平台列表时用下拉，没有时退回文本输入。 */
private class LearningPlatformFieldEditor(
    private val allowAllPlatforms: () -> Boolean,
) : FormFieldEditor {
    @Composable
    override fun Editor(
        view: FormFieldView,
        onChange: (JsonElement) -> Unit,
        context: FormEditorContext,
        showAdvanced: Boolean,
    ) {
        val options: List<String> = context[PlatformOptionsKey].orEmpty()
        val current: String = view.state.current.textValue()
        if (options.isEmpty()) {
            MaiTextField(
                value = current,
                onValueChange = { value -> onChange(JsonPrimitive(value)) },
                label = view.field.label,
                placeholder = view.field.description,
                enabled = view.state.editable,
            )
            return
        }
        val allowAll: Boolean = allowAllPlatforms()
        val choices: List<String> = learningPlatformChoices(options = options, current = current, allowAllPlatforms = allowAll)
        val selectOptions: List<MaiSelectOption> =
            choices.map { value ->
                val label =
                    when {
                        value.isBlank() -> {
                            stringResource(R.string.config_bot_learning_all_platforms)
                        }

                        value == current && value !in options -> {
                            "$value ${stringResource(R.string.config_bot_learning_current)}"
                        }

                        else -> {
                            value
                        }
                    }
                MaiSelectOption(id = value, label = label)
            }
        MaiInlineSelect(
            title = view.field.label,
            options = selectOptions.toChoiceOptions(),
            selectedId = current,
            onSelect = { value ->
                if (value.isNotBlank() || allowAll) {
                    onChange(JsonPrimitive(value))
                }
            },
            enabled = view.state.editable,
            stateKey = "learning_platform_${view.field.path}",
        )
    }
}

@Composable
private fun ruleStatusText(
    use: Boolean,
    learn: Boolean,
): String =
    stringResource(
        R.string.config_bot_learning_status,
        if (use) stringResource(R.string.config_bot_learning_on) else stringResource(R.string.config_bot_learning_off),
        if (learn) stringResource(R.string.config_bot_learning_on) else stringResource(R.string.config_bot_learning_off),
    )

@Composable
private fun ruleRangeTitle(rule: JsonObject): String {
    val platform: String = rule.learningRuleText(LEARNING_RULE_PLATFORM)
    val platformLabel: String = platform.ifBlank { stringResource(R.string.config_bot_learning_all_platforms) }
    val itemId: String = rule.learningRuleText(LEARNING_RULE_ITEM_ID)
    return if (itemId.isNotBlank()) {
        "$platformLabel · $itemId"
    } else {
        "$platformLabel · ${stringResource(R.string.config_bot_learning_scope_platform)}"
    }
}

@Composable
private fun learningRuleFormFields(
    platformDescription: String,
    itemDescription: String,
): List<FormField> =
    listOf(
        FormField(
            path = PLATFORM_PATH,
            label = stringResource(R.string.config_bot_learning_platform),
            description = platformDescription,
            control = FormControl.Text,
        ),
        FormField(
            path = ITEM_PATH,
            label = stringResource(R.string.config_bot_learning_item_id),
            description = itemDescription,
            control = FormControl.Text,
        ),
        FormField(
            path = TYPE_PATH,
            label = stringResource(R.string.config_bot_learning_type),
            control = FormControl.Select,
            options =
                listOf(
                    MaiSelectOption(
                        id = LEARNING_RULE_TYPE_GROUP,
                        label = stringResource(R.string.config_bot_learning_group),
                    ),
                    MaiSelectOption(
                        id = LEARNING_RULE_TYPE_PRIVATE,
                        label = stringResource(R.string.config_bot_learning_private),
                    ),
                ),
        ),
        FormField(
            path = USE_PATH,
            label = stringResource(R.string.config_bot_learning_use),
            control = FormControl.Switch,
        ),
        FormField(
            path = LEARN_PATH,
            label = stringResource(R.string.config_bot_learning_learn),
            control = FormControl.Switch,
        ),
    )

/** 编辑用的规则对象：已知键补齐默认值，未知键保留在基线里。 */
private fun ruleDraft(rule: JsonObject): JsonObject =
    JsonObject(
        rule +
            mapOf(
                LEARNING_RULE_PLATFORM to JsonPrimitive(rule.learningRuleText(LEARNING_RULE_PLATFORM)),
                LEARNING_RULE_ITEM_ID to JsonPrimitive(rule.learningRuleText(LEARNING_RULE_ITEM_ID)),
                LEARNING_RULE_TYPE to
                    JsonPrimitive(
                        rule.learningRuleText(LEARNING_RULE_TYPE).ifBlank { LEARNING_RULE_TYPE_GROUP },
                    ),
                LEARNING_RULE_USE to JsonPrimitive(rule.learningRuleFlag(LEARNING_RULE_USE)),
                LEARNING_RULE_LEARN to JsonPrimitive(rule.learningRuleFlag(LEARNING_RULE_LEARN)),
            ),
    )

private const val RULE_ROOT: String = "rule"
private const val SCOPE_PLATFORM_ID: String = "platform"
private const val SCOPE_CHAT_ID: String = "chat"
private const val NEW_RULE_INDEX: Int = -1
private val PLATFORM_PATH: FieldPath = FieldPath.parse("rule.platform")
private val ITEM_PATH: FieldPath = FieldPath.parse("rule.item_id")
private val TYPE_PATH: FieldPath = FieldPath.parse("rule.type")
private val USE_PATH: FieldPath = FieldPath.parse("rule.use")
private val LEARN_PATH: FieldPath = FieldPath.parse("rule.learn")
