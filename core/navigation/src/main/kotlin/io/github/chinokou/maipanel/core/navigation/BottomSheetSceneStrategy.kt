package io.github.chinokou.maipanel.core.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import io.github.chinokou.maipanel.core.common.layout.SIDE_PANEL_MIN_WIDTH_DP

/**
 * 底部面板场景：内容在 compact 宽度渲染在 [ModalBottomSheet] 的独立窗口里，在宽窗口改由右侧面板承载
 * （docs/ARCHITECTURE.md §10.3）。
 *
 * `sheetState` 在 `content` 中建立，条目未组合就被弹出时 [onRemove] 直接返回；[overlaidEntries] 为空
 * 属于误用，按编程错误抛出。场景离开组合时把目的地交给 [onRemoved]，之后才能再次打开同一个面板。
 * `NavEntry` 的 key 不公开，目的地由 [panelEntry] 从内容参数取得。
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class BottomSheetScene(
    override val key: Any,
    override val previousEntries: List<NavEntry<NavKey>>,
    override val overlaidEntries: List<NavEntry<NavKey>>,
    private val entry: NavEntry<NavKey>,
    private val properties: ModalBottomSheetProperties,
    private val onBack: () -> Unit,
    private val onRemoved: (Destination) -> Unit,
) : OverlayScene<NavKey> {
    override val entries: List<NavEntry<NavKey>> = listOf(entry)

    private var sheetState: SheetState? = null

    private var sidePanel: Boolean = false

    override val content: @Composable () -> Unit = {
        val sidePanel: Boolean = LocalConfiguration.current.screenWidthDp >= SIDE_PANEL_MIN_WIDTH_DP
        this.sidePanel = sidePanel
        if (sidePanel) {
            SidePanel(onDismiss = onBack) {
                CompositionLocalProvider(LocalNavigationMotionSettled provides true) {
                    panelEntry().Content()
                }
            }
        } else {
            ModalBottomSheetContent()
        }
    }

    /** compact 宽度：内容放在底部面板的独立窗口里，收起动画结束前忽略新的打开请求。 */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ModalBottomSheetContent() {
        val state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        sheetState = state
        val appearance: BottomSheetAppearance? = LocalBottomSheetAppearance.current
        ModalBottomSheet(
            onDismissRequest = onBack,
            properties = properties,
            sheetState = state,
            shape = appearance?.shape ?: BottomSheetDefaults.ExpandedShape,
            containerColor = appearance?.containerColor ?: BottomSheetDefaults.ContainerColor,
            scrimColor = appearance?.scrimColor ?: BottomSheetDefaults.ScrimColor,
            dragHandle = appearance?.dragHandle,
        ) {
            val observer: NavigationWindowObserver? = LocalNavigationWindowObserver.current
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            DisposableEffect(observer, window) {
                val registration: AutoCloseable? = window?.let { observer?.attach(it) }
                onDispose { registration?.close() }
            }
            CompositionLocalProvider(
                LocalNavigationMotionSettled provides
                    (!state.isAnimationRunning && state.currentValue == state.targetValue && state.currentValue != SheetValue.Hidden),
            ) {
                panelEntry().Content()
            }
        }
    }

    /**
     * 面板内容条目：再包一层取得目的地。
     *
     * 收起动画结束、场景离开组合时按目的地通知导航器；`NavEntry` 不公开 key，包一层后从内容参数取到。
     */
    @Composable
    private fun panelEntry(): NavEntry<NavKey> =
        remember(entry) {
            NavEntry(navEntry = entry) { key ->
                val destination: Destination =
                    checkNotNull(key as? Destination) {
                        "底部面板条目必须是目的地（docs/ARCHITECTURE.md §10.3）"
                    }
                DisposableEffect(destination) {
                    onDispose { onRemoved(destination) }
                }
                entry.Content()
            }
        }

    override suspend fun onRemove() {
        if (sidePanel) {
            return
        }
        sheetState?.hide()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        other as BottomSheetScene
        return key == other.key &&
            previousEntries == other.previousEntries &&
            overlaidEntries == other.overlaidEntries &&
            entry == other.entry &&
            properties == other.properties
    }

    override fun hashCode(): Int {
        var result: Int = key.hashCode()
        result = 31 * result + previousEntries.hashCode()
        result = 31 * result + overlaidEntries.hashCode()
        result = 31 * result + entry.hashCode()
        result = 31 * result + properties.hashCode()
        return result
    }
}

