package io.github.chinokou.maipanel.feature.panel.home.ui.home

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 运行时长的单个数值与单位分段。 */
internal data class UptimeSegment(
    val value: Long,
    val unitRes: Int,
)

/** 将运行时长转为单行分段列表，供仪表块按数字与单位分层排布。 */
internal fun uptimeSegments(uptime: Duration): List<UptimeSegment> {
    val safe: Duration = if (uptime.isNegative) Duration.ZERO else uptime
    val days: Long = safe.toDays()
    val hours: Long = safe.toHours() % HOURS_PER_DAY
    val minutes: Long = safe.toMinutes() % MINUTES_PER_HOUR
    val seconds: Long = safe.seconds % SECONDS_PER_MINUTE
    return when {
        days > 0L -> {
            listOf(
                UptimeSegment(value = days, unitRes = R.string.home_uptime_unit_days),
                UptimeSegment(value = hours, unitRes = R.string.home_uptime_unit_hours),
                UptimeSegment(value = minutes, unitRes = R.string.home_uptime_unit_minutes),
            )
        }

        hours > 0L -> {
            listOf(
                UptimeSegment(value = hours, unitRes = R.string.home_uptime_unit_hours),
                UptimeSegment(value = minutes, unitRes = R.string.home_uptime_unit_minutes),
            )
        }

        minutes > 0L -> {
            listOf(
                UptimeSegment(value = minutes, unitRes = R.string.home_uptime_unit_minutes),
            )
        }

        else -> {
            listOf(
                UptimeSegment(value = seconds, unitRes = R.string.home_uptime_unit_seconds),
            )
        }
    }
}

/** 运行时长按本地化格式显示（docs/ARCHITECTURE.md §11.9 第 2 条）。 */
@Composable
internal fun uptimeText(uptime: Duration): String {
    val days: Long = uptime.toDays()
    val hours: Long = uptime.toHours() % HOURS_PER_DAY
    val minutes: Long = uptime.toMinutes() % MINUTES_PER_HOUR
    val seconds: Long = uptime.seconds % SECONDS_PER_MINUTE
    return when {
        days > 0L -> stringResource(R.string.home_uptime_days, days, hours, minutes)
        hours > 0L -> stringResource(R.string.home_uptime_hours, hours, minutes)
        minutes > 0L -> stringResource(R.string.home_uptime_minutes, minutes)
        else -> stringResource(R.string.home_uptime_seconds, seconds)
    }
}

/** 服务端本地日期时间按当前界面语言的本地化格式显示；不换算手机时区（docs/ARCHITECTURE.md §11.9 第 2 条）。 */
@Composable
internal fun serverDateTimeText(serverTime: LocalDateTime): String {
    val resources: Resources = LocalResources.current
    val locale: Locale = resources.configuration.locales.get(0)
    val formatter: DateTimeFormatter =
        remember(locale) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale)
        }
    return formatter.format(serverTime)
}

/** 公告的副标题：来源与发布时间；缺项时不留下分隔符。 */
@Composable
internal fun newsSubtitle(entry: NewsEntry): String {
    val parts: List<String> =
        listOfNotNull(
            entry.source
                .takeIf { source -> source.isNotBlank() }
                ?.let { source -> stringResource(R.string.home_news_source, source) },
            entry.publishedAt?.let { publishedAt ->
                stringResource(R.string.home_news_published, serverDateTimeText(publishedAt))
            },
        )
    return parts.joinToString(separator = stringResource(R.string.home_meta_separator))
}

private const val HOURS_PER_DAY: Long = 24L

private const val MINUTES_PER_HOUR: Long = 60L

private const val SECONDS_PER_MINUTE: Long = 60L
