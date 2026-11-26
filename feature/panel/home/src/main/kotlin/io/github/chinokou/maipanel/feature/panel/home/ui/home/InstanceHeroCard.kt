package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulse
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulseStatus
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * 首页实例卡（docs/ARCHITECTURE.md §10.2）：
 * 顶部呈现当前实例名、Core 版本与兼容结论，下方以两行紧凑遥测分别展示 HTTP 健康探测脉冲与
 * WebSocket 双向连接状态；点击整卡打开实例切换，点击重连键帽触发立即重连。
 */
@Composable
internal fun InstanceCard(
    state: HomeUiState,
    onOpenSwitcher: () -> Unit,
    onReconnectRealtime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val version: String = versionText(state.runtime)
    val support: String? = supportText(version)
    val metaSeparator: String = stringResource(R.string.home_meta_separator)
    val versionLabel: String = stringResource(R.string.home_instance_version, version)
    val subtitleText: String =
        if (support == null) {
            versionLabel
        } else {
            "$versionLabel$metaSeparator$support"
        }
    val accentColor: Color = instanceBadgeTint(state.pulse, state.realtimeStatus)
    val badgeTone: MaiIconBadgeTone = instanceBadgeTone(state.pulse, state.realtimeStatus)

    MaiCard(
        onClick = onOpenSwitcher,
        accentColor = accentColor,
        contentSpacing = MaiSpacing.field,
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.INSTANCE_ROW),
    ) {
        InstanceIdentityHeader(
            instanceName = state.instanceName,
            subtitle = subtitleText,
            compatibility = state.compatibility,
            badgeTone = badgeTone,
        )

        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            shape = MaiShape.field,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        ) {
            ChannelTelemetryGrid(
                pulse = state.pulse,
                realtimeStatus = state.realtimeStatus,
                reconnectAttempt = state.realtimeReconnectAttempt,
                lastInboundEpochMillis = state.realtimeLastInboundEpochMillis,
                onReconnect = onReconnectRealtime,
            )
        }
    }
}