/**
 * 宽窗口的右侧面板：内容从右侧滑入，遮罩覆盖其余区域，点击遮罩关闭（docs/ARCHITECTURE.md §10.3）。
 *
 * @param onDismiss 关闭面板。
 * @param content 面板内容。
 */
@Composable
private fun SidePanel(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val appearance: SidePanelAppearance? = LocalSidePanelAppearance.current
    val scrimColor: Color = appearance?.scrimColor ?: SIDE_PANEL_SCRIM
    val containerColor: Color = appearance?.containerColor ?: MaterialTheme.colorScheme.surface
    val shape: Shape = appearance?.shape ?: MaterialTheme.shapes.extraLarge
    val contentPadding: PaddingValues = appearance?.contentPadding ?: PaddingValues()
    val visible: MutableTransitionState<Boolean> =
        remember {
            MutableTransitionState(false).apply { targetState = true }
        }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val panelWidth: Dp = minOf(SIDE_PANEL_WIDTH, maxWidth * SIDE_PANEL_WIDTH_FRACTION)
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
        )
        AnimatedVisibility(
            visibleState = visible,
            enter =
                slideInHorizontally(animationSpec = tween(SIDE_PANEL_ENTER_MILLIS)) { offset -> offset } +
                    fadeIn(animationSpec = tween(SIDE_PANEL_ENTER_MILLIS)),
            exit = ExitTransition.None,
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Surface(
                shape = shape,
                color = containerColor,
                modifier =
                    Modifier
                        .width(panelWidth)
                        .fillMaxHeight(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(contentPadding),
                ) {
                    content()
                }
            }
        }
    }
}

/** 右侧面板的宽度。 */
private val SIDE_PANEL_WIDTH: Dp = 400.dp

/** 右侧面板最多占窗口宽度的比例。 */
private const val SIDE_PANEL_WIDTH_FRACTION: Float = 0.6f

/** 右侧面板滑入的时长。 */
private const val SIDE_PANEL_ENTER_MILLIS: Int = 220

/** 没有提供主题外观时的遮罩色。 */
private val SIDE_PANEL_SCRIM: Color = Color.Black.copy(alpha = 0.32f)

/**
 * 接管底部面板条目的场景策略，按 nav3-recipes 的 bottomsheet recipe 写入本模块。
 *
 * 必须在普通场景策略之前。面板收起完成时通过 [onOverlayRemoved] 通知导航器。
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class BottomSheetSceneStrategy(
    private val onOverlayRemoved: (Destination) -> Unit = {},
) : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
        val lastEntry: NavEntry<NavKey> = entries.lastOrNull() ?: return null
        val properties: ModalBottomSheetProperties = lastEntry.metadata[BottomSheetKey] ?: return null
        val overlaidEntries: List<NavEntry<NavKey>> = entries.dropLast(1)
        check(overlaidEntries.isNotEmpty()) {
            "底部面板条目必须压在至少一个普通条目之上（docs/ARCHITECTURE.md §10.3）"
        }
        return BottomSheetScene(
            key = lastEntry.contentKey,
            previousEntries = overlaidEntries,
            overlaidEntries = overlaidEntries,
            entry = lastEntry,
            properties = properties,
            onBack = onBack,
            onRemoved = onOverlayRemoved,
        )
    }

    companion object {
        /** 生成底部面板 metadata；[secure] 为 true 时面板窗口设置 `FLAG_SECURE`。 */
        fun bottomSheet(secure: Boolean): Map<String, Any> =
            metadata {
                put(
                    BottomSheetKey,
                    ModalBottomSheetProperties(securePolicy = secureFlagPolicy(secure)),
                )
            }

        private val BottomSheetKey: NavMetadataKey<ModalBottomSheetProperties> =
            object : NavMetadataKey<ModalBottomSheetProperties> {}
    }
}
