package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.schemaDefaults
import io.github.chinokou.maipanel.core.form.model.wrapInRoot
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.FormFieldEditor
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 人格预设编辑器（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 预设列表采用统一的下拉嵌套卡片设计，支持增删、排序与逐项编辑；
 * 元素字段来自元素 schema，展开后在内部嵌套编辑，保证视觉风格统一。
 */
internal object PersonalityProfilesEditor : FormFieldEditor {
    @Composable
    override fun Editor(
        view: FormFieldView,
        onChange: (JsonElement) -> Unit,
        context: FormEditorContext,
        showAdvanced: Boolean,
    ) {
        val control: FormControl.ObjectList = view.field.control as? FormControl.ObjectList ?: return
        val elementSchema = control.elementSchema
        val profiles: JsonArray = view.state.current as? JsonArray ?: JsonArray(emptyList())
        var structuralRevision: Int by remember(view.field.path) { mutableIntStateOf(0) }
        var expandedIndex: Int by remember(view.field.path) { mutableIntStateOf(-1) }
        // 每项按索引缓存；服务端刷新后由元素与提交值的比对重建基线，保留本地修改。
        val forms: MutableMap<Int, FormState> = remember(view.field.path, structuralRevision) { mutableMapOf() }

        var listExpanded by remember(view.field.path) { mutableStateOf(profiles.isNotEmpty()) }
        val motionMedium: Int = MaiMotion.medium
        val motionShort: Int = MaiMotion.short

        val expandRotation: Float by animateFloatAsState(
            targetValue = if (listExpanded) 180f else 0f,
            animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
            label = "profilesExpandRotation",
        )

        fun emit(updated: List<JsonElement>) {
            structuralRevision += 1
            forms.clear()
            expandedIndex = -1
            onChange(JsonArray(updated))
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken.copy(alpha = 0.35f))
                    .padding(all = 4.dp),
        ) {
            // 下拉标题栏
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaiShape.field)
                        .clickable { listExpanded = !listExpanded }
                        .padding(horizontal = MaiSpacing.field, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MaiText(
                        text = view.field.label,
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Content,
                    )
                    MaiText(
                        text =
                            if (profiles.isEmpty()) {
                                stringResource(R.string.config_bot_profile_unknown_keys)
                            } else {
                                stringResource(io.github.chinokou.maipanel.core.ui.R.string.mai_editor_item_count, profiles.size)
                            },
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }

                MaiIcon(
                    ref = MaiIcons.Navigation.expand,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier =
                        Modifier
                            .size(16.dp)
                            .rotate(expandRotation),
                )
            }