@Composable
private fun InstanceIdentityHeader(
    instanceName: String,
    subtitle: String,
    compatibility: HomeCompatibility,
    badgeTone: MaiIconBadgeTone,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiIconBadge(
            icon = MaiIcons.Domain.server,
            size = MaiIconBadgeSize.Medium,
            tone = badgeTone,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MaiText(
                text = instanceName,
                role = MaiTextRole.Subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MaiText(
                text = subtitle,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            val status: MaiStatus = compatibilityStatus(compatibility)
            MaiTag(
                text = stringResource(compatibilityTextRes(compatibility)),
                tone =
                    when (status) {
                        MaiStatus.Neutral -> MaiTagTone.Neutral
                        else -> MaiTagTone.Status(status)
                    },
            )
            MaiIcon(
                ref = MaiIcons.Navigation.forward,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(SWITCH_CHEVRON_DP.dp),
            )
        }
    }
}

/**
 * 双通道紧凑遥测栅格：保持 HTTP 与 WebSocket 两条动态轨道起止宽度一致，右侧状态贴边排布。
 */
@Composable
private fun ChannelTelemetryGrid(
    pulse: InstancePulse,
    realtimeStatus: HomeRealtimeStatus,
    reconnectAttempt: Int,
    lastInboundEpochMillis: Long?,
    onReconnect: () -> Unit,
) {
    val latencyText: String = pulseText(pulse)
    val httpReadoutTone: MaiTextTone =
        when (pulse.status) {
            InstancePulseStatus.Reachable -> MaiTextTone.Content
            InstancePulseStatus.Unreachable -> MaiTextTone.DangerText
            InstancePulseStatus.WrongService -> MaiTextTone.WarningText
            InstancePulseStatus.Unknown -> MaiTextTone.Secondary
        }

    val wsBadgeTone: MaiTextTone =
        when (realtimeStatus) {
            HomeRealtimeStatus.Connected -> MaiTextTone.SuccessText
            HomeRealtimeStatus.Connecting, HomeRealtimeStatus.Reconnecting -> MaiTextTone.WarningText
            HomeRealtimeStatus.Unauthorized -> MaiTextTone.DangerText
            HomeRealtimeStatus.Paused, HomeRealtimeStatus.Idle -> MaiTextTone.Secondary
        }
    val showReconnect: Boolean =
        realtimeStatus == HomeRealtimeStatus.Reconnecting ||
            realtimeStatus == HomeRealtimeStatus.Paused ||
            realtimeStatus == HomeRealtimeStatus.Idle

    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            MaiText(
                text = stringResource(R.string.home_instance_http_title),
                role = MaiTextRole.Label,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
            )
            HttpPulseTrack(
                pulse = pulse,
                modifier = Modifier.testTag(HomeTestTags.INSTANCE_PULSE_DOT),
            )
            MaiText(
                text = latencyText,
                role =
                    if (pulse.status == InstancePulseStatus.Reachable && pulse.latencyMillis != null) {
                        MaiTextRole.Code
                    } else {
                        MaiTextRole.Caption
                    },
                tone = httpReadoutTone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            MaiText(
                text = stringResource(R.string.home_instance_ws_title),
                role = MaiTextRole.Label,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
            )
            WebSocketBidirectionalTrack(
                status = realtimeStatus,
                lastInboundEpochMillis = lastInboundEpochMillis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TELEMETRY_BADGE_GAP_DP.dp),
            ) {
                MaiText(
                    text = wsBadgeText(status = realtimeStatus, reconnectAttempt = reconnectAttempt),
                    role = MaiTextRole.Caption,
                    tone = wsBadgeTone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showReconnect) {
                    WsReconnectKeycap(onClick = onReconnect)
                }
            }
        },
    ) { measurables, constraints ->
        val colGapPx: Int = TELEMETRY_COL_GAP_DP.dp.roundToPx()
        val rowGapPx: Int = TELEMETRY_ROW_GAP_DP.dp.roundToPx()
        val minTrackPx: Int = TELEMETRY_MIN_TRACK_DP.dp.roundToPx()
        val looseConstraints: Constraints = constraints.copy(minWidth = 0, minHeight = 0)

        val httpLabel: Placeable = measurables[0].measure(looseConstraints)
        val wsLabel: Placeable = measurables[3].measure(looseConstraints)
        val leftColWidth: Int = max(httpLabel.width, wsLabel.width)

        val maxRightWidth: Int =
            if (constraints.hasBoundedWidth) {
                (constraints.maxWidth - leftColWidth - 2 * colGapPx - minTrackPx).coerceAtLeast(0)
            } else {
                Constraints.Infinity
            }
        val rightConstraints: Constraints = looseConstraints.copy(maxWidth = maxRightWidth)
        val httpStatus: Placeable = measurables[2].measure(rightConstraints)
        val wsStatus: Placeable = measurables[5].measure(rightConstraints)
        val rightColWidth: Int = max(httpStatus.width, wsStatus.width)

        val totalWidth: Int =
            if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                leftColWidth + 2 * colGapPx + minTrackPx + rightColWidth
            }
        val trackWidth: Int = (totalWidth - leftColWidth - rightColWidth - 2 * colGapPx).coerceAtLeast(0)
        val trackConstraints: Constraints =
            Constraints(
                minWidth = trackWidth,
                maxWidth = trackWidth,
                minHeight = 0,
                maxHeight = constraints.maxHeight,
            )
        val httpTrack: Placeable = measurables[1].measure(trackConstraints)
        val wsTrack: Placeable = measurables[4].measure(trackConstraints)

        val row1Height: Int = maxOf(httpLabel.height, httpTrack.height, httpStatus.height)
        val row2Height: Int = maxOf(wsLabel.height, wsTrack.height, wsStatus.height)
        val totalHeight: Int = row1Height + rowGapPx + row2Height
        val trackX: Int = leftColWidth + colGapPx
        val row2Top: Int = row1Height + rowGapPx

        layout(width = totalWidth, height = totalHeight) {
            httpLabel.placeRelative(0, (row1Height - httpLabel.height) / 2)
            httpTrack.placeRelative(trackX, (row1Height - httpTrack.height) / 2)
            httpStatus.placeRelative(totalWidth - httpStatus.width, (row1Height - httpStatus.height) / 2)

            wsLabel.placeRelative(0, row2Top + (row2Height - wsLabel.height) / 2)
            wsTrack.placeRelative(trackX, row2Top + (row2Height - wsTrack.height) / 2)
            wsStatus.placeRelative(totalWidth - wsStatus.width, row2Top + (row2Height - wsStatus.height) / 2)
        }
    }
}

