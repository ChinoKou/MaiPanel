package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.ui.home.MaiHomeTemplate
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.core.ui.home.rememberPreparedHomeCards
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.home.domain.InstancePulse
import io.github.chinokou.maipanel.feature.home.domain.InstancePulseStatus
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags

/** 首页的回调；由 Route 传给无状态的页面。 */
internal class HomeCallbacks(
    val onOpenMenu: () -> Unit,
    val onOpenSearch: () -> Unit,
    val onOpenNotifications: () -> Unit,
    val onOpenModule: (Destination) -> Unit,
    val onOpenCatalog: () -> Unit,
    val onOpenCards: () -> Unit,
    val onOpenProfileSwitcher: () -> Unit,
    val onRefresh: () -> Unit,
)

/**
 * 首页（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 顶部行在网格之外；网格里是实例卡、固定抽屉卡、已添加小组件与底部的"编辑小组件"入口，宽内容区改用
 * 双列瀑布流并去掉固定抽屉卡。入口是居中
 * 的一行文字加一个小图标，没有卡片外框。小组件在惰性容器之外准备，宿主统一创建外框；实例卡里的版本与
 * 兼容结论直接展示，实例主体点击打开实例切换。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeScreen(
    state: HomeUiState,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyStaggeredGridState()
    val viewportIds: Set<String> by
        remember(gridState) {
            derivedStateOf {
                gridState.layoutInfo.visibleItemsInfo
                    .mapNotNull { item -> item.key as? String }
                    .toSet()
            }
        }
    val lifecycleState: Lifecycle.State by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val homeActive: Boolean =
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && state.connection == HomeConnection.Connected
    val drawerColumns: Int =
        homeGridColumns(
            widthDp = LocalConfiguration.current.screenWidthDp,
            fontScale = LocalDensity.current.fontScale,
        )
    val preparedCards =
        rememberPreparedHomeCards(
            cards = state.cards,
            viewportIds = viewportIds,
            homeActive = homeActive,
            refreshToken = state.refreshToken,
        )
    Box(modifier = modifier.fillMaxSize()) {
        MaiHomeTemplate(
            gridState = gridState,
            isRefreshing = state.refreshing,
            onRefresh = callbacks.onRefresh,
            topBar = {
                HomeTopBar(
                    state = state,
                    onOpenMenu = callbacks.onOpenMenu,
                    onOpenSearch = callbacks.onOpenSearch,
                    onOpenNotifications = callbacks.onOpenNotifications,
                )
            },
            instanceRow = {
                InstanceCard(state = state, onOpenSwitcher = callbacks.onOpenProfileSwitcher)
            },
            drawerCard = {
                HomeDrawerCard(
                    modules = state.moduleOrder,
                    columns = drawerColumns,
                    onOpenModule = callbacks.onOpenModule,
                    onOpenCatalog = callbacks.onOpenCatalog,
                )
            },
            cards = preparedCards,
            cardEntry = { CardEntry(onClick = callbacks.onOpenCards) },
        )
    }
}

/**
 * 实例卡：实例名称、链路心跳、Core 版本、支持范围与兼容结论都在卡内展示。
 *
 * 整张卡点击打开实例切换；版本与兼容结论不提供二级入口。心跳点按探测结果显示颜色与呼吸，旁边是往返
 * 时延；不可达与服务身份不符分别给出文字。
 */
