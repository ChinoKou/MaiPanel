package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiOrbitHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.feature.panel.connection.R

/**
 * 新建连接（地址直连）检测到非本地明文 HTTP 时的单行轻量切换提示，附带可点击的隧道桥接文字链接。
 */
@Composable
internal fun HttpDirectSwitchToBridgeHint(
    onSwitchToBridge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefix: String = stringResource(R.string.connection_login_http_bridge_hint_prefix)
    val linkText: String = stringResource(R.string.connection_login_http_bridge_switch)
    val linkColor: Color = MaiColor.infoText
    val annotated =
        buildAnnotatedString {
            append(prefix)
            withLink(
                LinkAnnotation.Clickable(
                    tag = "switch_bridge",
                    styles =
                        TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        ),
                    linkInteractionListener = { onSwitchToBridge() },
                ),
            ) {
                append(linkText)
            }
        }
    MaiText(
        text = annotated,
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
        modifier = modifier.padding(start = MaiSpacing.card),
    )
}

/**
 * 隧道桥接顶部的简洁说明：介绍用途与使用方式，并以可点击蓝链直接指向 MaiPanel-Bridge 插件仓库。
 */
@Composable
internal fun BridgeIntroCard(modifier: Modifier = Modifier) {
    val linkOpener: LinkOpener = LocalLinkOpener.current
    val repoUrl: String = stringResource(R.string.connection_bridge_plugin_repo_url)
    val pluginName: String = stringResource(R.string.connection_bridge_plugin_name)
    val pluginPrefix: String = stringResource(R.string.connection_bridge_intro_plugin_prefix)
    val pluginSuffix: String = stringResource(R.string.connection_bridge_intro_plugin_suffix)
    val linkColor: Color = MaiColor.infoText
    val pluginLine =
        buildAnnotatedString {
            append(pluginPrefix.trimEnd())
            append(' ')
            withLink(
                LinkAnnotation.Clickable(
                    tag = "bridge_plugin_repo",
                    styles =
                        TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        ),
                    linkInteractionListener = { linkOpener.open(repoUrl) },
                ),
            ) {
                append(pluginName)
            }
            append(' ')
            append(pluginSuffix.trimStart())
        }
    MaiRecessedCard(
        modifier = modifier,
        contentPadding = PaddingValues(MaiSpacing.listItem),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MaiText(
                text = stringResource(R.string.connection_bridge_intro_summary),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Content,
            )
            MaiText(
                text = pluginLine,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

/**
 * 隧道桥接阶段 1 与阶段 2 的合并一体化配对状态卡片。
 *
 * 视觉结构与插件端配对状态卡呼应：上半区呈现本机设备、中央脉冲密钥徽章与双向流动通道、MaiBot 宿主机；
 * 下半区展示实时步骤打勾与加载状态，卡片外缘附带环绕扫光边框。
 */
@Composable
internal fun BridgePairingVisualCard(
    step: BridgePairingStepUi?,
    awaitingLogin: Boolean,
    hostName: String?,
    certFingerprintShort: String?,
    deviceId: String?,
    modifier: Modifier = Modifier,
) {
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    val isActiveFlow: Boolean = step != null || awaitingLogin
    val deviceLabel: String =
        Build.MODEL
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: stringResource(R.string.connection_bridge_visual_phone)
    val hostLabel: String = hostName?.takeIf(String::isNotBlank) ?: stringResource(R.string.connection_bridge_visual_host)

    val completedSteps: Int =
        when {
            awaitingLogin && step == null -> 3
            step == BridgePairingStepUi.GeneratingKey -> 0
            step == BridgePairingStepUi.StartingTunnel -> 1
            step == BridgePairingStepUi.Handshaking -> 2
            step == BridgePairingStepUi.VerifyingLogin -> 3
            step == BridgePairingStepUi.Completed -> 4
            else -> 0
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .maiOrbitHighlightBorder(
                    active = isActiveFlow,
                    shape = MaiShape.field,
                    accentColor = if (awaitingLogin && step == null) MaiColor.success else MaiColor.accent,
                ),
    ) {
        // 上半区：本机设备 ↔ 脉冲密钥与双轨流动数据包 ↔ MaiBot 宿主机
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.field),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            PairingEndpointColumn(
                icon = MaiIcons.Domain.connection,
                iconBg = MaiColor.success.copy(alpha = 0.14f),
                iconTint = MaiColor.success,
                title = deviceLabel,
                subtitle = deviceId?.takeIf(String::isNotBlank) ?: stringResource(R.string.connection_bridge_visual_key_ready),
                modifier = Modifier.weight(1f),
            )

            PairingLinkBridgeIndicator(
                active = isActiveFlow,
                reduceMotion = reduceMotion,
                completed = awaitingLogin && step == null,
                modifier = Modifier.width(72.dp),
            )

            PairingEndpointColumn(
                icon = MaiIcons.Domain.server,
                iconBg = MaiColor.accent.copy(alpha = 0.14f),
                iconTint = MaiColor.accent,
                title = hostLabel,
                subtitle =
                    certFingerprintShort?.takeIf(String::isNotBlank)
                        ?: stringResource(R.string.connection_bridge_visual_channel_ready),
                modifier = Modifier.weight(1f),
            )
        }

        MaiDivider()

        // 下半区：实时步骤打勾与进行中指示
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PairingChecklistRow(
                label = stringResource(R.string.connection_bridge_stage_key),
                state = stepStateAt(index = 0, completedSteps = completedSteps, active = step != null),
                reduceMotion = reduceMotion,
            )
            PairingChecklistRow(
                label = stringResource(R.string.connection_bridge_stage_tunnel),
                state = stepStateAt(index = 1, completedSteps = completedSteps, active = step != null),
                reduceMotion = reduceMotion,
            )
            PairingChecklistRow(
                label = stringResource(R.string.connection_bridge_stage_exchange),
                state = stepStateAt(index = 2, completedSteps = completedSteps, active = step != null),
                reduceMotion = reduceMotion,
            )
            if (awaitingLogin || step == BridgePairingStepUi.VerifyingLogin || step == BridgePairingStepUi.Completed) {
                PairingChecklistRow(
                    label =
                        if (step == BridgePairingStepUi.VerifyingLogin) {
                            stringResource(R.string.connection_bridge_stage_verifying)
                        } else {
                            stringResource(R.string.connection_bridge_stage_awaiting_login)
                        },
                    state =
                        when {
                            step == BridgePairingStepUi.Completed -> StepCheckState.Done
                            else -> StepCheckState.Active
                        },
                    reduceMotion = reduceMotion,
                )
            }
        }
    }
}

