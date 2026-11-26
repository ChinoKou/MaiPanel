package io.github.chinokou.maipanel.core.ui.time

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.time.TimeFilterGranularity
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterKeycap
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class CustomBoundTarget {
    Start,
    End,
}

/**
 * 通用折叠展开式时间范围筛选控件（支持按分钟、按小时、按天、按月快捷档位，以及精确到秒的自定义起止日历）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun MaiTimeRangeField(
    timeRange: TimeRangeFilter,
    onSelectTimeRange: (TimeRangeFilter) -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.mai_time_range_title),
    initiallyExpanded: Boolean = false,
) {
    val zoneId: ZoneId = remember { ZoneId.systemDefault() }
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    var expanded: Boolean by rememberSaveable { mutableStateOf(initiallyExpanded) }
    var activeTabName: String by rememberSaveable {
        mutableStateOf(
            when (timeRange) {
                is TimeRangeFilter.Relative -> timeRange.granularity.name
                is TimeRangeFilter.CalendarPeriod -> timeRange.granularity.name
                TimeRangeFilter.All, is TimeRangeFilter.Custom -> TimeFilterGranularity.Day.name
            },
        )
    }
    var customModeOpen: Boolean by rememberSaveable { mutableStateOf(timeRange is TimeRangeFilter.Custom) }
    var activeBoundName: String by rememberSaveable { mutableStateOf(CustomBoundTarget.Start.name) }

    val activeTab: TimeFilterGranularity =
        TimeFilterGranularity.entries.firstOrNull { item -> item.name == activeTabName }
            ?: TimeFilterGranularity.Day
    val activeBound: CustomBoundTarget =
        CustomBoundTarget.entries.firstOrNull { item -> item.name == activeBoundName }
            ?: CustomBoundTarget.Start

    val isModified: Boolean = timeRange != TimeRangeFilter.All
    val borderColor: Color = if (isModified) MaiColor.accent else MaiColor.border
    val summaryText: String = maiTimeRangeSummaryLabel(timeRange = timeRange, zoneId = zoneId)
    val motionShort: Int = MaiMotion.short

    MaiExpandablePanel(
        title = title,
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        modifier = modifier,
        containerModifier =
            Modifier
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken.copy(alpha = 0.35f))
                .border(width = lineWidth, color = borderColor, shape = MaiShape.field),
        contentPaddingTop = 6.dp,
        contentSpacing = 8.dp,
        trailingSummary = {
            AnimatedContent(
                targetState = summaryText,
                transitionSpec = {
                    fadeIn(tween(durationMillis = motionShort)) togetherWith
                        fadeOut(tween(durationMillis = motionShort))
                },
                label = "maiTimeRangeSummary",
            ) { label ->
                MaiText(
                    text = label,
                    role = MaiTextRole.Body,
                    tone = if (isModified) MaiTextTone.AccentText else MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 185.dp),
                )
            }
        },
    ) {
        GranularityTabBar(
            selected = activeTab,
            onSelect = { tab -> activeTabName = tab.name },
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiFilterKeycap(
                label = stringResource(R.string.mai_time_all),
                selected = !customModeOpen && timeRange == TimeRangeFilter.All,
                onSelect = {
                    customModeOpen = false
                    onSelectTimeRange(TimeRangeFilter.All)
                },
                compact = true,
            )

            presetsForGranularity(activeTab).forEach { preset ->
                MaiFilterKeycap(
                    label = presetChipLabel(preset),
                    selected = !customModeOpen && timeRange == preset,
                    onSelect = {
                        customModeOpen = false
                        onSelectTimeRange(preset)
                    },
                    compact = true,
                )
            }

            MaiFilterKeycap(
                label = stringResource(R.string.mai_time_custom),
                selected = customModeOpen || timeRange is TimeRangeFilter.Custom,
                onSelect = {
                    customModeOpen = true
                    if (timeRange !is TimeRangeFilter.Custom) {
                        val nowZoned = Instant.now().atZone(zoneId)
                        val startOfToday =
                            nowZoned
                                .toLocalDate()
                                .atStartOfDay(zoneId)
                                .toInstant()
                                .toEpochMilli()
                        val endNow = nowZoned.withNano(0).toInstant().toEpochMilli()
                        onSelectTimeRange(
                            TimeRangeFilter.Custom(
                                startEpochMillis = startOfToday,
                                endEpochMillis = endNow,
                            ),
                        )
                    }
                },
                compact = true,
            )
        }

        val isCustomVisible: Boolean = customModeOpen || timeRange is TimeRangeFilter.Custom
        AnimatedVisibility(
            visible = isCustomVisible,
            enter = expandVertically(tween(motionShort)) + fadeIn(tween(motionShort)),
            exit = shrinkVertically(tween(motionShort)) + fadeOut(tween(motionShort)),
        ) {
            val customFilter: TimeRangeFilter.Custom =
                (timeRange as? TimeRangeFilter.Custom) ?: TimeRangeFilter.Custom()
            CustomDateTimeRangePanel(
                customFilter = customFilter,
                activeBound = activeBound,
                zoneId = zoneId,
                onSelectBound = { target -> activeBoundName = target.name },
                onUpdateCustom = onSelectTimeRange,
            )
        }
    }
}

/** 返回适合界面展示的当前时间范围摘要文字。 */
@Composable
public fun maiTimeRangeSummaryLabel(
    timeRange: TimeRangeFilter,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String =
    when (timeRange) {
        TimeRangeFilter.All,
        is TimeRangeFilter.Relative,
        is TimeRangeFilter.CalendarPeriod,
        -> {
            presetChipLabel(timeRange)
        }

        is TimeRangeFilter.Custom -> {
            val startText: String = formatCompactSummaryDateTime(timeRange.startEpochMillis, zoneId)
            val endText: String = formatCompactSummaryDateTime(timeRange.endEpochMillis, zoneId)
            "$startText ~ $endText"
        }
    }

@Composable
private fun GranularityTabBar(
    selected: TimeFilterGranularity,
    onSelect: (TimeFilterGranularity) -> Unit,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(width = lineWidth, color = MaiColor.border, shape = MaiShape.field)
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TimeFilterGranularity.entries.forEach { tab ->
            val isSelected: Boolean = tab == selected
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(MaiShape.field)
                        .background(if (isSelected) MaiColor.accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        ).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = granularityTabLabel(tab),
                    role = MaiTextRole.Caption,
                    tone = if (isSelected) MaiTextTone.AccentText else MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomDateTimeRangePanel(
    customFilter: TimeRangeFilter.Custom,
    activeBound: CustomBoundTarget,
    zoneId: ZoneId,
    onSelectBound: (CustomBoundTarget) -> Unit,
    onUpdateCustom: (TimeRangeFilter.Custom) -> Unit,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val currentEpochMillis: Long? =
        when (activeBound) {
            CustomBoundTarget.Start -> customFilter.startEpochMillis
            CustomBoundTarget.End -> customFilter.endEpochMillis
        }
    val fallbackNow: LocalDateTime = remember { LocalDateTime.now(zoneId).withNano(0) }
    val selectedDateTime: LocalDateTime =
        remember(currentEpochMillis, zoneId) {
            if (currentEpochMillis != null) {
                Instant
                    .ofEpochMilli(currentEpochMillis)
                    .atZone(zoneId)
                    .toLocalDateTime()
                    .withNano(0)
            } else {
                fallbackNow
            }
        }

    var displayedYear: Int by rememberSaveable(activeBound.name, currentEpochMillis) {
        mutableIntStateOf(selectedDateTime.year)
    }
    var displayedMonth: Int by rememberSaveable(activeBound.name, currentEpochMillis) {
        mutableIntStateOf(selectedDateTime.monthValue)
    }
    val currentYearMonth: YearMonth = YearMonth.of(displayedYear, displayedMonth.coerceIn(1, 12))

    val applyDateTime: (LocalDateTime?) -> Unit = { updated ->
        val nextMillis: Long? =
            updated
                ?.withNano(0)
                ?.atZone(zoneId)
                ?.toInstant()
                ?.toEpochMilli()
        val nextFilter =
            when (activeBound) {
                CustomBoundTarget.Start -> customFilter.copy(startEpochMillis = nextMillis)
                CustomBoundTarget.End -> customFilter.copy(endEpochMillis = nextMillis)
            }
        onUpdateCustom(nextFilter)
    }

    val startDate: LocalDate? =
        customFilter.startEpochMillis?.let { millis ->
            Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        }
    val endDate: LocalDate? =
        customFilter.endEpochMillis?.let { millis ->
            Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        }
    val weekdayLabels: Array<String> = stringArrayResource(R.array.mai_time_weekdays)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(width = lineWidth, color = MaiColor.border, shape = MaiShape.field)
                .padding(MaiSpacing.field),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoundSelectorBox(
                label = stringResource(R.string.mai_time_start_label),
                valueText = formatBoundDateTime(customFilter.startEpochMillis, zoneId),
                selected = activeBound == CustomBoundTarget.Start,
                onClick = { onSelectBound(CustomBoundTarget.Start) },
                modifier = Modifier.weight(1f),
            )
            MaiText(
                text = "→",
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
            BoundSelectorBox(
                label = stringResource(R.string.mai_time_end_label),
                valueText = formatBoundDateTime(customFilter.endEpochMillis, zoneId),
                selected = activeBound == CustomBoundTarget.End,
                onClick = { onSelectBound(CustomBoundTarget.End) },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiIconButton(
                icon = MaiIcons.Navigation.back,
                contentDescription = stringResource(R.string.mai_time_prev_month),
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                onClick = {
                    val prev = currentYearMonth.minusMonths(1)
                    displayedYear = prev.year
                    displayedMonth = prev.monthValue
                },
            )
            MaiText(
                text = stringResource(R.string.mai_time_month_header, currentYearMonth.year, currentYearMonth.monthValue),
                role = MaiTextRole.Subtitle,
            )
            MaiIconButton(
                icon = MaiIcons.Navigation.forward,
                contentDescription = stringResource(R.string.mai_time_next_month),
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                onClick = {
                    val next = currentYearMonth.plusMonths(1)
                    displayedYear = next.year
                    displayedMonth = next.monthValue
                },
            )
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayLabels.forEach { dayLabel ->
                Box(
                    modifier = Modifier.weight(1f).padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = dayLabel,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        }

        CalendarMonthGrid(
            yearMonth = currentYearMonth,
            activeDate = if (currentEpochMillis != null) selectedDateTime.toLocalDate() else null,
            startDate = startDate,
            endDate = endDate,
            onSelectDate = { pickedDate ->
                val baseTime: LocalTime =
                    if (currentEpochMillis != null) {
                        selectedDateTime.toLocalTime()
                    } else if (activeBound == CustomBoundTarget.Start) {
                        LocalTime.MIN
                    } else {
                        LocalTime.of(23, 59, 59)
                    }
                applyDateTime(LocalDateTime.of(pickedDate, baseTime))
            },
        )

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken.copy(alpha = 0.5f))
                    .padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline / 2),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiText(
                text = stringResource(R.string.mai_time_hms_title),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                TimeUnitStepper(
                    value = selectedDateTime.hour,
                    range = 0..23,
                    onValueChange = { nextHour -> applyDateTime(selectedDateTime.withHour(nextHour)) },
                    modifier = Modifier.weight(1f),
                )
                MaiText(text = ":", role = MaiTextRole.Subtitle)
                TimeUnitStepper(
                    value = selectedDateTime.minute,
                    range = 0..59,
                    onValueChange = { nextMinute -> applyDateTime(selectedDateTime.withMinute(nextMinute)) },
                    modifier = Modifier.weight(1f),
                )
                MaiText(text = ":", role = MaiTextRole.Subtitle)
                TimeUnitStepper(
                    value = selectedDateTime.second,
                    range = 0..59,
                    onValueChange = { nextSecond -> applyDateTime(selectedDateTime.withSecond(nextSecond)) },
                    modifier = Modifier.weight(1f),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiButton(
                    text = stringResource(R.string.mai_time_action_start_of_day),
                    onClick = { applyDateTime(selectedDateTime.toLocalDate().atTime(0, 0, 0)) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.mai_time_action_now),
                    onClick = {
                        val now = LocalDateTime.now(zoneId).withNano(0)
                        displayedYear = now.year
                        displayedMonth = now.monthValue
                        applyDateTime(now)
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.mai_time_action_end_of_day),
                    onClick = { applyDateTime(selectedDateTime.toLocalDate().atTime(23, 59, 59)) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                if (currentEpochMillis != null) {
                    MaiButton(
                        text = stringResource(R.string.mai_time_action_clear_bound),
                        onClick = { applyDateTime(null) },
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoundSelectorBox(
    label: String,
    valueText: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val borderColor: Color = if (selected) MaiColor.accent else MaiColor.border
    val bgColor: Color =
        if (selected) {
            MaiColor.accent.copy(alpha = 0.10f)
        } else {
            MaiColor.surfaceSunken.copy(alpha = 0.4f)
        }
    Column(
        modifier =
            modifier
                .clip(MaiShape.field)
                .background(bgColor)
                .border(width = lineWidth, color = borderColor, shape = MaiShape.field)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = MaiSpacing.inline, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Secondary,
            maxLines = 1,
        )
        MaiText(
            text = valueText,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CalendarMonthGrid(
    yearMonth: YearMonth,
    activeDate: LocalDate?,
    startDate: LocalDate?,
    endDate: LocalDate?,
    onSelectDate: (LocalDate) -> Unit,
) {
    val firstOfMonth: LocalDate = yearMonth.atDay(1)
    val leadingEmptyCount: Int = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val daysInMonth: Int = yearMonth.lengthOfMonth()
    val totalCells: Int = ((leadingEmptyCount + daysInMonth + 6) / 7) * 7
    val rangeMin: LocalDate? =
        if (startDate != null && endDate != null) {
            if (startDate <= endDate) startDate else endDate
        } else {
            null
        }
    val rangeMax: LocalDate? =
        if (startDate != null && endDate != null) {
            if (startDate <= endDate) endDate else startDate
        } else {
            null
        }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (week in 0 until (totalCells / 7)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (dayOfWeek in 0 until 7) {
                    val cellIndex: Int = week * 7 + dayOfWeek
                    val dayNumber: Int = cellIndex - leadingEmptyCount + 1
                    if (dayNumber !in 1..daysInMonth) {
                        Box(modifier = Modifier.weight(1f).height(32.dp))
                    } else {
                        val date: LocalDate = yearMonth.atDay(dayNumber)
                        val isActive: Boolean = date == activeDate
                        val isEndpoint: Boolean = date == startDate || date == endDate
                        val inRange: Boolean =
                            rangeMin != null && rangeMax != null && date >= rangeMin && date <= rangeMax
                        val cellBg: Color =
                            when {
                                isActive -> MaiColor.accent
                                isEndpoint -> MaiColor.accent.copy(alpha = 0.28f)
                                inRange -> MaiColor.accent.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }
                        val textTone: MaiTextTone =
                            when {
                                isActive -> MaiTextTone.OnPrimaryAction
                                isEndpoint -> MaiTextTone.AccentText
                                else -> MaiTextTone.Content
                            }
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .padding(1.dp)
                                    .clip(MaiShape.field)
                                    .background(cellBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                        onClick = { onSelectDate(date) },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiText(
                                text = dayNumber.toString(),
                                role = MaiTextRole.Caption,
                                tone = textTone,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeUnitStepper(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val span: Int = range.last - range.first + 1
    Row(
        modifier =
            modifier
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(width = lineWidth, color = MaiColor.border, shape = MaiShape.field)
                .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .clip(MaiShape.field)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            val next = range.first + ((value - range.first - 1 + span) % span)
                            onValueChange(next)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiText(text = "-", role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        }
        MaiText(
            text = "%02d".format(value),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Content,
        )
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .clip(MaiShape.field)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            val next = range.first + ((value - range.first + 1) % span)
                            onValueChange(next)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiText(text = "+", role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        }
    }
}

private fun presetsForGranularity(granularity: TimeFilterGranularity): List<TimeRangeFilter> =
    when (granularity) {
        TimeFilterGranularity.Minute -> {
            listOf(
                TimeRangeFilter.Relative(TimeFilterGranularity.Minute, 5),
                TimeRangeFilter.Relative(TimeFilterGranularity.Minute, 15),
                TimeRangeFilter.Relative(TimeFilterGranularity.Minute, 30),
            )
        }

        TimeFilterGranularity.Hour -> {
            listOf(
                TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 1),
                TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 3),
                TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 6),
                TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 12),
            )
        }

        TimeFilterGranularity.Day -> {
            listOf(
                TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Day),
                TimeRangeFilter.Relative(TimeFilterGranularity.Day, 3),
                TimeRangeFilter.Relative(TimeFilterGranularity.Day, 7),
                TimeRangeFilter.Relative(TimeFilterGranularity.Day, 14),
            )
        }

        TimeFilterGranularity.Month -> {
            listOf(
                TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Month),
                TimeRangeFilter.Relative(TimeFilterGranularity.Day, 30),
            )
        }
    }

@Composable
private fun granularityTabLabel(granularity: TimeFilterGranularity): String =
    when (granularity) {
        TimeFilterGranularity.Minute -> stringResource(R.string.mai_time_tab_minute)
        TimeFilterGranularity.Hour -> stringResource(R.string.mai_time_tab_hour)
        TimeFilterGranularity.Day -> stringResource(R.string.mai_time_tab_day)
        TimeFilterGranularity.Month -> stringResource(R.string.mai_time_tab_month)
    }

@Composable
private fun presetChipLabel(filter: TimeRangeFilter): String =
    when (filter) {
        TimeRangeFilter.All -> {
            stringResource(R.string.mai_time_all)
        }

        is TimeRangeFilter.Relative -> {
            when (filter.granularity) {
                TimeFilterGranularity.Minute -> stringResource(R.string.mai_time_preset_minutes, filter.amount)
                TimeFilterGranularity.Hour -> stringResource(R.string.mai_time_preset_hours, filter.amount)
                TimeFilterGranularity.Day, TimeFilterGranularity.Month -> stringResource(R.string.mai_time_preset_days, filter.amount)
            }
        }

        is TimeRangeFilter.CalendarPeriod -> {
            when (filter.granularity) {
                TimeFilterGranularity.Month -> stringResource(R.string.mai_time_preset_this_month)
                else -> stringResource(R.string.mai_time_preset_today)
            }
        }

        is TimeRangeFilter.Custom -> {
            stringResource(R.string.mai_time_custom)
        }
    }

@Composable
private fun formatBoundDateTime(
    epochMillis: Long?,
    zoneId: ZoneId,
): String {
    if (epochMillis == null) {
        return stringResource(R.string.mai_time_unbounded)
    }
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(BOUND_FORMATTER)
}

@Composable
private fun formatCompactSummaryDateTime(
    epochMillis: Long?,
    zoneId: ZoneId,
): String {
    if (epochMillis == null) {
        return stringResource(R.string.mai_time_unbounded)
    }
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(COMPACT_FORMATTER)
}

private val BOUND_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val COMPACT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
