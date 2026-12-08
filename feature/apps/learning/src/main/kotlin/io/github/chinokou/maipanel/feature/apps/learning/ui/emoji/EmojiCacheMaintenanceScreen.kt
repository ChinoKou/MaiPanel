package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiCacheUiState
import java.util.Locale

/** 表情包缩略图缓存维护二级页。 */
@Composable
internal fun EmojiCacheMaintenanceScreen(
    state: EmojiCacheUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onPreheatLimitChange: (String) -> Unit,
    onCleanup: () -> Unit,
    onPreheat: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stats = state.stats
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_emoji_cache_title),
                onBack = onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.refresh,
                        contentDescription = stringResource(R.string.learning_action_refresh),
                        onClick = onRefresh,
                        enabled = !state.operating,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            if (state.loading && stats.cacheDir.isBlank()) {
                MaiLoadingState(description = "正在读取缩略图缓存统计…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }
            if (state.lastOperationMessage != null) {
                MaiInlineFeedbackStrip(text = state.lastOperationMessage, status = MaiStatus.Success)
            }

            MaiScreenMetricRow(
                metrics =
                    listOf(
                        MaiScreenMetric(label = "缓存文件", value = stats.totalCount.toString()),
                        MaiScreenMetric(label = "总表情数", value = stats.emojiCount.toString()),
                        MaiScreenMetric(
                            label = "占用空间",
                            value = String.format(Locale.US, "%.2f MB", stats.totalSizeMb),
                        ),
                    ),
                footer = {
                    MaiMeter(
                        fraction = (stats.coveragePercent / 100.0).toFloat().coerceIn(0f, 1f),
                        label = "缩略图覆盖率",
                        valueText = String.format(Locale.US, "%.1f%%", stats.coveragePercent),
                        status = if (stats.coveragePercent >= 80.0) MaiStatus.Success else MaiStatus.Info,
                    )
                },
            )
            if (stats.cacheDir.isNotBlank()) {
                MaiText(
                    text = "缓存目录：${stats.cacheDir}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            MaiCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiText(text = stringResource(R.string.learning_emoji_cache_preheat), role = MaiTextRole.Label)
                    MaiText(
                        text = "按使用频率由高到低同步生成缺失缩略图（数量 1–1000，数量较大时耗时较长）。",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiTextField(
                            value = state.preheatLimitInput,
                            onValueChange = onPreheatLimitChange,
                            label = "预热数量",
                            enabled = !state.operating,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        MaiButton(
                            text = if (state.operating) "执行中…" else "开始预热",
                            onClick = onPreheat,
                            enabled = !state.operating,
                        )
                    }
                }
            }

            MaiCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiText(text = "清理维护", role = MaiTextRole.Label)
                    MaiButton(
                        text = stringResource(R.string.learning_emoji_cache_cleanup),
                        onClick = onCleanup,
                        enabled = !state.operating,
                        style = MaiButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = stringResource(R.string.learning_emoji_cache_clear),
                        onClick = onClearAll,
                        enabled = !state.operating,
                        style = MaiButtonStyle.Danger,
                        icon = MaiIcons.Action.delete,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
