package io.github.chinokou.maipanel.feature.apps.logs.ui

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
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
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableField
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsTimeRangeFilter
import io.github.chinokou.maipanel.feature.apps.logs.domain.TimeFilterGranularity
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
 * 折叠展开式精确时间范围选择器（支持按分钟、按小时、按天、按月快捷档位，以及精确到年月日时分秒的自定义起止日历）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogsTimeRangeExpandableField(
    timeRange: LogsTimeRangeFilter,
    onSelectTimeRange: (LogsTimeRangeFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoneId: ZoneId = remember { ZoneId.systemDefault() }
    var expanded: Boolean by rememberSaveable { mutableStateOf(false) }
    var activeTabName: String by rememberSaveable {
        mutableStateOf(
            when (timeRange) {
                is LogsTimeRangeFilter.Relative -> timeRange.granularity.name
                is LogsTimeRangeFilter.CalendarPeriod -> timeRange.granularity.name
                LogsTimeRangeFilter.All, is LogsTimeRangeFilter.Custom -> TimeFilterGranularity.Day.name
            },
        )
    }
    var customModeOpen: Boolean by rememberSaveable { mutableStateOf(timeRange is LogsTimeRangeFilter.Custom) }
    var activeBoundName: String by rememberSaveable { mutableStateOf(CustomBoundTarget.Start.name) }

    val activeTab: TimeFilterGranularity =
        TimeFilterGranularity.entries.firstOrNull { item -> item.name == activeTabName }
            ?: TimeFilterGranularity.Day
    val activeBound: CustomBoundTarget =
        CustomBoundTarget.entries.firstOrNull { item -> item.name == activeBoundName }
            ?: CustomBoundTarget.Start

    val summaryText: String = timeRangeSummaryLabel(timeRange = timeRange, zoneId = zoneId)
    val motionShort: Int = MaiMotion.short

    MaiExpandableField(
        title = stringResource(R.string.logs_sheet_section_time),
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        modifier = modifier,
        modified = timeRange != LogsTimeRangeFilter.All,
        trailingSummary = {
            AnimatedContent(
                targetState = summaryText,
                transitionSpec = {
                    fadeIn(tween(durationMillis = motionShort)) togetherWith
                        fadeOut(tween(durationMillis = motionShort))
                },
                label = "logsTimeRangeSummary",
            ) { label ->
                MaiText(
                    text = label,
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 185.dp),
                )
            }
        },
    ) {
        // 顶部粒度页签栏：按分钟 / 按小时 / 按天 / 按月
        GranularityTabBar(
            selected = activeTab,
            onSelect = { tab ->
                activeTabName = tab.name
            },
        )

        // 当前粒度下的快捷档位 + 全部时间 + 自定义按钮
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiFilterKeycap(
                label = stringResource(R.string.logs_time_all),
                selected = !customModeOpen && timeRange == LogsTimeRangeFilter.All,
                onSelect = {
                    customModeOpen = false
                    onSelectTimeRange(LogsTimeRangeFilter.All)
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
                label = stringResource(R.string.logs_time_custom),
                selected = customModeOpen || timeRange is LogsTimeRangeFilter.Custom,
                onSelect = {
                    customModeOpen = true
                    if (timeRange !is LogsTimeRangeFilter.Custom) {
                        val nowZoned = Instant.now().atZone(zoneId)
                        val startOfToday =
                            nowZoned
                                .toLocalDate()
                                .atStartOfDay(zoneId)
                                .toInstant()
                                .toEpochMilli()
                        val endNow = nowZoned.withNano(0).toInstant().toEpochMilli()
                        onSelectTimeRange(
                            LogsTimeRangeFilter.Custom(
                                startEpochMillis = startOfToday,
                                endEpochMillis = endNow,
                            ),
                        )
                    }
                },
                compact = true,
            )
        }

        // 自定义精确起止日期与时分秒折叠面板
        val isCustomVisible: Boolean = customModeOpen || timeRange is LogsTimeRangeFilter.Custom
        AnimatedVisibility(
            visible = isCustomVisible,
            enter = expandVertically(tween(motionShort)) + fadeIn(tween(motionShort)),
            exit = shrinkVertically(tween(motionShort)) + fadeOut(tween(motionShort)),
        ) {
            val customFilter: LogsTimeRangeFilter.Custom =
                (timeRange as? LogsTimeRangeFilter.Custom) ?: LogsTimeRangeFilter.Custom()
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
    customFilter: LogsTimeRangeFilter.Custom,
    activeBound: CustomBoundTarget,
    zoneId: ZoneId,
    onSelectBound: (CustomBoundTarget) -> Unit,
    onUpdateCustom: (LogsTimeRangeFilter.Custom) -> Unit,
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
        // 起止时间槽位切换卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoundSelectorBox(
                label = stringResource(R.string.logs_time_start_label),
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
                label = stringResource(R.string.logs_time_end_label),
                valueText = formatBoundDateTime(customFilter.endEpochMillis, zoneId),
                selected = activeBound == CustomBoundTarget.End,
                onClick = { onSelectBound(CustomBoundTarget.End) },
                modifier = Modifier.weight(1f),
            )
        }

        // 月历头部切换
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiIconButton(
                icon = MaiIcons.Navigation.back,
                contentDescription = "-",
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                onClick = {
                    val prev = currentYearMonth.minusMonths(1)
                    displayedYear = prev.year
                    displayedMonth = prev.monthValue
                },
            )
            MaiText(
                text = stringResource(R.string.logs_time_month_header, currentYearMonth.year, currentYearMonth.monthValue),
                role = MaiTextRole.Subtitle,
            )
            MaiIconButton(
                icon = MaiIcons.Navigation.forward,
                contentDescription = "+",
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                onClick = {
                    val next = currentYearMonth.plusMonths(1)
                    displayedYear = next.year
                    displayedMonth = next.monthValue
                },
            )
        }

        // 星期表头（一 .. 日）
        val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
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

        // 当月日期网格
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

        // 精确到时分秒的步进调整行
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
                text = stringResource(R.string.logs_time_hms_title),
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
                    onValueChange = { nextHour ->
                        applyDateTime(selectedDateTime.withHour(nextHour))
                    },
                    modifier = Modifier.weight(1f),
                )
                MaiText(text = ":", role = MaiTextRole.Subtitle)
                TimeUnitStepper(
                    value = selectedDateTime.minute,
                    range = 0..59,
                    onValueChange = { nextMinute ->
                        applyDateTime(selectedDateTime.withMinute(nextMinute))
                    },
                    modifier = Modifier.weight(1f),
                )
                MaiText(text = ":", role = MaiTextRole.Subtitle)
                TimeUnitStepper(
                    value = selectedDateTime.second,
                    range = 0..59,
                    onValueChange = { nextSecond ->
                        applyDateTime(selectedDateTime.withSecond(nextSecond))
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiButton(
                    text = stringResource(R.string.logs_time_action_start_of_day),
                    onClick = { applyDateTime(selectedDateTime.toLocalDate().atTime(0, 0, 0)) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.logs_time_action_now),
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
                    text = stringResource(R.string.logs_time_action_end_of_day),
                    onClick = { applyDateTime(selectedDateTime.toLocalDate().atTime(23, 59, 59)) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                if (currentEpochMillis != null) {
                    MaiButton(
                        text = stringResource(R.string.logs_time_action_clear_bound),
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

private fun presetsForGranularity(granularity: TimeFilterGranularity): List<LogsTimeRangeFilter> =
    when (granularity) {
        TimeFilterGranularity.Minute -> {
            listOf(
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Minute, 5),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Minute, 15),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Minute, 30),
            )
        }

        TimeFilterGranularity.Hour -> {
            listOf(
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Hour, 1),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Hour, 3),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Hour, 6),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Hour, 12),
            )
        }

        TimeFilterGranularity.Day -> {
            listOf(
                LogsTimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Day),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Day, 3),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Day, 7),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Day, 14),
            )
        }

        TimeFilterGranularity.Month -> {
            listOf(
                LogsTimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Month),
                LogsTimeRangeFilter.Relative(TimeFilterGranularity.Day, 30),
            )
        }
    }

