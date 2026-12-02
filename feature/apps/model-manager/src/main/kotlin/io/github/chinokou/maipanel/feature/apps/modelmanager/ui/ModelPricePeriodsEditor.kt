package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableField
import io.github.chinokou.maipanel.core.form.ui.formFieldErrorText
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** 价格时段的规范化分钟解析结果与时间范围校验工具。 */
internal data class ParsedPricePeriodTime(
    val normalized: String,
    val minutesOfDay: Int,
)

/** 解析 `HH:MM`（宽松兼容单数字小时如 `8:30` 并规范为 `08:30`）；不合法时返回 null。 */
internal fun parsePricePeriodTime(raw: String): ParsedPricePeriodTime? {
    val trimmed: String = raw.trim()
    val match: MatchResult = PRICE_PERIOD_TIME_REGEX.matchEntire(trimmed) ?: return null
    val hour: Int = match.groupValues[1].toIntOrNull() ?: return null
    val minute: Int = match.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0 until HOURS_PER_DAY || minute !in 0 until MINUTES_PER_HOUR) {
        return null
    }
    val normalized: String =
        "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    return ParsedPricePeriodTime(
        normalized = normalized,
        minutesOfDay = hour * MINUTES_PER_HOUR + minute,
    )
}

/** 将起止分钟（支持跨午夜）展开为 `[start, end)` 单日分段集合，供区间重叠校验。 */
private fun expandDaySegments(
    startMinutes: Int,
    endMinutes: Int,
): List<IntRange> =
    if (startMinutes < endMinutes) {
        listOf(startMinutes until endMinutes)
    } else {
        listOf(startMinutes until MINUTES_PER_DAY, 0 until endMinutes).filterNot { it.isEmpty() }
    }

/** 判定两个含起点、不含终点且支持跨午夜的价格时段是否存在时间重叠。 */
internal fun pricePeriodsOverlap(
    firstStartMinutes: Int,
    firstEndMinutes: Int,
    secondStartMinutes: Int,
    secondEndMinutes: Int,
): Boolean {
    if (firstStartMinutes == firstEndMinutes || secondStartMinutes == secondEndMinutes) {
        return false
    }
    val firstSegments: List<IntRange> = expandDaySegments(firstStartMinutes, firstEndMinutes)
    val secondSegments: List<IntRange> = expandDaySegments(secondStartMinutes, secondEndMinutes)
    return firstSegments.any { first ->
        secondSegments.any { second ->
            first.first <= second.last && second.first <= first.last
        }
    }
}