@Composable
private fun WsReconnectKeycap(onClick: () -> Unit) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(MaiColor.keycap)
                .border(width = lineWidth, color = MaiColor.border, shape = MaiShape.pill)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag(HomeTestTags.INSTANCE_WS_RECONNECT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        MaiIcon(
            ref = MaiIcons.Action.refresh,
            contentDescription = null,
            tint = MaiColor.accentText,
            modifier = Modifier.size(RECONNECT_ICON_DP.dp),
        )
        MaiText(
            text = stringResource(R.string.home_instance_ws_reconnect),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.AccentText,
            maxLines = 1,
        )
    }
}

/**
 * HTTP 健康探测轨迹线：可达时按周期在起点闪烁并向右发射一次衰减脉冲波峰，探测中柔和往返扫描，
 * 不可达或身份不符时在左侧显示静止告警标记。
 */
@Composable
private fun HttpPulseTrack(
    pulse: InstancePulse,
    modifier: Modifier = Modifier,
) {
    val railColor: Color = MaiColor.divider
    val statusColor: Color = pulseColor(pulse)

    Box(
        modifier = modifier.height(TRACK_ROW_HEIGHT_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        val railModifier: Modifier =
            Modifier
                .fillMaxWidth()
                .height(TRACK_RAIL_HEIGHT_DP.dp)
                .clip(MaiShape.pill)

        when (pulse.status) {
            InstancePulseStatus.Reachable -> {
                val transition = rememberInfiniteTransition(label = "http-pulse-track")
                val cycle: Float by
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec =
                            infiniteRepeatable(
                                animation = tween(durationMillis = HTTP_PULSE_CYCLE_MILLIS, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart,
                            ),
                        label = "http-pulse-cycle",
                    )
                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    drawRect(color = statusColor.copy(alpha = HTTP_REST_TINT_ALPHA))

                    if (cycle <= HTTP_ACTIVE_FRACTION) {
                        val beat: Float = cycle / HTTP_ACTIVE_FRACTION
                        if (beat <= HTTP_ORIGIN_FLARE_END) {
                            val flareRatio: Float = beat / HTTP_ORIGIN_FLARE_END
                            val flareAlpha: Float = sin(flareRatio * PI.toFloat()) * HTTP_ORIGIN_FLARE_ALPHA
                            val flareWidth: Float = (size.width * 0.24f).coerceAtLeast(1f)
                            drawRect(
                                brush =
                                    Brush.horizontalGradient(
                                        colors = listOf(statusColor.copy(alpha = flareAlpha), Color.Transparent),
                                        startX = 0f,
                                        endX = flareWidth,
                                    ),
                                size = Size(flareWidth, size.height),
                            )
                        }

                        val eased: Float = FastOutSlowInEasing.transform(beat)
                        val fadeIn: Float = (beat / 0.14f).coerceIn(0f, 1f)
                        val fadeOut: Float = ((1f - beat) / 0.28f).coerceIn(0f, 1f)
                        val bandAlpha: Float = fadeIn * fadeOut
                        val bandWidth: Float = max(size.width * HTTP_BAND_FRACTION, MIN_BAND_WIDTH_DP.dp.toPx())
                        val left: Float = -bandWidth * 0.35f + (size.width + bandWidth * 0.35f) * eased
                        if (bandAlpha > 0.01f && bandWidth > 1f) {
                            drawRect(
                                brush =
                                    Brush.horizontalGradient(
                                        colorStops =
                                            arrayOf(
                                                0.0f to Color.Transparent,
                                                0.45f to statusColor.copy(alpha = 0.42f * bandAlpha),
                                                0.80f to statusColor.copy(alpha = 0.96f * bandAlpha),
                                                1.0f to Color.Transparent,
                                            ),
                                        startX = left,
                                        endX = left + bandWidth,
                                    ),
                                topLeft = Offset(left, 0f),
                                size = Size(bandWidth, size.height),
                            )
                        }
                    }
                }
            }

            InstancePulseStatus.Unknown -> {
                val transition = rememberInfiniteTransition(label = "http-probe-scan")
                val scan: Float by
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec =
                            infiniteRepeatable(
                                animation = tween(durationMillis = PROBE_SCAN_MILLIS, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                        label = "http-scan-progress",
                    )
                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    val bandWidth: Float = max(size.width * 0.28f, MIN_BAND_WIDTH_DP.dp.toPx()).coerceAtMost(size.width)
                    val left: Float = (size.width - bandWidth) * scan
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.50f to statusColor.copy(alpha = 0.72f),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = left,
                                endX = left + bandWidth,
                            ),
                        topLeft = Offset(left, 0f),
                        size = Size(bandWidth, size.height),
                    )
                }
            }

            InstancePulseStatus.Unreachable, InstancePulseStatus.WrongService -> {
                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    val markerWidth: Float = size.width * 0.28f
                    drawRoundRect(
                        color = statusColor.copy(alpha = 0.80f),
                        size = Size(markerWidth, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                }
            }
        }
    }
}

