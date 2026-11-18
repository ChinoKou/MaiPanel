package io.github.chinokou.maipanel.core.ui.editor

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.delay

/** 顶栏常驻保存状态胶囊的显示状态，优先级为失败、提交中、未保存、保存成功、已同步。 */
public sealed interface ConfigCapsuleStatus {
    /** 最近一次保存失败，展示失败短标题与重试操作。 */
    public data class Failed(
        public val errorTitle: String,
    ) : ConfigCapsuleStatus

    /** 正在提交保存到服务端。 */
    public data object Submitting : ConfigCapsuleStatus

    /** 内存中存在待提交修改。 */
    public data object Unsaved : ConfigCapsuleStatus

    /** 本次保存刚成功。 */
    public data object Saved : ConfigCapsuleStatus

    /** 当前内容与服务端保持一致。 */
    public data object Synced : ConfigCapsuleStatus
}

/**
 * 配置模块顶栏常驻保存状态胶囊。
 *
 * 左侧区域在未保存或失败时响应点击；右侧按钮负责手动保存或重试。传入 [onLongClick] 时，
 * 长按胶囊任意区域触发震动反馈并执行附加管理动作（例如打开模型配置副本弹窗）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun ConfigSaveCapsule(
    status: ConfigCapsuleStatus,
    onStatusClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val failed: Boolean = status is ConfigCapsuleStatus.Failed
    val submitting: Boolean = status is ConfigCapsuleStatus.Submitting
    val unsaved: Boolean = status is ConfigCapsuleStatus.Unsaved
    var justSucceeded: Boolean by remember { mutableStateOf(false) }

    LaunchedEffect(status) {
        if (status is ConfigCapsuleStatus.Saved) {
            justSucceeded = true
            delay(SAVED_BANNER_DURATION_MS)
            justSucceeded = false
        } else {
            justSucceeded = false
        }
    }

    val showSucceeded: Boolean = justSucceeded && !unsaved && !failed
    val saveEnabled: Boolean = (unsaved || failed) && !submitting
    val failureTitle: String =
        (status as? ConfigCapsuleStatus.Failed)
            ?.errorTitle
            .orEmpty()
            .ifBlank { stringResource(R.string.mai_editor_save_failed) }

    val infiniteTransition = rememberInfiniteTransition(label = "configSaveCapsuleMotion")
    val dotAlpha: Float by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = DOT_PULSE_DURATION_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "configSaveDotAlpha",
    )

    val spinRotation: Float by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = SPIN_DURATION_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "configSpinRotation",
    )

    val capsuleBorderColor: Color =
        when {
            failed -> MaiColor.danger.copy(alpha = 0.9f)
            showSucceeded -> MaiColor.success.copy(alpha = 0.85f)
            submitting -> MaiColor.warning.copy(alpha = 0.6f)
            unsaved -> MaiColor.warning.copy(alpha = 0.85f)
            else -> MaiColor.border.copy(alpha = 0.4f)
        }

    val capsuleBackgroundColor: Color =
        when {
            failed -> MaiColor.danger.copy(alpha = 0.1f)
            showSucceeded -> MaiColor.success.copy(alpha = 0.1f)
            submitting -> MaiColor.surfaceSunken.copy(alpha = 0.85f)
            unsaved -> MaiColor.surfaceSunken.copy(alpha = 0.85f)
            else -> MaiColor.surfaceSunken.copy(alpha = 0.45f)
        }

    val handleLongClick: (() -> Unit)? =
        onLongClick?.let { callback ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                callback()
            }
        }

    Row(
        modifier =
            modifier
                .height(34.dp)
                .clip(MaiShape.pill)
                .background(capsuleBackgroundColor)
                .border(
                    width = 1.dp,
                    color = capsuleBorderColor,
                    shape = MaiShape.pill,
                ).then(
                    if (handleLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = { if (unsaved || failed) onStatusClick() },
                            onLongClick = handleLongClick,
                        )
                    } else {
                        Modifier
                    },
                ).padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .clip(MaiShape.pill)
                    .then(
                        if (unsaved || failed || handleLongClick != null) {
                            Modifier.combinedClickable(
                                role = Role.Button,
                                onClick = { if (unsaved || failed) onStatusClick() },
                                onLongClick = handleLongClick,
                            )
                        } else {
                            Modifier
                        },
                    ).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            when {
                failed -> {
                    MaiIcon(
                        ref = MaiIcons.Status.error,
                        contentDescription = null,
                        tint = MaiColor.danger,
                        modifier = Modifier.size(13.dp),
                    )
                    MaiText(
                        text = failureTitle,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.DangerText,
                    )
                }

                showSucceeded -> {
                    MaiIcon(
                        ref = MaiIcons.Status.success,
                        contentDescription = null,
                        tint = MaiColor.success,
                        modifier = Modifier.size(13.dp),
                    )
                    MaiText(
                        text = stringResource(R.string.mai_editor_saved_success),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.SuccessText,
                    )
                }

                submitting -> {
                    MaiIcon(
                        ref = MaiIcons.Action.refresh,
                        contentDescription = null,
                        tint = MaiColor.warning,
                        modifier =
                            Modifier
                                .size(13.dp)
                                .graphicsLayer { rotationZ = spinRotation },
                    )
                    MaiText(
                        text = stringResource(R.string.mai_editor_saving),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.WarningText,
                    )
                }

                unsaved -> {
                    Box(
                        modifier =
                            Modifier
                                .size(7.dp)
                                .clip(MaiShape.pill)
                                .background(MaiColor.warning.copy(alpha = dotAlpha)),
                    )
                    MaiText(
                        text = stringResource(R.string.mai_editor_unsaved_changes),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.WarningText,
                    )
                }

                else -> {
                    Box(
                        modifier =
                            Modifier
                                .size(6.dp)
                                .clip(MaiShape.pill)
                                .background(MaiColor.contentSecondary.copy(alpha = 0.6f)),
                    )
                    MaiText(
                        text = stringResource(R.string.mai_editor_status_synced),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        }

        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(
                        when {
                            failed -> MaiColor.danger.copy(alpha = 0.4f)
                            showSucceeded -> MaiColor.success.copy(alpha = 0.4f)
                            unsaved || submitting -> MaiColor.border.copy(alpha = 0.6f)
                            else -> MaiColor.border.copy(alpha = 0.35f)
                        },
                    ),
        )

        Box(
            modifier =
                Modifier
                    .height(26.dp)
                    .clip(MaiShape.pill)
                    .background(
                        when {
                            failed -> MaiColor.danger
                            showSucceeded -> MaiColor.success
                            submitting -> MaiColor.primaryAction.copy(alpha = 0.5f)
                            unsaved -> MaiColor.primaryAction
                            else -> Color.Transparent
                        },
                    ).combinedClickable(
                        enabled = saveEnabled || handleLongClick != null,
                        role = Role.Button,
                        onClick = { if (saveEnabled) onSaveClick() },
                        onLongClick = handleLongClick,
                    ).padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            MaiText(
                text =
                    when {
                        failed -> stringResource(R.string.mai_editor_retry)
                        showSucceeded -> stringResource(R.string.mai_editor_done)
                        else -> stringResource(R.string.mai_editor_save)
                    },
                role = MaiTextRole.Caption,
                tone =
                    when {
                        failed || showSucceeded || unsaved || submitting -> MaiTextTone.OnPrimaryAction
                        else -> MaiTextTone.Disabled
                    },
            )
        }
    }
}

private const val SAVED_BANNER_DURATION_MS: Long = 2_200L
private const val DOT_PULSE_DURATION_MS: Int = 900
private const val SPIN_DURATION_MS: Int = 800
