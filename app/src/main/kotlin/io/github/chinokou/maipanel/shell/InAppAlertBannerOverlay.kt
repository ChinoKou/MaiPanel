package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBannerEvent
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 应用位于前台时在顶部叠加的不阻塞操作轻提示横幅（docs/ARCHITECTURE.md §12）。
 *
 * 支持弹性滑入滑出、上滑手势快速关闭、4.5 秒后自动收起以及点按跳转并标为已读；
 * 横幅之外区域完全透传触摸操作。
 */
@Composable
internal fun InAppAlertBannerHost(
    bus: InAppAlertBus?,
    onOpenAlert: (InAppAlertBannerEvent) -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
) {
    if (bus == null) return
    var activeEvent: InAppAlertBannerEvent? by remember { mutableStateOf(null) }
    var dragOffsetPx: Float by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(bus) {
        bus.events.collect { event ->
            dragOffsetPx = 0f
            activeEvent = event
        }
    }

    LaunchedEffect(activeEvent?.id, activeEvent?.timestampEpochMillis) {
        val current: InAppAlertBannerEvent? = activeEvent
        if (current != null) {
            val timeoutMs: Long =
                if (!current.actionLabel.isNullOrBlank()) {
                    BANNER_ACTION_AUTO_DISMISS_MILLIS
                } else {
                    BANNER_AUTO_DISMISS_MILLIS
                }
            delay(timeoutMs)
            activeEvent = null
            dragOffsetPx = 0f
            onDismissed()
        }
    }

    val animatedOffsetPx: Float by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "inAppBannerDrag",
    )
    val dismissThresholdPx: Float = with(LocalDensity.current) { 36.dp.toPx() }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = activeEvent != null,
            enter =
                slideInVertically(
                    animationSpec =
                        spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                ) { fullHeight -> -fullHeight - 48 } +
                    fadeIn(animationSpec = tween(durationMillis = 220)) +
                    scaleIn(initialScale = 0.95f, animationSpec = tween(durationMillis = 220)),
            exit =
                slideOutVertically(
                    animationSpec = tween(durationMillis = 200),
                ) { fullHeight -> -fullHeight - 36 } +
                    fadeOut(animationSpec = tween(durationMillis = 160)),
        ) {
            val event: InAppAlertBannerEvent = activeEvent ?: return@AnimatedVisibility
            val accentColor: Color =
                when (event.importance) {
                    AlertImportance.High -> MaiColor.danger
                    AlertImportance.Default -> MaiColor.accent
                    AlertImportance.Low -> MaiColor.info
                }
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .offset { IntOffset(x = 0, y = animatedOffsetPx.roundToInt()) }
                        .shadow(elevation = 8.dp, shape = MaiShape.card)
                        .clip(MaiShape.card)
                        .background(MaiColor.surface)
                        .border(1.dp, MaiColor.border, MaiShape.card)
                        .pointerInput(event.id) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetPx <= -dismissThresholdPx) {
                                        activeEvent = null
                                        dragOffsetPx = 0f
                                        onDismissed()
                                    } else {
                                        dragOffsetPx = 0f
                                    }
                                },
                                onDragCancel = { dragOffsetPx = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    val next = dragOffsetPx + dragAmount
                                    dragOffsetPx = next.coerceIn(-dismissThresholdPx * 2.5f, 16f)
                                },
                            )
                        }.clickable {
                            val current = event
                            activeEvent = null
                            dragOffsetPx = 0f
                            onOpenAlert(current)
                        },
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.card, vertical = MaiSpacing.listItem),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(MaiShape.pill)
                                .background(accentColor),
                    )
                    MaiIcon(
                        ref = MaiIcons.Action.notifications,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiText(
                            text = event.title,
                            role = MaiTextRole.Subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (event.body.isNotBlank()) {
                            MaiText(
                                text = event.body,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    event.actionLabel?.takeIf(String::isNotBlank)?.let { label ->
                        MaiButton(
                            text = label,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            onClick = {
                                val current = event
                                activeEvent = null
                                dragOffsetPx = 0f
                                onOpenAlert(current)
                            },
                        )
                    }
                    MaiIconButton(
                        icon = MaiIcons.Navigation.close,
                        contentDescription = stringResource(R.string.in_app_banner_dismiss),
                        size = MaiButtonSize.Small,
                        style = MaiButtonStyle.Text,
                        onClick = {
                            activeEvent = null
                            dragOffsetPx = 0f
                            onDismissed()
                        },
                    )
                }
            }
        }
    }
}

private const val BANNER_AUTO_DISMISS_MILLIS: Long = 4_500L
private const val BANNER_ACTION_AUTO_DISMISS_MILLIS: Long = 6_000L
