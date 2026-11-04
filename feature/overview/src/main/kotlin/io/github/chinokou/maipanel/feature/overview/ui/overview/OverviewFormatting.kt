package io.github.chinokou.maipanel.feature.overview.ui.overview

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.feature.overview.R
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 运行时长按本地化格式显示（docs/ARCHITECTURE.md §11.9 第 2 条）。 */
@Composable
internal fun uptimeText(uptime: Duration): String {
    val days: Long = uptime.toDays()
    val hours: Long = uptime.toHours() % HOURS_PER_DAY
    val minutes: Long = uptime.toMinutes() % MINUTES_PER_HOUR
    val seconds: Long = uptime.seconds % SECONDS_PER_MINUTE
    return when {
        days > 0L -> stringResource(R.string.overview_uptime_days, days, hours, minutes)
        hours > 0L -> stringResource(R.string.overview_uptime_hours, hours, minutes)
        minutes > 0L -> stringResource(R.string.overview_uptime_minutes, minutes)
        else -> stringResource(R.string.overview_uptime_seconds, seconds)
    }
}

/** 时刻按当前界面语言的本地化格式显示（docs/ARCHITECTURE.md §11.9 第 2 条）。 */
@Composable
internal fun instantText(instant: Instant): String {
    val resources: Resources = LocalResources.current
    val locale: Locale = resources.configuration.locales.get(0)
    val formatter: DateTimeFormatter =
        remember(locale) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale)
        }
    return formatter.format(instant.atZone(ZoneId.systemDefault()))
}

/** 公告的副标题：来源与发布时间；缺项时不留下分隔符。 */
@Composable
internal fun newsSubtitle(entry: NewsEntry): String {
    val parts: List<String> =
        listOfNotNull(
            entry.source
                .takeIf { source -> source.isNotBlank() }
                ?.let { source -> stringResource(R.string.overview_news_source, source) },
            entry.publishedAt?.let { publishedAt ->
                stringResource(R.string.overview_news_published, instantText(publishedAt))
            },
        )
    return parts.joinToString(separator = stringResource(R.string.overview_meta_separator))
}

private const val HOURS_PER_DAY: Long = 24L

private const val MINUTES_PER_HOUR: Long = 60L

private const val SECONDS_PER_MINUTE: Long = 60L