            AnimatedVisibility(
                visible = listExpanded,
                enter =
                    expandVertically(
                        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(animationSpec = tween(durationMillis = motionShort)),
                exit =
                    shrinkVertically(
                        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(animationSpec = tween(durationMillis = motionShort)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    profiles.forEachIndexed { index, element ->
                        val itemExpanded: Boolean = expandedIndex == index
                        val itemObject: JsonObject = element as? JsonObject ?: JsonObject(emptyMap())
                        val cached: FormState =
                            forms.getOrPut(index) {
                                FormState(
                                    baseline = wrapInRoot(PROFILE_ROOT, itemObject),
                                    fields = formFieldsOf(elementSchema, FieldPath(listOf(PROFILE_ROOT))),
                                )
                            }
                        // 外部刷新（表单提交值与元素不一致）时按新元素重设基线；本地修改保留。
                        val submitted: JsonElement = cached.toSubmission()[PROFILE_ROOT] ?: JsonObject(emptyMap())
                        val form: FormState =
                            if (submitted == itemObject) {
                                cached
                            } else {
                                cached.rebase(wrapInRoot(PROFILE_ROOT, itemObject)).also { rebased ->
                                    forms[index] = rebased
                                }
                            }
                        val name: String =
                            form
                                .currentValue(FieldPath(listOf(PROFILE_ROOT, "name")))
                                ?.let { (it as? JsonPrimitive)?.content }
                                ?.ifBlank { null }
                                ?: stringResource(R.string.config_bot_profile_index, index + 1)

                        val personalitySnippet: String =
                            form
                                .currentValue(FieldPath(listOf(PROFILE_ROOT, "personality")))
                                ?.let { (it as? JsonPrimitive)?.content }
                                .orEmpty()

                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(MaiShape.card)
                                    .background(MaiColor.surface)
                                    .padding(all = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    MaiText(
                                        text = name,
                                        role = MaiTextRole.Body,
                                        tone = MaiTextTone.Content,
                                    )
                                    if (!itemExpanded && personalitySnippet.isNotBlank()) {
                                        MaiText(
                                            text = personalitySnippet.take(50) + if (personalitySnippet.length > 50) "..." else "",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }

                                MaiIconButton(
                                    icon = MaiIcons.Navigation.collapse,
                                    contentDescription = stringResource(R.string.config_bot_profile_move_up),
                                    onClick = {
                                        if (index > 0) {
                                            val list = profiles.toMutableList()
                                            val moved = list.removeAt(index)
                                            list.add(index - 1, moved)
                                            emit(list)
                                        }
                                    },
                                    enabled = index > 0 && view.state.editable,
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Navigation.expand,
                                    contentDescription = stringResource(R.string.config_bot_profile_move_down),
                                    onClick = {
                                        if (index < profiles.size - 1) {
                                            val list = profiles.toMutableList()
                                            val moved = list.removeAt(index)
                                            list.add(index + 1, moved)
                                            emit(list)
                                        }
                                    },
                                    enabled = index < profiles.size - 1 && view.state.editable,
                                )
                                MaiButton(
                                    text =
                                        stringResource(
                                            if (itemExpanded) R.string.config_bot_learning_collapse else R.string.config_bot_learning_edit,
                                        ),
                                    onClick = { expandedIndex = if (itemExpanded) -1 else index },
                                    style = MaiButtonStyle.Secondary,
                                )
                                MaiButton(
                                    text = stringResource(R.string.config_bot_profile_remove),
                                    onClick = {
                                        val list = profiles.toMutableList()
                                        list.removeAt(index)
                                        emit(list)
                                    },
                                    style = MaiButtonStyle.Danger,
                                    enabled = view.state.editable,
                                )
                            }

                            AnimatedVisibility(visible = itemExpanded) {
                                Column(modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.field)) {
                                    MaiForm(
                                        state = form,
                                        showAdvanced = showAdvanced,
                                        onChange = { path, value ->
                                            val updated: FormState = form.update(path, value)
                                            forms[index] = updated
                                            val updatedProfile: JsonElement =
                                                updated.toSubmission()[PROFILE_ROOT] ?: JsonObject(emptyMap())
                                            val list = profiles.toMutableList()
                                            list[index] = updatedProfile
                                            onChange(JsonArray(list))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 底部全宽添加预设按钮
                    MaiButton(
                        text = stringResource(R.string.config_bot_profile_add),
                        onClick = { emit(profiles + newProfile(elementSchema)) },
                        style = MaiButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = view.state.editable,
                    )
                }
            }
        }
    }
}

private const val PROFILE_ROOT: String = "profile"

/**
 * 新增档案的初始对象：取元素 schema 的默认值，必填的 `name` 给出可用值。
 */
private fun newProfile(elementSchema: io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto): JsonObject {
    val defaults: JsonObject = schemaDefaults(elementSchema) as? JsonObject ?: JsonObject(emptyMap())
    val nameRequired: Boolean = elementSchema.fields.any { field -> field.name == "name" && field.required }
    val nameValue: String? = (defaults["name"] as? JsonPrimitive)?.content
    if (!nameRequired || nameValue?.isNotBlank() == true) {
        return defaults
    }
    return JsonObject(defaults + ("name" to JsonPrimitive("新档案")))
}
