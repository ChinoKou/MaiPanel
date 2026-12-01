package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.home.R
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 首页顶栏紧凑 EasyTier 状态胶囊：展示链路类型与往返延迟，点击弹出完整网络状态对话框。
 *
 * 布局宽度刻意收紧以保证在 360dp 窄屏上与「首页」标题、搜索与通知按钮舒适共存。
 */
@Composable
internal fun EasyTierTopBarPill(
    tunnel: HomeBridgeTunnelUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val dotColor: Color = pillStatusColor(tunnel)
    val labelText: String = pillLabelText(tunnel)
    val a11yDesc: String = "${stringResource(R.string.home_easytier_pill_desc)}：$labelText"

    Row(
        modifier =
            modifier
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken)
                .border(width = lineWidth, color = dotColor.copy(alpha = 0.45f), shape = MaiShape.pill)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { contentDescription = a11yDesc }
                .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        MaiStatusLed(
            active = tunnel.routeMode == HomeBridgeRouteMode.P2p || tunnel.routeMode == HomeBridgeRouteMode.Relay,
            activeColor = dotColor,
        )
        MaiText(
            text = labelText,
            role = MaiTextRole.Code,
            tone = pillTextTone(tunnel),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * EasyTier 隧道网络详情弹窗：
 * - 标题行右侧集成与麦麦聊天顶栏同款的双段状态与刷新胶囊，省略底部关闭与刷新按钮；
 * - 正文全展开、无重复字段：顶部核心指标条 + 本机与 MaiBot 实例节点卡 + 全部展开的中转节点清单。
 */
@Composable
internal fun EasyTierNetworkDialog(
    tunnel: HomeBridgeTunnelUi,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.home_easytier_dialog_title),
        onDismiss = onDismiss,
        titleTrailing = {
            EasyTierDialogStatusCapsule(
                tunnel = tunnel,
                onRefresh = onRefresh,
            )
        },
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                tunnel.errorMessage?.takeIf(String::isNotBlank)?.let { errorText ->
                    MaiBanner(
                        title = errorText,
                        status = MaiStatus.Danger,
                    )
                }

                // 区块 1：核心链路指标（延迟、传输协议、丢包率与累计流量，每项仅展示一次）
                LinkMetricsStripCard(tunnel = tunnel)

                // 区块 2：隧道两端节点（本机节点与 MaiBot 实例）
                EndpointsDetailCard(tunnel = tunnel)

                // 区块 3：全部展开的中转节点列表
                if (tunnel.relayNodes.isNotEmpty()) {
                    RelayNodesCard(nodes = tunnel.relayNodes)
                }
            }
        },
        buttons = null,
    )
}

/**
 * 弹窗标题行右侧双段状态刷新胶囊（沿用麦麦聊天 `ChatStatusCapsule` 样式）：
 * 左段展示实时路由状态呼吸灯与文字，竖线分隔右侧带单圈旋转反馈的刷新图标。
 */
@Composable
private fun EasyTierDialogStatusCapsule(
    tunnel: HomeBridgeTunnelUi,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val spinRotation = remember { Animatable(0f) }
    val statusColor: Color = pillStatusColor(tunnel)
    val isActive: Boolean =
        tunnel.routeMode == HomeBridgeRouteMode.P2p || tunnel.routeMode == HomeBridgeRouteMode.Relay
    val borderColor: Color =
        when (tunnel.routeMode) {
            HomeBridgeRouteMode.Error -> MaiColor.danger.copy(alpha = 0.85f)
            HomeBridgeRouteMode.Connecting -> MaiColor.info.copy(alpha = 0.7f)
            else -> MaiColor.border.copy(alpha = 0.45f)
        }
    val containerColor: Color =
        when (tunnel.routeMode) {
            HomeBridgeRouteMode.Error -> MaiColor.danger.copy(alpha = 0.10f)
            else -> MaiColor.surfaceSunken.copy(alpha = 0.55f)
        }

    Row(
        modifier =
            modifier
                .height(32.dp)
                .clip(MaiShape.pill)
                .background(containerColor, MaiShape.pill)
                .border(1.dp, borderColor, MaiShape.pill)
                .padding(start = 9.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            MaiStatusLed(
                active = isActive,
                activeColor = statusColor,
            )
            MaiText(
                text = routeModeBadgeText(tunnel),
                role = MaiTextRole.Caption,
                tone = pillTextTone(tunnel),
                maxLines = 1,
            )
        }

        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(borderColor.copy(alpha = borderColor.alpha * 0.85f)),
        )

        Box(
            modifier =
                Modifier
                    .size(26.dp)
                    .clip(MaiShape.pill)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            onRefresh()
                            scope.launch {
                                spinRotation.snapTo(0f)
                                spinRotation.animateTo(
                                    targetValue = 360f,
                                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                                )
                            }
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = MaiIcons.Action.refresh,
                contentDescription = stringResource(R.string.home_easytier_refresh),
                tint = MaiColor.contentSecondary,
                modifier =
                    Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = spinRotation.value },
            )
        }
    }
}