/**
 * WebSocket 长连接轨迹线：已连接时整条轨道常亮并有两道光束沿相反方向连续循环穿行，收到实时消息时
 * 伴随轻微亮度上浮；握手或重连时柔和往返扫描；断开与未授权状态下静止显示。
 */
@Composable
private fun WebSocketBidirectionalTrack(
    status: HomeRealtimeStatus,
    lastInboundEpochMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val railColor: Color = MaiColor.divider
    val statusColor: Color = realtimeTrackColor(status)
    val outboundColor: Color = MaiColor.accent

    Box(
        modifier = modifier.height(TRACK_ROW_HEIGHT_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        val railModifier: Modifier =
            Modifier
                .fillMaxWidth()
                .height(TRACK_RAIL_HEIGHT_DP.dp)
                .clip(MaiShape.pill)

        when (status) {
            HomeRealtimeStatus.Connected -> {
                var hasSeenInitialInbound: Boolean by remember { mutableStateOf(false) }
                val inboundBoost: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) }
                LaunchedEffect(lastInboundEpochMillis) {
                    if (lastInboundEpochMillis == null) return@LaunchedEffect
                    if (!hasSeenInitialInbound) {
                        hasSeenInitialInbound = true
                        return@LaunchedEffect
                    }
                    inboundBoost.snapTo(1f)
                    inboundBoost.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = INBOUND_FLASH_MILLIS, easing = FastOutSlowInEasing),
                    )
                }

                val transition = rememberInfiniteTransition(label = "ws-bidirectional-flow")
                val flow: Float by
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec =
                            infiniteRepeatable(
                                animation = tween(durationMillis = WS_FLOW_CYCLE_MILLIS, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart,
                            ),
                        label = "ws-flow-progress",
                    )

                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    val boost: Float = inboundBoost.value
                    drawRect(color = statusColor.copy(alpha = WS_CONNECTED_RAIL_ALPHA + 0.22f * boost))

                    val bandWidth: Float = max(size.width * WS_BAND_FRACTION, MIN_BAND_WIDTH_DP.dp.toPx())
                    val travelSpan: Float = size.width + bandWidth

                    // 去程光束（左 -> 右）
                    val leftOut: Float = -bandWidth + travelSpan * flow
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.55f to outboundColor.copy(alpha = 0.78f),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = leftOut,
                                endX = leftOut + bandWidth,
                            ),
                        topLeft = Offset(leftOut, 0f),
                        size = Size(bandWidth, size.height),
                    )

                    // 返程光束（右 -> 左），错开半个周期实现双向持续循环
                    val inboundPhase: Float = (flow + 0.5f) % 1f
                    val leftIn: Float = size.width - travelSpan * inboundPhase
                    val inboundAlpha: Float = (0.86f + 0.14f * boost).coerceAtMost(1f)
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.45f to statusColor.copy(alpha = inboundAlpha),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = leftIn,
                                endX = leftIn + bandWidth,
                            ),
                        topLeft = Offset(leftIn, 0f),
                        size = Size(bandWidth, size.height),
                    )
                }
            }

            HomeRealtimeStatus.Connecting, HomeRealtimeStatus.Reconnecting -> {
                val transition = rememberInfiniteTransition(label = "ws-handshake-scan")
                val scan: Float by
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec =
                            infiniteRepeatable(
                                animation = tween(durationMillis = WS_HANDSHAKE_MILLIS, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                        label = "ws-scan-progress",
                    )
                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    val bandWidth: Float = max(size.width * 0.30f, MIN_BAND_WIDTH_DP.dp.toPx()).coerceAtMost(size.width)
                    val left: Float = (size.width - bandWidth) * scan
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.50f to statusColor.copy(alpha = 0.85f),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = left,
                                endX = left + bandWidth,
                            ),
                        topLeft = Offset(left, 0f),
                        size = Size(bandWidth, size.height),
                    )
                }
            }

            HomeRealtimeStatus.Unauthorized, HomeRealtimeStatus.Paused, HomeRealtimeStatus.Idle -> {
                Canvas(modifier = railModifier) {
                    drawRect(color = railColor)
                    if (size.width <= 0f) return@Canvas
                    val markerWidth: Float = size.width * 0.28f
                    val markerLeft: Float = (size.width - markerWidth) / 2f
                    val alpha: Float = if (status == HomeRealtimeStatus.Unauthorized) 0.72f else 0.55f
                    drawRoundRect(
                        color = statusColor.copy(alpha = alpha),
                        topLeft = Offset(markerLeft, 0f),
                        size = Size(markerWidth, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                }
            }
        }
    }
}

