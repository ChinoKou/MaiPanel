package io.github.chinokou.maipanel.core.ui.state

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 写入操作的进度与结果，独立于已显示的内容（docs/ARCHITECTURE.md §11.6 第 1 条）。
 *
 * 成功与失败的结果由 [onDismiss] 交回 `Idle`，页面的内容状态不受影响。
 */
@Composable
public fun MaiSubmitFeedback(
    state: SubmitState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state == SubmitState.Idle) {
        return
    }
    val resources = LocalResources.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state is SubmitState.Succeeded) {
                MaiIcon(
                    imageVector = MaiIcons.Status.success,
                    contentDescription = null,
                    tint = MaiColor.success,
                )
            } else if (state is SubmitState.Failed) {
                MaiIcon(
                    imageVector = MaiIcons.Status.error,
                    contentDescription = null,
                    tint = MaiColor.danger,
                )
            }
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiText(
                text = statusText(state, resources),
                role = MaiTextRole.Body,
                modifier = Modifier.weight(1f),
                tone = if (state is SubmitState.Failed) MaiTextTone.Danger else MaiTextTone.Content,
            )
            if (state is SubmitState.Succeeded || state is SubmitState.Failed) {
                MaiIconButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.mai_submit_dismiss),
                    onClick = onDismiss,
                    modifier = Modifier.testTag(MaiStateTestTags.SUBMIT_DISMISS),
                )
            }
        }
        if (state is SubmitState.Failed) {
            val presentation: ErrorPresentation = state.error.presentation(resources)
            presentation.message?.let { message ->
                MaiText(text = message, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
        if (state == SubmitState.Submitting) {
            MaiProgress(progress = null, showLabel = false)
        }
    }
}

@Composable
private fun statusText(
    state: SubmitState,
    resources: Resources,
): String =
    when (state) {
        SubmitState.Idle -> ""
        SubmitState.Submitting -> stringResource(R.string.mai_submit_submitting)
        SubmitState.Succeeded -> stringResource(R.string.mai_submit_succeeded)
        is SubmitState.Failed -> state.error.presentation(resources).title
    }