/** 顶部核心链路指标条：三栏并排展示延迟、传输协议与丢包率，底部按需附带累计收发流量。 */
@Composable
private fun LinkMetricsStripCard(tunnel: HomeBridgeTunnelUi) {
    val protocolText: String =
        tunnel.tunnelProtocol
            ?.substringBefore(',')
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.uppercase(Locale.US)
            ?: "-"
    val lossText: String =
        tunnel.lossRate?.let { loss -> String.format(Locale.US, "%.1f%%", loss * 100f) } ?: "-"
    val lossTone: MaiTextTone =
        when {
            tunnel.lossRate == null -> MaiTextTone.Secondary
            tunnel.lossRate >= 0.05f -> MaiTextTone.DangerText
            tunnel.lossRate > 0.005f -> MaiTextTone.WarningText
            else -> MaiTextTone.Content
        }
    val hasTraffic: Boolean = tunnel.rxBytes > 0L || tunnel.txBytes > 0L

    MaiRecessedCard(contentPadding = PaddingValues(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetricCell(
                    label = stringResource(R.string.home_easytier_field_latency),
                    modifier = Modifier.weight(1f),
                ) {
                    val latency: Long? = tunnel.latencyMillis
                    if (latency != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            LatencySignalBars(latencyMillis = latency)
                            MaiText(
                                text = stringResource(R.string.home_instance_latency, latency),
                                role = MaiTextRole.Code,
                                tone = latencyTextTone(latency),
                                maxLines = 1,
                            )
                        }
                    } else {
                        MaiText(text = "-", role = MaiTextRole.Code, tone = MaiTextTone.Secondary)
                    }
                }

                VerticalMetricDivider()

                MetricCell(
                    label = stringResource(R.string.home_easytier_field_protocol),
                    modifier = Modifier.weight(1f),
                ) {
                    MaiText(
                        text = protocolText,
                        role = MaiTextRole.Code,
                        tone = if (protocolText == "-") MaiTextTone.Secondary else MaiTextTone.InfoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                VerticalMetricDivider()

                MetricCell(
                    label = stringResource(R.string.home_easytier_field_loss),
                    modifier = Modifier.weight(1f),
                ) {
                    MaiText(
                        text = lossText,
                        role = MaiTextRole.Code,
                        tone = lossTone,
                        maxLines = 1,
                    )
                }
            }

            if (hasTraffic) {
                MaiDivider()
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = stringResource(R.string.home_easytier_field_traffic),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiText(
                            text = "↓ ${formatTrafficBytes(tunnel.rxBytes)}",
                            role = MaiTextRole.Code,
                            tone = MaiTextTone.Content,
                            maxLines = 1,
                        )
                        MaiText(
                            text = "↑ ${formatTrafficBytes(tunnel.txBytes)}",
                            role = MaiTextRole.Code,
                            tone = MaiTextTone.Content,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        valueContent()
    }
}

@Composable
private fun VerticalMetricDivider() {
    Box(
        modifier =
            Modifier
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .width(1.dp)
                .background(MaiColor.divider),
    )
}

/** 隧道两端节点信息卡：合并本机节点与 MaiBot 实例，层级清晰且无重复字段。 */
@Composable
private fun EndpointsDetailCard(tunnel: HomeBridgeTunnelUi) {
    val shortVersion: String? = tunnel.localVersion?.takeIf(String::isNotBlank)?.let(::formatShortVersion)
    val remoteName: String? = tunnel.remoteHostname?.takeIf(String::isNotBlank)

    MaiRecessedCard(contentPadding = PaddingValues(MaiSpacing.listItem)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            // 本机节点小节
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = stringResource(R.string.home_easytier_section_local),
                    role = MaiTextRole.Label,
                )
                if (shortVersion != null) {
                    MaiText(
                        text = "EasyTier $shortVersion",
                        role = MaiTextRole.Code,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                    )
                }
            }
            MaiKeyValueRow(
                label = stringResource(R.string.home_easytier_field_ipv4),
                value = tunnel.localVirtualIpv4 ?: "-",
                monospaceValue = true,
            )
            NatTypeRow(
                label = stringResource(R.string.home_easytier_field_udp_nat),
                natType = tunnel.localUdpNatType,
            )
            NatTypeRow(
                label = stringResource(R.string.home_easytier_field_tcp_nat),
                natType = tunnel.localTcpNatType,
            )

            MaiDivider()

            // MaiBot 实例（远端节点）小节
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiText(
                    text = stringResource(R.string.home_easytier_section_remote),
                    role = MaiTextRole.Label,
                )
                if (remoteName != null) {
                    MaiText(
                        text = remoteName,
                        role = MaiTextRole.Code,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            MaiKeyValueRow(
                label = stringResource(R.string.home_easytier_field_ipv4),
                value = tunnel.remoteVirtualIpv4 ?: "-",
                monospaceValue = true,
            )
            if (tunnel.remoteUdpNatType != HomeBridgeNatType.Unknown) {
                NatTypeRow(
                    label = stringResource(R.string.home_easytier_field_nat),
                    natType = tunnel.remoteUdpNatType,
                )
            }
        }
    }
}

/** 全部展开的中转节点清单：主机名完整呈现、延迟与信号柱右侧对齐、协议与流量置于次行。 */
@Composable
private fun RelayNodesCard(nodes: List<HomeBridgeRelayNodeUi>) {
    MaiRecessedCard(contentPadding = PaddingValues(MaiSpacing.listItem)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = stringResource(R.string.home_easytier_section_relays),
                    role = MaiTextRole.Label,
                )
                MaiTag(
                    text = nodes.size.toString(),
                    tone = MaiTagTone.Neutral,
                )
            }
            MaiDivider()
            nodes.forEachIndexed { index, node ->
                RelayNodeRow(node = node)
                if (index < nodes.lastIndex) {
                    MaiDivider()
                }
            }
        }
    }
}