@Composable
private fun InstanceCard(
    state: HomeUiState,
    onOpenSwitcher: () -> Unit,
) {
    val version: String = versionText(state.runtime)
    MaiCard(
        onClick = onOpenSwitcher,
        modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.INSTANCE_ROW),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiIcon(ref = MaiIcons.Domain.connection, contentDescription = null)
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
                MaiText(
                    text = state.instanceName,
                    role = MaiTextRole.Subtitle,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                MaiStatusPill(
                    text = stringResource(compatibilityTextRes(state.compatibility)),
                    status = compatibilityStatus(state.compatibility),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InstancePulseDot(pulse = state.pulse)
                Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
                MaiText(
                    text = pulseText(state.pulse),
                    role = MaiTextRole.Caption,
                    tone = pulseTone(state.pulse),
                )
                Spacer(modifier = Modifier.weight(1f))
                MaiText(
                    text = stringResource(R.string.home_instance_version, version),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            supportText(version)?.let { support ->
                MaiText(text = support, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
    }
}

/**
 * 实例链路的心跳点（docs/ARCHITECTURE.md §11.2）。
 *
 * 可达时绿点呼吸；不可达与身份不符时不再呼吸，只用颜色区分。
 *
 * @param pulse 当前心跳结果。
 */
@Composable
private fun InstancePulseDot(pulse: InstancePulse) {
    val color: Color = pulseColor(pulse)
    Box(
        modifier =
            Modifier
                .size(DotSize)
                .testTag(HomeTestTags.INSTANCE_PULSE_DOT),
        contentAlignment = Alignment.Center,
    ) {
        if (pulse.status == InstancePulseStatus.Reachable) {
            val transition = rememberInfiniteTransition(label = "instance-pulse")
            val breathe: Float by
                transition.animateFloat(
                    initialValue = BREATHE_MIN,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = BREATHE_MILLIS, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "instance-pulse-breathe",
                )
            Box(
                modifier =
                    Modifier
                        .size(DotSize)
                        .graphicsLayer {
                            alpha = breathe * BREATHE_RING_ALPHA
                            scaleX = BREATHE_MIN_SCALE + breathe * BREATHE_SCALE_RANGE
                            scaleY = scaleX
                        }.background(color = color, shape = CircleShape),
            )
        }
        Box(
            modifier =
                Modifier
                    .size(DotCoreSize)
                    .background(color = color, shape = CircleShape),
        )
    }
}

/** 心跳点的颜色。 */
@Composable
private fun pulseColor(pulse: InstancePulse): Color =
    when (pulse.status) {
        InstancePulseStatus.Reachable -> MaiColor.success
        InstancePulseStatus.Unreachable -> MaiColor.danger
        InstancePulseStatus.WrongService -> MaiColor.warning
        InstancePulseStatus.Unknown -> MaiColor.contentDisabled
    }

/** 心跳文字：可达显示往返时延，其余按状态给出可识别的结论。 */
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

/** 心跳文字的颜色。 */
private fun pulseTone(pulse: InstancePulse): MaiTextTone =
    when (pulse.status) {
        InstancePulseStatus.Reachable -> MaiTextTone.Content
        InstancePulseStatus.Unreachable -> MaiTextTone.Danger
        InstancePulseStatus.Unknown, InstancePulseStatus.WrongService -> MaiTextTone.Secondary
    }

/** 心跳点的外框尺寸。 */
private val DotSize: Dp = 16.dp

/** 心跳点中心的尺寸。 */
private val DotCoreSize: Dp = 7.dp

/** 呼吸的周期。 */
private const val BREATHE_MILLIS: Int = 1200

/** 呼吸外圈的最小透明度。 */
private const val BREATHE_MIN: Float = 0.25f

/** 呼吸外圈的透明度系数。 */
private const val BREATHE_RING_ALPHA: Float = 0.5f

/** 呼吸外圈的最小缩放。 */
private const val BREATHE_MIN_SCALE: Float = 0.35f

/** 呼吸外圈的缩放幅度。 */
private const val BREATHE_SCALE_RANGE: Float = 0.65f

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

/** 兼容结论对应的文字资源。 */
internal fun compatibilityTextRes(compatibility: HomeCompatibility): Int =
    when (compatibility) {
        HomeCompatibility.Supported -> R.string.home_compat_supported
        HomeCompatibility.Unverified -> R.string.home_compat_unverified
        HomeCompatibility.Unknown -> R.string.home_compat_unknown
    }

/** 兼容结论的状态样式。 */
private fun compatibilityStatus(compatibility: HomeCompatibility): MaiStatus =
    when (compatibility) {
        HomeCompatibility.Supported -> MaiStatus.Success
        HomeCompatibility.Unverified -> MaiStatus.Warning
        HomeCompatibility.Unknown -> MaiStatus.Neutral
    }

/**
 * 底部的"编辑小组件"入口（docs/ARCHITECTURE.md §10.2）。
 *
 * 入口是居中的一行文字，前面用一个小图标作装饰，没有卡片外框与说明文字；可点击区域不小于
 * 48dp 触摸目标。
 */
@Composable
private fun CardEntry(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = MaiSize.touchTarget)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = onClick,
                    ).padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.field)
                    .testTag(HomeTestTags.CARD_ENTRY),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiIcon(
                ref = MaiIcons.Action.edit,
                contentDescription = null,
                modifier = Modifier.size(CardEntryIconSize),
                tint = MaiColor.accentText,
            )
            MaiText(
                text = stringResource(R.string.home_card_entry_title),
                role = MaiTextRole.Label,
                tone = MaiTextTone.AccentText,
            )
        }
    }
}

/** 入口文字前图标的边长。 */
private val CardEntryIconSize = 16.dp
