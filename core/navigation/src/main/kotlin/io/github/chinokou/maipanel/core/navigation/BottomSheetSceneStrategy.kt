package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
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

/**
 * 底部面板场景：内容渲染在 [ModalBottomSheet] 的独立窗口中（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * `sheetState` 在 `content` 中建立，条目未组合就被弹出时 [onRemove] 直接返回；
 * [overlaidEntries] 为空属于误用，按编程错误抛出。
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class BottomSheetScene(
    override val key: Any,
    override val previousEntries: List<NavEntry<NavKey>>,
    override val overlaidEntries: List<NavEntry<NavKey>>,
    private val entry: NavEntry<NavKey>,
    private val properties: ModalBottomSheetProperties,
    private val onBack: () -> Unit,
) : OverlayScene<NavKey> {
    override val entries: List<NavEntry<NavKey>> = listOf(entry)

    private var sheetState: SheetState? = null

    override val content: @Composable () -> Unit = {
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
                entry.Content()
            }
        }
    }

    override suspend fun onRemove() {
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
 * 接管底部面板条目的场景策略，按 nav3-recipes 的 bottomsheet recipe 写入本模块。
 *
 * 必须在普通场景策略之前。
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class BottomSheetSceneStrategy : SceneStrategy<NavKey> {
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
