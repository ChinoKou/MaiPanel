package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable

/**
 * 列表-详情窗格的 metadata（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 列表与详情用同一个 [sceneKey] 才组成同一个场景；[sceneKey] 带能力区域前缀，
 * 同一个 `NavDisplay` 内两组列表-详情不能用同一个 key。
 */
public object MaiPanes {
    /**
     * 列表窗格。
     *
     * @param sceneKey 场景标识，带能力区域前缀。
     * @param detailPlaceholder 没有详情条目时显示的占位内容。
     */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    public fun list(
        sceneKey: String,
        detailPlaceholder: (@Composable () -> Unit)? = null,
    ): EntryMetadata {
        val placeholder: (@Composable () -> Unit)? = detailPlaceholder
        val paneMetadata: Map<String, Any> =
            ListDetailSceneStrategy.listPane(
                sceneKey = sceneKey,
                detailPlaceholder = { placeholder?.invoke() },
            )
        return EntryMetadata(paneMetadata)
    }

    /** 详情窗格。 */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    public fun detail(sceneKey: String): EntryMetadata = EntryMetadata(ListDetailSceneStrategy.detailPane(sceneKey = sceneKey))

    /** 附加窗格。 */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    public fun extra(sceneKey: String): EntryMetadata = EntryMetadata(ListDetailSceneStrategy.extraPane(sceneKey = sceneKey))
}