@Composable
private fun NatTypeRow(
    label: String,
    natType: HomeBridgeNatType,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiTag(
            text = natTypeLabel(natType),
            tone = natTypeTagTone(natType),
        )
    }
}

@Composable
private fun RelayNodeRow(node: HomeBridgeRelayNodeUi) {
    val cleanHost: String =
        node.hostname
            .removePrefix("PublicServer_")
            .removePrefix("publicserver_")
            .ifBlank { node.ipv4.orEmpty().ifBlank { "-" } }
    val cleanProtocol: String? =
        node.tunnelProtocol
            ?.substringBefore(',')
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.uppercase(Locale.US)
    val secondaryMeta: String =
        buildList {
            node.ipv4
                ?.takeIf { ip -> ip.isNotBlank() && ip != cleanHost }
                ?.let(::add)
            node.lossRate?.takeIf { it > 0.0005f }?.let { loss ->
                add(stringResource(R.string.home_easytier_loss_suffix, loss * 100f))
            }
            if (node.rxBytes > 0L || node.txBytes > 0L) {
                add(
                    stringResource(
                        R.string.home_easytier_traffic_format,
                        formatTrafficBytes(node.rxBytes),
                        formatTrafficBytes(node.txBytes),
                    ),
                )
            }
        }.joinToString(separator = " · ")

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiText(
                text = cleanHost,
                role = MaiTextRole.Code,
                tone = MaiTextTone.Content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            node.latencyMillis?.let { latency ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LatencySignalBars(latencyMillis = latency)
                    MaiText(
                        text = stringResource(R.string.home_instance_latency, latency),
                        role = MaiTextRole.Code,
                        tone = latencyTextTone(latency),
                        maxLines = 1,
                    )
                }
            }
        }
        if (cleanProtocol != null || secondaryMeta.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (cleanProtocol != null) {
                    MaiTag(
                        text = cleanProtocol,
                        tone = MaiTagTone.Status(MaiStatus.Info),
                    )
                }
                if (secondaryMeta.isNotEmpty()) {
                    MaiText(
                        text = secondaryMeta,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** 三格信号强度柱，按延迟分层着色。 */
@Composable
private fun LatencySignalBars(latencyMillis: Long) {
    val activeBars: Int =
        when {
            latencyMillis < 65L -> 3
            latencyMillis < 160L -> 2
            else -> 1
        }
    val activeColor: Color =
        when {
            latencyMillis < 65L -> MaiColor.success
            latencyMillis < 160L -> MaiColor.content
            else -> MaiColor.warning
        }
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (step in 1..3) {
            Box(
                modifier =
                    Modifier
                        .width(3.dp)
                        .height((4 + step * 3).dp)
                        .clip(MaiShape.pill)
                        .background(if (step <= activeBars) activeColor else MaiColor.border),
            )
        }
    }
}

@Composable
private fun pillLabelText(tunnel: HomeBridgeTunnelUi): String {
    val statusText: String = routeModeBadgeText(tunnel)
    val latency: Long? = tunnel.latencyMillis
    return when (tunnel.routeMode) {
        HomeBridgeRouteMode.P2p, HomeBridgeRouteMode.Relay -> {
            if (latency != null) {
                stringResource(R.string.home_easytier_pill_status_ms, statusText, latency)
            } else {
                statusText
            }
        }

        HomeBridgeRouteMode.Connecting, HomeBridgeRouteMode.Error -> {
            statusText
        }
    }
}

@Composable
private fun pillStatusColor(tunnel: HomeBridgeTunnelUi): Color =
    when (tunnel.routeMode) {
        HomeBridgeRouteMode.P2p -> {
            MaiColor.success
        }

        HomeBridgeRouteMode.Relay -> {
            val latency: Long? = tunnel.latencyMillis
            if (latency != null && latency >= 160L) MaiColor.warning else MaiColor.info
        }

        HomeBridgeRouteMode.Connecting -> {
            MaiColor.info
        }

        HomeBridgeRouteMode.Error -> {
            MaiColor.danger
        }
    }

private fun pillTextTone(tunnel: HomeBridgeTunnelUi): MaiTextTone =
    when (tunnel.routeMode) {
        HomeBridgeRouteMode.P2p -> {
            MaiTextTone.SuccessText
        }

        HomeBridgeRouteMode.Relay -> {
            val latency: Long? = tunnel.latencyMillis
            if (latency != null && latency >= 160L) MaiTextTone.WarningText else MaiTextTone.InfoText
        }

        HomeBridgeRouteMode.Connecting -> {
            MaiTextTone.InfoText
        }

        HomeBridgeRouteMode.Error -> {
            MaiTextTone.DangerText
        }
    }

private fun latencyTextTone(latencyMillis: Long): MaiTextTone =
    when {
        latencyMillis < 65L -> MaiTextTone.SuccessText
        latencyMillis < 160L -> MaiTextTone.Content
        else -> MaiTextTone.WarningText
    }

@Composable
private fun routeModeBadgeText(tunnel: HomeBridgeTunnelUi): String =
    when (tunnel.routeMode) {
        HomeBridgeRouteMode.P2p -> {
            stringResource(R.string.home_instance_easytier_p2p)
        }

        HomeBridgeRouteMode.Relay -> {
            val hops: Int? = tunnel.relayHops?.takeIf { it > 0 }
            if (hops != null) {
                stringResource(R.string.home_instance_easytier_relay, hops)
            } else {
                stringResource(R.string.home_easytier_pill_relay)
            }
        }

        HomeBridgeRouteMode.Connecting -> {
            stringResource(R.string.home_instance_easytier_connecting)
        }

        HomeBridgeRouteMode.Error -> {
            stringResource(R.string.home_instance_easytier_error)
        }
    }

@Composable
private fun natTypeLabel(natType: HomeBridgeNatType): String =
    when (natType) {
        HomeBridgeNatType.Unknown -> stringResource(R.string.home_easytier_nat_unknown)
        HomeBridgeNatType.OpenInternet -> stringResource(R.string.home_easytier_nat_open)
        HomeBridgeNatType.NoPat -> stringResource(R.string.home_easytier_nat_no_pat)
        HomeBridgeNatType.FullCone -> stringResource(R.string.home_easytier_nat_full_cone)
        HomeBridgeNatType.Restricted -> stringResource(R.string.home_easytier_nat_restricted)
        HomeBridgeNatType.PortRestricted -> stringResource(R.string.home_easytier_nat_port_restricted)
        HomeBridgeNatType.Symmetric, HomeBridgeNatType.SymUdpFirewall -> stringResource(R.string.home_easytier_nat_symmetric)
        HomeBridgeNatType.SymmetricEasyInc -> stringResource(R.string.home_easytier_nat_sym_easy_inc)
        HomeBridgeNatType.SymmetricEasyDec -> stringResource(R.string.home_easytier_nat_sym_easy_dec)
    }

private fun natTypeTagTone(natType: HomeBridgeNatType): MaiTagTone =
    when (natType) {
        HomeBridgeNatType.OpenInternet,
        HomeBridgeNatType.NoPat,
        HomeBridgeNatType.FullCone,
        -> MaiTagTone.Status(MaiStatus.Success)

        HomeBridgeNatType.Restricted,
        HomeBridgeNatType.PortRestricted,
        -> MaiTagTone.Status(MaiStatus.Info)

        HomeBridgeNatType.Symmetric,
        HomeBridgeNatType.SymUdpFirewall,
        HomeBridgeNatType.SymmetricEasyInc,
        HomeBridgeNatType.SymmetricEasyDec,
        -> MaiTagTone.Status(MaiStatus.Warning)

        HomeBridgeNatType.Unknown -> MaiTagTone.Neutral
    }

private fun formatShortVersion(raw: String): String = raw.substringBefore('-').trim().ifEmpty { raw }

private fun formatTrafficBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val kb: Double = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1fKB", kb)
    val mb: Double = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1fMB", mb)
    return String.format(Locale.US, "%.2fGB", mb / 1024.0)
}
