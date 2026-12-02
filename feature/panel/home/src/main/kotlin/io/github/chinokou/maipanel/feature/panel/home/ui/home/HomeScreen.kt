package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.ui.home.HomeRootTopBarBridge
import io.github.chinokou.maipanel.core.ui.home.LocalHomeRootTopBarBridge
import io.github.chinokou.maipanel.core.ui.home.MaiHomeTemplate
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.core.ui.home.rememberPreparedHomeCards
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags
import kotlin.math.roundToInt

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
    val onReconnectRealtime: () -> Unit = {},
    val onRetryRuntime: () -> Unit = {},
    val onRefreshBridgeTelemetry: () -> Unit = {},
    val onOpenMemorySettings: () -> Unit = {},
    val onOpenVisionSettings: () -> Unit = {},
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
    val density = LocalDensity.current
    val containerWidthDp: Int =
        with(density) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
                .value
                .roundToInt()
        }
    val drawerColumns: Int =
        homeGridColumns(
            widthDp = containerWidthDp,
            fontScale = density.fontScale,
        )
    val preparedCards =
        rememberPreparedHomeCards(
            cards = state.cards,
            viewportIds = viewportIds,
            homeActive = homeActive,
            refreshToken = state.refreshToken,
        )
    var bridgeDialogOpen: Boolean by remember { mutableStateOf(false) }
    val rootTopBarBridge: HomeRootTopBarBridge? = LocalHomeRootTopBarBridge.current
    val bridgeTunnelForTopBar: HomeBridgeTunnelUi? = state.bridgeTunnel
    if (rootTopBarBridge != null) {
        SideEffect {
            rootTopBarBridge.hasNoticeBadge = state.hasNoticeBadge
            rootTopBarBridge.titleSuffix =
                bridgeTunnelForTopBar?.let { tunnel ->
                    {
                        EasyTierTopBarPill(
                            tunnel = tunnel,
                            onClick = {
                                callbacks.onRefreshBridgeTelemetry()
                                bridgeDialogOpen = true
                            },
                        )
                    }
                }
        }
        DisposableEffect(rootTopBarBridge) {
            onDispose {
                rootTopBarBridge.clear()
            }
        }
    }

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
                    onOpenBridgeDialog = {
                        callbacks.onRefreshBridgeTelemetry()
                        bridgeDialogOpen = true
                    },
                )
            },
            instanceRow = {
                InstanceCard(
                    state = state,
                    onOpenSwitcher = callbacks.onOpenProfileSwitcher,
                    onReconnectRealtime = callbacks.onReconnectRealtime,
                    onRetryRuntime = callbacks.onRetryRuntime,
                    onOpenMemorySettings = callbacks.onOpenMemorySettings,
                    onOpenVisionSettings = callbacks.onOpenVisionSettings,
                )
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

        val activeBridge: HomeBridgeTunnelUi? = state.bridgeTunnel
        if (bridgeDialogOpen && activeBridge != null) {
            EasyTierNetworkDialog(
                tunnel = activeBridge,
                onRefresh = callbacks.onRefreshBridgeTelemetry,
                onDismiss = { bridgeDialogOpen = false },
            )
        }
    }
}

/** 兼容结论对应的文字资源。 */
internal fun compatibilityTextRes(compatibility: HomeCompatibility): Int =
    when (compatibility) {
        HomeCompatibility.Supported -> R.string.home_compat_supported
        HomeCompatibility.Unverified -> R.string.home_compat_unverified
        HomeCompatibility.Unknown -> R.string.home_compat_unknown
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
