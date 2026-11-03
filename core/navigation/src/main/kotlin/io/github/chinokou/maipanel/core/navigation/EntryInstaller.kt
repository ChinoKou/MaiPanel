package io.github.chinokou.maipanel.core.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * entry builder 的注册接口（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * feature 以 Hilt multibinding 提供实现；注入点写 `Set<@JvmSuppressWildcards EntryInstaller>`。
 * 用 `fun interface` 而不是类型别名：Dagger KSP 对别名套别名不可靠。
 */
public fun interface EntryInstaller {
    /** 把本 feature 的条目装入 [scope]。 */
    public fun install(scope: EntryProviderScope<NavKey>)
}