/** 分时价格时段专用列表编辑器与单层编辑浮层（docs/ARCHITECTURE.md §11.8）。 */
@Composable
internal fun ModelPricePeriodsEditor(
    view: FormFieldView?,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (view == null) return
    val field = view.field
    val items: List<JsonElement> = (view.state.current as? JsonArray).orEmpty()
    val editable: Boolean = view.state.editable
    val errorText: String? = formFieldErrorText(view.state)

    var expanded: Boolean by rememberSaveable(field.path.toString()) { mutableStateOf(items.isNotEmpty()) }
    var editingIndex: Int? by rememberSaveable(field.path.toString()) { mutableStateOf(null) }

    val removeAt: (Int) -> Unit = { index ->
        if (index in items.indices) {
            val next = items.toMutableList()
            next.removeAt(index)
            if (editingIndex == index) {
                editingIndex = null
            }
            onChange(field.path, JsonArray(next))
        }
    }

    val saveAt: (Int, JsonObject) -> Unit = { index, updated ->
        val next = items.toMutableList()
        if (index in next.indices) {
            next[index] = updated
        } else {
            next.add(updated)
        }
        editingIndex = null
        expanded = true
        onChange(field.path, JsonArray(next))
    }

    MaiExpandableField(
        title = stringResource(R.string.config_model_model_price_periods_label),
        subtitle = stringResource(R.string.config_model_price_period_hint),
        infoDetails = listOf(stringResource(R.string.config_model_price_period_hint)),
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        modifier = modifier,
        enabled = true,
        modified = view.state.modified,
        errorText = errorText,
        trailingSummary = {
            MaiTag(
                text = items.size.toString(),
                tone = if (items.isEmpty()) MaiTagTone.Neutral else MaiTagTone.Accent,
            )
        },
    ) {
        if (items.isEmpty()) {
            MaiText(
                text = stringResource(R.string.config_model_price_period_empty),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                items.forEachIndexed { index, element ->
                    val periodObj: JsonObject = element as? JsonObject ?: JsonObject(emptyMap())
                    PricePeriodSummaryCard(
                        period = periodObj,
                        editable = editable,
                        onEdit = { editingIndex = index },
                        onDelete = { removeAt(index) },
                    )
                }
            }
        }

        if (editable) {
            LibraryListAddButton(
                text = stringResource(R.string.config_model_price_period_add),
                onClick = { editingIndex = items.size },
            )
        }
    }

    val targetIndex: Int? = editingIndex
    if (targetIndex != null) {
        val isExisting: Boolean = targetIndex in items.indices
        val existingObj: JsonObject =
            if (isExisting) items[targetIndex] as? JsonObject ?: JsonObject(emptyMap()) else JsonObject(emptyMap())
        PricePeriodEditorSheet(
            isExisting = isExisting,
            initialPeriod = existingObj,
            existingPeriods = items,
            editingIndex = targetIndex,
            editable = editable,
            onSave = { updated -> saveAt(targetIndex, updated) },
            onDelete =
                if (isExisting && editable) {
                    { removeAt(targetIndex) }
                } else {
                    null
                },
            onDismiss = { editingIndex = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PricePeriodSummaryCard(
    period: JsonObject,
    editable: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val startText: String = period.stringValue(KEY_START_TIME).ifBlank { "--:--" }
    val endText: String = period.stringValue(KEY_END_TIME).ifBlank { "--:--" }
    val parsedStart: ParsedPricePeriodTime? = parsePricePeriodTime(startText)
    val parsedEnd: ParsedPricePeriodTime? = parsePricePeriodTime(endText)
    val overnight: Boolean =
        parsedStart != null && parsedEnd != null && parsedEnd.minutesOfDay < parsedStart.minutesOfDay

    val priceIn: Double = period.doubleValue(KEY_PRICE_IN) ?: 0.0
    val priceOut: Double = period.doubleValue(KEY_PRICE_OUT) ?: 0.0
    val cachePriceIn: Double = period.doubleValue(KEY_CACHE_PRICE_IN) ?: 0.0

    MaiRecessedCard(
        highlight = MaiHighlightState.None,
        surfaceColor = MaiColor.surface,
        modifier = Modifier.clickable(enabled = editable, role = Role.Button, onClick = onEdit),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = "$startText – $endText",
                        role = MaiTextRole.Body,
                    )
                    if (overnight) {
                        MaiTag(
                            text = stringResource(R.string.config_model_price_period_overnight_badge),
                            tone = MaiTagTone.Accent,
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                ) {
                    MaiTag(
                        text =
                            stringResource(
                                R.string.config_model_price_tag,
                                formatCompactPriceValue(priceIn),
                                formatCompactPriceValue(priceOut),
                            ),
                        tone = MaiTagTone.Neutral,
                    )
                    MaiTag(
                        text =
                            if (cachePriceIn == 0.0) {
                                stringResource(R.string.config_model_price_period_cache_free)
                            } else {
                                stringResource(
                                    R.string.config_model_price_period_cache_tag,
                                    formatCompactPriceValue(cachePriceIn),
                                )
                            },
                        tone =
                            if (cachePriceIn == 0.0) {
                                MaiTagTone.Status(MaiStatus.Success)
                            } else {
                                MaiTagTone.Neutral
                            },
                    )
                }
            }

            if (editable) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.edit,
                        contentDescription = stringResource(R.string.config_model_edit),
                        onClick = onEdit,
                        tint = MaiColor.contentSecondary,
                    )
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.delete,
                        contentDescription = stringResource(R.string.config_model_delete),
                        onClick = onDelete,
                        tint = MaiColor.danger,
                    )
                }
            }
        }
    }
}

