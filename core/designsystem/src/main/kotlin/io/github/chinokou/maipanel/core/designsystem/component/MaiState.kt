package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.roundToInt

/**
 * 空状态：说明文字与一个主操作。
 *
 * @param title 标题。
 * @param description 说明。
 * @param actionLabel 主操作文字。
 * @param onAction 主操作回调。
 * @param modifier 修饰符。
 * @param icon 状态图标。
 */
@Composable
public fun MaiEmptyState(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Domain.statistics,
) {
    EmptyStateColumn(modifier = modifier) {
        MaiIcon(ref = icon, contentDescription = null, tint = MaiColor.contentSecondary)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        MaiButton(text = actionLabel, onClick = onAction)
    }
}

/**
 * 空状态：只有说明文字，没有主操作。
 *
 * 用于骨架页面与不能从本页开始下一件事的页面；页面有自己的主要操作时用带操作的重载。
 *
 * @param title 标题。
 * @param description 说明。
 * @param modifier 修饰符。
 * @param icon 状态图标。
 */
@Composable
public fun MaiEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Domain.statistics,
) {
    EmptyStateColumn(modifier = modifier) {
        MaiIcon(ref = icon, contentDescription = null, tint = MaiColor.contentSecondary)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
    }
}

/** 空状态的列布局；两种重载只有内容不同。 */
@Composable
private fun EmptyStateColumn(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(MaiSpacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        content = content,
    )
}

/**
 * 错误状态：说明文字与重试操作。
 *
 * `ApiError` 到文案的映射由上层状态容器负责，这里只接收文字。
 *
 * @param title 标题。
 * @param description 说明。
 * @param onRetry 重试回调。
 * @param modifier 修饰符。
 * @param retryLabel 重试操作文字。
 * @param retryEnabled 重试操作是否可用；限流倒计时期间关闭。
 */
@Composable
public fun MaiErrorState(
    title: String,
    description: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.mai_action_retry),
    retryEnabled: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(MaiSpacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiIcon(ref = MaiIcons.Status.error, contentDescription = null, tint = MaiColor.danger)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        MaiButton(
            text = retryLabel,
            onClick = onRetry,
            modifier = Modifier.testTag(MaiTestTags.ERROR_RETRY),
            enabled = retryEnabled,
        )
    }
}

/**
 * 加载状态：进度指示与可选说明，向读屏发布 live region。
 *
 * @param modifier 修饰符。
 * @param description 可选说明。
 */
@Composable
public fun MaiLoadingState(
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(MaiSpacing.page)
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(MaiComponentMetrics.stateProgressSize),
            color = MaiColor.info,
        )
        if (description != null) {
            MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        }
    }
}

/**
 * 进度条：确定与不确定两种形态，百分比文字可以关闭。
 *
 * @param progress 进度，取值 0 到 1；为 null 表示不确定形态。
 * @param modifier 修饰符。
 * @param showLabel 是否显示百分比文字。
 */
@Composable
public fun MaiProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        if (progress == null) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaiColor.info,
            )
            return@Column
        }
        val clamped: Float = progress.coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { clamped },
            modifier = Modifier.fillMaxWidth(),
            color = MaiColor.info,
        )
        if (showLabel) {
            MaiText(
                text = "${(clamped * 100).roundToInt()} %",
                role = MaiTextRole.Number,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

@MaiPreviews
@Composable
private fun MaiStatePreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.section)) {
            MaiEmptyState(
                title = "还没有记录",
                description = "创建第一条记录后会显示在这里。",
                actionLabel = "新建",
                onAction = {},
            )
            MaiErrorState(
                title = "无法连接实例",
                description = "检查网络与实例地址后重试。",
                onRetry = {},
            )
            MaiLoadingState(description = "正在加载实例列表")
            MaiProgress(progress = 0.42f)
            MaiProgress(progress = null)
        }
    }
}

@MaiPreviews
@Composable
private fun MaiProgressLabelHiddenPreview() {
    MaiPreviewSurface {
        MaiProgress(progress = 0.8f, showLabel = false)
    }
}