@Composable
private fun instanceBadgeTint(
    pulse: InstancePulse,
    realtimeStatus: HomeRealtimeStatus,
): Color =
    when {
        pulse.status == InstancePulseStatus.Unreachable ||
            realtimeStatus == HomeRealtimeStatus.Unauthorized -> MaiColor.danger

        pulse.status == InstancePulseStatus.WrongService ||
            realtimeStatus == HomeRealtimeStatus.Reconnecting -> MaiColor.warning

        pulse.status == InstancePulseStatus.Reachable &&
            realtimeStatus == HomeRealtimeStatus.Connected -> MaiColor.success

        else -> MaiColor.accent
    }

private fun instanceBadgeTone(
    pulse: InstancePulse,
    realtimeStatus: HomeRealtimeStatus,
): MaiIconBadgeTone =
    when {
        pulse.status == InstancePulseStatus.Unreachable ||
            realtimeStatus == HomeRealtimeStatus.Unauthorized -> MaiIconBadgeTone.Status(MaiStatus.Danger)

        pulse.status == InstancePulseStatus.WrongService ||
            realtimeStatus == HomeRealtimeStatus.Reconnecting -> MaiIconBadgeTone.Status(MaiStatus.Warning)

        pulse.status == InstancePulseStatus.Reachable &&
            realtimeStatus == HomeRealtimeStatus.Connected -> MaiIconBadgeTone.Status(MaiStatus.Success)

        else -> MaiIconBadgeTone.Accent
    }

@Composable
private fun pulseColor(pulse: InstancePulse): Color =
    when (pulse.status) {
        InstancePulseStatus.Reachable -> MaiColor.success
        InstancePulseStatus.Unreachable -> MaiColor.danger
        InstancePulseStatus.WrongService -> MaiColor.warning
        InstancePulseStatus.Unknown -> MaiColor.contentDisabled
    }

@Composable
private fun realtimeTrackColor(status: HomeRealtimeStatus): Color =
    when (status) {
        HomeRealtimeStatus.Connected -> MaiColor.success
        HomeRealtimeStatus.Connecting, HomeRealtimeStatus.Reconnecting -> MaiColor.warning
        HomeRealtimeStatus.Unauthorized -> MaiColor.danger
        HomeRealtimeStatus.Paused, HomeRealtimeStatus.Idle -> MaiColor.contentDisabled
    }