@Composable
private fun PricePeriodEditorSheet(
    isExisting: Boolean,
    initialPeriod: JsonObject,
    existingPeriods: List<JsonElement>,
    editingIndex: Int,
    editable: Boolean,
    onSave: (JsonObject) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val initialStart: String = initialPeriod.stringValue(KEY_START_TIME)
    val initialEnd: String = initialPeriod.stringValue(KEY_END_TIME)
    val initialPriceIn: String = initialPeriod.doubleText(KEY_PRICE_IN)
    val initialPriceOut: String = initialPeriod.doubleText(KEY_PRICE_OUT)
    val initialCachePriceIn: String =
        if (isExisting) initialPeriod.doubleText(KEY_CACHE_PRICE_IN) else DEFAULT_ZERO_PRICE

    var startTime: String by remember(editingIndex, initialPeriod) { mutableStateOf(initialStart) }
    var endTime: String by remember(editingIndex, initialPeriod) { mutableStateOf(initialEnd) }
    var priceInText: String by remember(editingIndex, initialPeriod) { mutableStateOf(initialPriceIn) }
    var priceOutText: String by remember(editingIndex, initialPeriod) { mutableStateOf(initialPriceOut) }
    var cachePriceInText: String by remember(editingIndex, initialPeriod) { mutableStateOf(initialCachePriceIn) }
    var triedSubmit: Boolean by remember(editingIndex, initialPeriod) { mutableStateOf(false) }

    val dirty: Boolean =
        startTime != initialStart ||
            endTime != initialEnd ||
            priceInText != initialPriceIn ||
            priceOutText != initialPriceOut ||
            cachePriceInText != initialCachePriceIn

    val parsedStart: ParsedPricePeriodTime? = parsePricePeriodTime(startTime)
    val parsedEnd: ParsedPricePeriodTime? = parsePricePeriodTime(endTime)
    val parsedPriceIn: Double? = priceInText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() }
    val parsedPriceOut: Double? = priceOutText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() }
    val parsedCachePriceIn: Double? =
        cachePriceInText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() }

    val timeFormatError: String = stringResource(R.string.config_model_price_period_error_time_format)
    val sameTimeError: String = stringResource(R.string.config_model_price_period_error_same_time)
    val invalidPriceError: String = stringResource(R.string.config_model_price_period_error_price)

    val startError: String? =
        if (triedSubmit && parsedStart == null) timeFormatError else null
    val endError: String? =
        if (triedSubmit && parsedEnd == null) timeFormatError else null

    val sameTimeInvalid: Boolean =
        parsedStart != null && parsedEnd != null && parsedStart.minutesOfDay == parsedEnd.minutesOfDay
    val overlappingIndex: Int? =
        if (parsedStart != null && parsedEnd != null && !sameTimeInvalid) {
            existingPeriods.indices.firstOrNull { index ->
                if (index == editingIndex) {
                    return@firstOrNull false
                }
                val candidate: JsonObject = existingPeriods[index] as? JsonObject ?: return@firstOrNull false
                val candStart: ParsedPricePeriodTime =
                    parsePricePeriodTime(candidate.stringValue(KEY_START_TIME)) ?: return@firstOrNull false
                val candEnd: ParsedPricePeriodTime =
                    parsePricePeriodTime(candidate.stringValue(KEY_END_TIME)) ?: return@firstOrNull false
                pricePeriodsOverlap(
                    firstStartMinutes = parsedStart.minutesOfDay,
                    firstEndMinutes = parsedEnd.minutesOfDay,
                    secondStartMinutes = candStart.minutesOfDay,
                    secondEndMinutes = candEnd.minutesOfDay,
                )
            }
        } else {
            null
        }
    val overlapRangeText: String =
        overlappingIndex
            ?.let { idx ->
                val obj = existingPeriods[idx] as? JsonObject
                "${obj?.stringValue(KEY_START_TIME).orEmpty()}–${obj?.stringValue(KEY_END_TIME).orEmpty()}"
            }.orEmpty()
    val periodConflictMessage: String? =
        when {
            sameTimeInvalid -> {
                sameTimeError
            }

            overlappingIndex != null -> {
                stringResource(
                    R.string.config_model_price_period_error_overlap,
                    overlappingIndex + 1,
                    overlapRangeText,
                )
            }

            else -> {
                null
            }
        }

    val priceInError: String? = if (triedSubmit && parsedPriceIn == null) invalidPriceError else null
    val priceOutError: String? = if (triedSubmit && parsedPriceOut == null) invalidPriceError else null
    val cachePriceError: String? = if (triedSubmit && parsedCachePriceIn == null) invalidPriceError else null

    MaiEditorSheet(
        visible = true,
        title =
            stringResource(
                if (isExisting) R.string.config_model_price_period_edit_title else R.string.config_model_price_period_add_title,
            ),
        onDismiss = onDismiss,
        dirty = dirty,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiTextField(
                value = startTime,
                onValueChange = { raw -> startTime = filterTimeInput(raw) },
                label = stringResource(R.string.config_model_price_period_start_label),
                placeholder = PLACEHOLDER_START_TIME,
                helperText = stringResource(R.string.config_model_price_period_start_hint),
                errorText = startError,
                enabled = editable,
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.weight(1f),
            )
            MaiTextField(
                value = endTime,
                onValueChange = { raw -> endTime = filterTimeInput(raw) },
                label = stringResource(R.string.config_model_price_period_end_label),
                placeholder = PLACEHOLDER_END_TIME,
                helperText = stringResource(R.string.config_model_price_period_end_hint),
                errorText = endError,
                enabled = editable,
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.weight(1f),
            )
        }

        if (parsedStart != null && parsedEnd != null && parsedEnd.minutesOfDay < parsedStart.minutesOfDay) {
            MaiText(
                text =
                    stringResource(
                        R.string.config_model_price_period_overnight_hint,
                        parsedStart.normalized,
                        parsedEnd.normalized,
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.AccentText,
            )
        }

        if (periodConflictMessage != null) {
            MaiBanner(
                title = periodConflictMessage,
                status = MaiStatus.Danger,
            )
        }

        MaiText(
            text = stringResource(R.string.config_model_model_pricing_unit_hint),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiTextField(
                value = priceInText,
                onValueChange = { raw -> priceInText = filterDecimalInput(raw) },
                label = stringResource(R.string.config_model_model_price_in_label),
                placeholder = DEFAULT_ZERO_PRICE,
                errorText = priceInError,
                enabled = editable,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.weight(1f),
            )
            MaiTextField(
                value = priceOutText,
                onValueChange = { raw -> priceOutText = filterDecimalInput(raw) },
                label = stringResource(R.string.config_model_model_price_out_label),
                placeholder = DEFAULT_ZERO_PRICE,
                errorText = priceOutError,
                enabled = editable,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.weight(1f),
            )
        }

        MaiTextField(
            value = cachePriceInText,
            onValueChange = { raw -> cachePriceInText = filterDecimalInput(raw) },
            label = stringResource(R.string.config_model_model_cache_price_in_label),
            placeholder = DEFAULT_ZERO_PRICE,
            helperText = stringResource(R.string.config_model_model_cache_price_hint),
            errorText = cachePriceError,
            enabled = editable,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            labelPlacement = MaiFieldLabelPlacement.Above,
        )

        if (editable) {
            Spacer(modifier = Modifier.fillMaxWidth())
            MaiButton(
                text = stringResource(R.string.config_model_apply),
                onClick = {
                    triedSubmit = true
                    if (
                        parsedStart != null &&
                        parsedEnd != null &&
                        periodConflictMessage == null &&
                        parsedPriceIn != null &&
                        parsedPriceOut != null &&
                        parsedCachePriceIn != null
                    ) {
                        val nextMap: MutableMap<String, JsonElement> = initialPeriod.toMutableMap()
                        nextMap[KEY_START_TIME] = JsonPrimitive(parsedStart.normalized)
                        nextMap[KEY_END_TIME] = JsonPrimitive(parsedEnd.normalized)
                        nextMap[KEY_PRICE_IN] = JsonPrimitive(parsedPriceIn)
                        nextMap[KEY_PRICE_OUT] = JsonPrimitive(parsedPriceOut)
                        nextMap[KEY_CACHE_PRICE_IN] = JsonPrimitive(parsedCachePriceIn)
                        onSave(JsonObject(nextMap))
                    }
                },
                style = MaiButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onDelete != null) {
                MaiButton(
                    text = stringResource(R.string.config_model_price_period_delete),
                    onClick = onDelete,
                    style = MaiButtonStyle.Danger,
                    icon = MaiIcons.Action.delete,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun filterTimeInput(raw: String): String = raw.filter { ch -> ch.isDigit() || ch == ':' }.take(MAX_TIME_INPUT_LENGTH)

private fun filterDecimalInput(raw: String): String = raw.filter { ch -> ch.isDigit() || ch == '.' }

private fun JsonObject.stringValue(key: String): String =
    (this[key] as? JsonPrimitive)?.takeUnless { this[key] is JsonNull }?.content.orEmpty()

private fun JsonObject.doubleValue(key: String): Double? = (this[key] as? JsonPrimitive)?.takeUnless { this[key] is JsonNull }?.doubleOrNull

private fun JsonObject.doubleText(key: String): String {
    val value: Double = doubleValue(key) ?: return ""
    return formatCompactPriceValue(value)
}

private val PRICE_PERIOD_TIME_REGEX: Regex = Regex("""^(\d{1,2}):(\d{2})$""")
private const val HOURS_PER_DAY: Int = 24
private const val MINUTES_PER_HOUR: Int = 60
private const val MINUTES_PER_DAY: Int = HOURS_PER_DAY * MINUTES_PER_HOUR
private const val MAX_TIME_INPUT_LENGTH: Int = 5
private const val PLACEHOLDER_START_TIME: String = "00:30"
private const val PLACEHOLDER_END_TIME: String = "08:30"
private const val DEFAULT_ZERO_PRICE: String = "0"
private const val KEY_START_TIME: String = "start_time"
private const val KEY_END_TIME: String = "end_time"
private const val KEY_PRICE_IN: String = "price_in"
private const val KEY_PRICE_OUT: String = "price_out"
private const val KEY_CACHE_PRICE_IN: String = "cache_price_in"