@Composable
private fun PairingEndpointColumn(
    icon: io.github.chinokou.maipanel.core.common.icon.MaiIconRef,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        MaiText(
            text = title,
            role = MaiTextRole.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        MaiText(
            text = subtitle,
            role = MaiTextRole.Code,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PairingLinkBridgeIndicator(
    active: Boolean,
    reduceMotion: Boolean,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    val badgeScale: Float
    val packetFwd: Float
    val packetRev: Float
    if (active && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "bridgePairingFlow")
        val animatedScale: Float by
            transition.animateFloat(
                initialValue = 1.0f,
                targetValue = 1.09f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "bridgeKeyPulse",
            )
        val fwd: Float by
            transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.05f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1250, easing = LinearEasing),
                    ),
                label = "bridgePacketFwd",
            )
        val rev: Float by
            transition.animateFloat(
                initialValue = 1.05f,
                targetValue = -0.35f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1450, easing = LinearEasing),
                    ),
                label = "bridgePacketRev",
            )
        badgeScale = animatedScale
        packetFwd = fwd
        packetRev = rev
    } else {
        badgeScale = 1f
        packetFwd = 0.35f
        packetRev = 0.35f
    }

    val badgeColor: Color = if (completed) MaiColor.success else MaiColor.accent
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(30.dp)
                    .graphicsLayer {
                        scaleX = badgeScale
                        scaleY = badgeScale
                    }.clip(CircleShape)
                    .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = if (completed) MaiIcons.Status.success else MaiIcons.Domain.lock,
                contentDescription = null,
                tint = MaiColor.surface,
                modifier = Modifier.size(14.dp),
            )
        }
        FlowPacketTrack(progress = packetFwd, color = MaiColor.accent)
        FlowPacketTrack(progress = packetRev, color = MaiColor.success)
    }
}

@Composable
private fun FlowPacketTrack(
    progress: Float,
    color: Color,
) {
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(MaiShape.pill)
                .background(MaiColor.surface),
    ) {
        val pillWidth: Dp = maxWidth * 0.36f
        val offsetX: Dp = maxWidth * progress
        Box(
            modifier =
                Modifier
                    .offset(x = offsetX)
                    .width(pillWidth)
                    .fillMaxHeight()
                    .clip(MaiShape.pill)
                    .background(color),
        )
    }
}

private enum class StepCheckState { Pending, Active, Done }

private fun stepStateAt(
    index: Int,
    completedSteps: Int,
    active: Boolean,
): StepCheckState =
    when {
        index < completedSteps -> StepCheckState.Done
        index == completedSteps && active -> StepCheckState.Active
        else -> StepCheckState.Pending
    }

@Composable
private fun PairingChecklistRow(
    label: String,
    state: StepCheckState,
    reduceMotion: Boolean,
) {
    val spinDegrees: Float =
        if (state == StepCheckState.Active && !reduceMotion) {
            val transition = rememberInfiniteTransition(label = "pairingStepSpin")
            val angle: Float by
                transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
                    label = "pairingStepSpinAngle",
                )
            angle
        } else {
            0f
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        when (state) {
            StepCheckState.Done -> {
                Box(
                    modifier =
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaiColor.success),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiIcon(
                        ref = MaiIcons.Status.success,
                        contentDescription = null,
                        tint = MaiColor.surface,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            StepCheckState.Active -> {
                Box(
                    modifier =
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaiColor.accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiIcon(
                        ref = MaiIcons.Status.loading,
                        contentDescription = null,
                        tint = MaiColor.accent,
                        modifier =
                            Modifier
                                .size(12.dp)
                                .graphicsLayer { rotationZ = spinDegrees },
                    )
                }
            }

            StepCheckState.Pending -> {
                Box(
                    modifier =
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, MaiColor.border, CircleShape),
                )
            }
        }
        MaiText(
            text = label,
            tone =
                when (state) {
                    StepCheckState.Done -> MaiTextTone.Content
                    StepCheckState.Active -> MaiTextTone.AccentText
                    StepCheckState.Pending -> MaiTextTone.Secondary
                },
            role = MaiTextRole.Caption,
        )
    }
}
