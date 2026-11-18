package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import java.time.Duration

/**
 * 页面状态容器：加载、空、内容（含部分可用）与错误（docs/ARCHITECTURE.md §11.6 第 1 条）。
 *
 * `ApiError` 的界面处理只在这里发生。`Unauthorized` 不渲染任何内容：会话进入 `NeedsLogin` 后
 * 由应用外壳切换登录页。`empty` 必填，空状态的文案与操作由页面给出；[modifier] 应用到容器的根布局。
 *
 * @param state 内容状态。
 * @param onRetry 重试回调。
 * @param modifier 修饰符。
 * @param onViewRawData 打开专家模式查看原始数据的入口；为空时不显示该入口。
 * @param empty 空状态内容。
 * @param content 内容槽。
 */
@Composable
public fun <T> MaiStateContainer(
    state: ContentState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onViewRawData: (() -> Unit)? = null,
    empty: @Composable () -> Unit,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        ContentState.Loading -> {
            MaiLoadingState(modifier = modifier)
        }

        ContentState.Empty -> {
            Box(modifier = modifier) {
                empty()
            }
        }

        is ContentState.Failed -> {
            FailedContent(
                error = state.error,
                onRetry = onRetry,
                onViewRawData = onViewRawData,
                modifier = modifier,
            )
        }

        is ContentState.Content -> {
            Column(modifier = modifier) {
                if (state.partialErrors.isNotEmpty()) {
                    PartialErrorsNotice(errors = state.partialErrors, onRetry = onRetry)
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                }
                content(state.value)
            }
        }
    }
}

@Composable
private fun FailedContent(
    error: ApiError,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    modifier: Modifier,
) {
    // Unauthorized 不显示任何内容：会话进入 NeedsLogin 后由应用外壳切换页面。
    if (error is ApiError.Unauthorized) {
        return
    }
    val resources = LocalResources.current
    val presentation: ErrorPresentation = error.presentation(resources)
    val countdown: Duration? =
        if (error is ApiError.RateLimited) {
            rememberCountdown(duration = error.retryAfter, restartKey = 0L).value
        } else {
            null
        }
    val description: String =
        if (countdown != null) {
            stringResource(
                R.string.mai_state_error_rate_limited_message,
                countdownText(resources, countdown),
            )
        } else {
            presentation.message.orEmpty()
        }
    Column(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MaiErrorState(
            title = presentation.title,
            description = description,
            onRetry = onRetry,
            retryEnabled = presentation.retryable && countdown == null,
        )
        if (presentation.showsRawData && onViewRawData != null) {
            MaiButton(
                text = stringResource(R.string.mai_state_error_raw_data),
                onClick = onViewRawData,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(MaiStateTestTags.ERROR_RAW_DATA),
            )
        }
    }
}

@Composable
private fun PartialErrorsNotice(
    errors: List<ApiError>,
    onRetry: () -> Unit,
) {
    var expanded: Boolean by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MaiIcon(
                ref = MaiIcons.Status.warning,
                contentDescription = null,
                tint = MaiColor.warning,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiText(
                text = stringResource(R.string.mai_state_partial_title),
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
            )
            MaiIconButton(
                icon = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                contentDescription =
                    stringResource(
                        if (expanded) R.string.mai_state_partial_collapse else R.string.mai_state_partial_expand,
                    ),
                onClick = { expanded = !expanded },
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(MaiStateTestTags.PARTIAL_TOGGLE),
            )
        }
        if (expanded) {
            errors.forEach { error ->
                val presentation: ErrorPresentation = error.presentation(resources)
                MaiText(
                    text = presentation.message ?: presentation.title,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
        MaiButton(
            text = stringResource(R.string.mai_state_partial_retry),
            onClick = onRetry,
            style = MaiButtonStyle.Text,
            modifier = Modifier.testTag(MaiStateTestTags.PARTIAL_RETRY),
        )
    }
}
