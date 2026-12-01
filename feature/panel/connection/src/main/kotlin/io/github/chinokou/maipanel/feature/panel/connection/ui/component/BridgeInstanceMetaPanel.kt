package io.github.chinokou.maipanel.feature.panel.connection.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R

/**
 * 隧道桥接实例只读参数面板（登录页展开卡片与实例编辑页共用）：
 * 位于表单输入框上方，以整齐键值行展示连接方式与设备标识，安全指纹与中转节点默认折叠、按需展开查看。
 */
@Composable
internal fun BridgeInstanceMetaPanel(
    deviceId: String?,
    peers: List<String>,
    modifier: Modifier = Modifier,
    showModeRow: Boolean = false,
    publicKeyShort: String? = null,
    certFingerprintShort: String? = null,
) {
    val cleanDeviceId: String? = deviceId?.takeIf(String::isNotBlank)
    val cleanPubKey: String? = publicKeyShort?.takeIf(String::isNotBlank)
    val cleanCertFp: String? = certFingerprintShort?.takeIf(String::isNotBlank)
    val hasFingerprints: Boolean = cleanPubKey != null || cleanCertFp != null
    val hasPeers: Boolean = peers.isNotEmpty()
    if (!showModeRow && cleanDeviceId == null && !hasFingerprints && !hasPeers) {
        return
    }

    var fingerprintsExpanded: Boolean by remember(cleanPubKey, cleanCertFp) { mutableStateOf(false) }
    var peersExpanded: Boolean by remember(cleanDeviceId, peers) { mutableStateOf(false) }
    val fingerprintChevron: Float by animateFloatAsState(
        targetValue = if (fingerprintsExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "bridgeFingerprintChevron",
    )
    val peersChevron: Float by animateFloatAsState(
        targetValue = if (peersExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "bridgePeersChevron",
    )

    MaiRecessedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            var hasPrecedingRow = false

            if (showModeRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MaiText(
                        text = stringResource(R.string.connection_bridge_mode_label),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiTag(
                        text = stringResource(R.string.connection_badge_bridge),
                        tone = MaiTagTone.Status(MaiStatus.Info),
                    )
                }
                hasPrecedingRow = true
            }

            if (cleanDeviceId != null) {
                if (hasPrecedingRow) {
                    MaiDivider()
                }
                BridgeMetaKeyValueRow(
                    label = stringResource(R.string.connection_bridge_device_id_label),
                    value = cleanDeviceId,
                )
                hasPrecedingRow = true
            }

            if (hasFingerprints) {
                if (hasPrecedingRow) {
                    MaiDivider()
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(MaiShape.field)
                            .clickable(
                                role = Role.Button,
                                onClick = { fingerprintsExpanded = !fingerprintsExpanded },
                            ).padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MaiText(
                        text = stringResource(R.string.connection_bridge_fingerprints_label),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MaiTag(
                            text = stringResource(R.string.connection_bridge_bound_badge),
                            tone = MaiTagTone.Neutral,
                        )
                        MaiIcon(
                            ref = MaiIcons.Navigation.expand,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(14.dp).rotate(fingerprintChevron),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = fingerprintsExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (cleanPubKey != null) {
                            BridgeMetaKeyValueRow(
                                label = stringResource(R.string.connection_bridge_pubkey_fp_label),
                                value = cleanPubKey,
                                valueTone = MaiTextTone.Secondary,
                            )
                        }
                        if (cleanCertFp != null) {
                            BridgeMetaKeyValueRow(
                                label = stringResource(R.string.connection_bridge_cert_fp_label),
                                value = cleanCertFp,
                                valueTone = MaiTextTone.Secondary,
                            )
                        }
                    }
                }
                hasPrecedingRow = true
            }

            if (hasPeers) {
                if (hasPrecedingRow) {
                    MaiDivider()
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(MaiShape.field)
                            .clickable(
                                role = Role.Button,
                                onClick = { peersExpanded = !peersExpanded },
                            ).padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MaiText(
                        text = stringResource(R.string.connection_bridge_peers_label),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MaiTag(
                            text = stringResource(R.string.connection_bridge_peers_count, peers.size),
                            tone = MaiTagTone.Neutral,
                        )
                        MaiIcon(
                            ref = MaiIcons.Navigation.expand,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(14.dp).rotate(peersChevron),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = peersExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        peers.forEach { peer ->
                            MaiText(
                                text = peer,
                                role = MaiTextRole.Code,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MaiText(
                            text = stringResource(R.string.connection_bridge_bound_hint_short),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeMetaKeyValueRow(
    label: String,
    value: String,
    valueTone: MaiTextTone = MaiTextTone.Content,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text = value,
            role = MaiTextRole.Code,
            tone = valueTone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
