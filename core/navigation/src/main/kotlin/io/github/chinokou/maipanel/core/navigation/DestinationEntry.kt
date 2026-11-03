package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * feature 注册条目的唯一写法（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * `entryProvider` 的 DSL 在应用外壳的组合中构造，早于 [LocalMaiNavigator] 的提供；在安装阶段读取
 * 导航器会拿到默认值并抛出 `IllegalStateException`。导航器只在 [content] 内的条目内容中读取，
 * 以回调参数交给 Route，Route 与 ViewModel 不接触导航器。
 *
 * @param metadata 窗格或浮层 metadata，取自 `MaiPanes` 与 `MaiOverlays`。
 * @param content 条目内容；导航在此读取 [LocalMaiNavigator]，以回调参数交给 Route。
 */
public inline fun <reified K : Destination> EntryProviderScope<NavKey>.destination(
    metadata: EntryMetadata = EntryMetadata.None,
    noinline content: @Composable (K) -> Unit,
) {
    entry<K>(metadata = metadata.values) { key -> content(key) }
}