@Composable
private fun pulseText(pulse: InstancePulse): String =
    when (pulse.status) {
        InstancePulseStatus.Reachable -> {
            val latency: Long? = pulse.latencyMillis
            if (latency == null) {
                stringResource(R.string.home_instance_pulse_checking)
            } else {
                stringResource(R.string.home_instance_latency, latency)
            }
        }

        InstancePulseStatus.Unknown -> {
            stringResource(R.string.home_instance_pulse_checking)
        }

        InstancePulseStatus.Unreachable -> {
            stringResource(R.string.home_instance_pulse_unreachable)
        }

        InstancePulseStatus.WrongService -> {
            stringResource(R.string.home_instance_pulse_wrong_service)
        }
    }

@Composable
private fun wsBadgeText(
    status: HomeRealtimeStatus,
    reconnectAttempt: Int,
): String =
    when (status) {
        HomeRealtimeStatus.Connected -> stringResource(R.string.home_instance_ws_badge_connected)
        HomeRealtimeStatus.Connecting -> stringResource(R.string.home_instance_ws_badge_connecting)
        HomeRealtimeStatus.Reconnecting -> stringResource(R.string.home_instance_ws_badge_reconnecting, reconnectAttempt.coerceAtLeast(1))
        HomeRealtimeStatus.Paused -> stringResource(R.string.home_instance_ws_badge_paused)
        HomeRealtimeStatus.Unauthorized -> stringResource(R.string.home_instance_ws_badge_unauthorized)
        HomeRealtimeStatus.Idle -> stringResource(R.string.home_instance_ws_badge_idle)
    }

/** 支持范围；与当前版本完全相同时不再重复一行。 */
@Composable
private fun supportText(version: String): String? {
    val minimum: String = CoreCompatibility.MIN_SUPPORTED.toString()
    val maximum: String = CoreCompatibility.MAX_SUPPORTED.toString()
    if (minimum == maximum && version == maximum) {
        return null
    }
    return if (minimum == maximum) {
        stringResource(R.string.home_instance_support_single, minimum)
    } else {
        stringResource(R.string.home_instance_support_range, minimum, maximum)
    }
}

/** 共享运行信息里的 Core 版本显示文字；读取中与失败分别给出可识别的状态。 */
@Composable
private fun versionText(runtime: ContentState<HomeRuntime>): String =
    when (runtime) {
        is ContentState.Content -> runtime.value.status.version
        ContentState.Loading -> stringResource(R.string.home_version_loading)
        ContentState.Empty, is ContentState.Failed -> stringResource(R.string.home_version_failed)
    }

/** 兼容结论的状态样式。 */
private fun compatibilityStatus(compatibility: HomeCompatibility): MaiStatus =
    when (compatibility) {
        HomeCompatibility.Supported -> MaiStatus.Success
        HomeCompatibility.Unverified -> MaiStatus.Warning
        HomeCompatibility.Unknown -> MaiStatus.Neutral
    }

private const val SWITCH_CHEVRON_DP: Int = 16
private const val TELEMETRY_COL_GAP_DP: Int = 10
private const val TELEMETRY_ROW_GAP_DP: Int = 8
private const val TELEMETRY_BADGE_GAP_DP: Int = 6
private const val TELEMETRY_MIN_TRACK_DP: Int = 36
private const val TRACK_ROW_HEIGHT_DP: Int = 14
private const val TRACK_RAIL_HEIGHT_DP: Float = 3.5f
private const val RECONNECT_ICON_DP: Int = 11
private const val HTTP_PULSE_CYCLE_MILLIS: Int = 1_900
private const val HTTP_ACTIVE_FRACTION: Float = 0.62f
private const val HTTP_ORIGIN_FLARE_END: Float = 0.42f
private const val HTTP_ORIGIN_FLARE_ALPHA: Float = 0.60f
private const val HTTP_REST_TINT_ALPHA: Float = 0.14f
private const val HTTP_BAND_FRACTION: Float = 0.36f
private const val PROBE_SCAN_MILLIS: Int = 1_200
private const val WS_FLOW_CYCLE_MILLIS: Int = 2_200
private const val WS_HANDSHAKE_MILLIS: Int = 1_150
private const val INBOUND_FLASH_MILLIS: Int = 420
private const val WS_CONNECTED_RAIL_ALPHA: Float = 0.22f
private const val WS_BAND_FRACTION: Float = 0.38f
private const val MIN_BAND_WIDTH_DP: Float = 18f
