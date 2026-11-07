package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.feature.settings.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 报告的数值与时刻按当前界面语言显示（docs/ARCHITECTURE.md §11.9 第 2 条）。 */
@Composable
internal fun benchmarkLocale(): Locale = LocalConfiguration.current.locales.get(0)

/** 运行时刻。 */
@Composable
internal fun benchmarkTimestamp(epochMillis: Long): String {
    val locale: Locale = benchmarkLocale()
    val formatter: DateTimeFormatter =
        remember(locale) {
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale)
        }
    return formatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}

/** 毫秒数值，固定两位小数；绝对值为空时返回空。 */
internal fun millisecondsText(
    locale: Locale,
    nanos: Long?,
): String? = nanos?.let { value -> String.format(locale, "%.2f ms", value / NANOS_PER_MILLISECOND) }

/** 两次运行之间的变化量；正数表示本次更长。 */
internal fun changeText(
    locale: Locale,
    nanos: Long?,
): String? = nanos?.let { value -> String.format(locale, "%+.2f ms", value / NANOS_PER_MILLISECOND) }

/** 帧耗时数值；没有可用数值时明确给出结果。 */
@Composable
internal fun durationOrUnavailable(nanos: Long?): String =
    millisecondsText(benchmarkLocale(), nanos) ?: stringResource(R.string.benchmark_value_unavailable)

private const val NANOS_PER_MILLISECOND: Double = 1_000_000.0