@Composable
private fun granularityTabLabel(granularity: TimeFilterGranularity): String =
    when (granularity) {
        TimeFilterGranularity.Minute -> stringResource(R.string.logs_time_tab_minute)
        TimeFilterGranularity.Hour -> stringResource(R.string.logs_time_tab_hour)
        TimeFilterGranularity.Day -> stringResource(R.string.logs_time_tab_day)
        TimeFilterGranularity.Month -> stringResource(R.string.logs_time_tab_month)
    }

@Composable
private fun presetChipLabel(filter: LogsTimeRangeFilter): String =
    when (filter) {
        LogsTimeRangeFilter.All -> {
            stringResource(R.string.logs_time_all)
        }

        is LogsTimeRangeFilter.Relative -> {
            when (filter.granularity) {
                TimeFilterGranularity.Minute -> stringResource(R.string.logs_time_preset_minutes, filter.amount)
                TimeFilterGranularity.Hour -> stringResource(R.string.logs_time_preset_hours, filter.amount)
                TimeFilterGranularity.Day, TimeFilterGranularity.Month -> stringResource(R.string.logs_time_preset_days, filter.amount)
            }
        }

        is LogsTimeRangeFilter.CalendarPeriod -> {
            when (filter.granularity) {
                TimeFilterGranularity.Month -> stringResource(R.string.logs_time_preset_this_month)
                else -> stringResource(R.string.logs_time_preset_today)
            }
        }

        is LogsTimeRangeFilter.Custom -> {
            stringResource(R.string.logs_time_custom)
        }
    }

@Composable
internal fun timeRangeSummaryLabel(
    timeRange: LogsTimeRangeFilter,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String =
    when (timeRange) {
        LogsTimeRangeFilter.All,
        is LogsTimeRangeFilter.Relative,
        is LogsTimeRangeFilter.CalendarPeriod,
        -> {
            presetChipLabel(timeRange)
        }

        is LogsTimeRangeFilter.Custom -> {
            val startText: String = formatCompactSummaryDateTime(timeRange.startEpochMillis, zoneId)
            val endText: String = formatCompactSummaryDateTime(timeRange.endEpochMillis, zoneId)
            "$startText ~ $endText"
        }
    }

@Composable
private fun formatBoundDateTime(
    epochMillis: Long?,
    zoneId: ZoneId,
): String {
    if (epochMillis == null) {
        return stringResource(R.string.logs_time_unbounded)
    }
    return FULL_DATETIME_FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
}

@Composable
private fun formatCompactSummaryDateTime(
    epochMillis: Long?,
    zoneId: ZoneId,
): String {
    if (epochMillis == null) {
        return stringResource(R.string.logs_time_unbounded)
    }
    return COMPACT_DATETIME_FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
}

private val FULL_DATETIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val COMPACT_DATETIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
