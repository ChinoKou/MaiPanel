package io.github.chinokou.maipanel.feature.journal.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.journal.JournalDestination
import io.github.chinokou.maipanel.feature.journal.ui.journal.JournalRoute

/**
 * 日志模块的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 入口 key 同时是顶层目的地与模块入口：挂载时由外壳切换顶层，未挂载时压进当前顶层的返回记录，
 * 两种情况都打开同一个页面。
 */
internal fun EntryProviderScope<NavKey>.journalEntries() {
    destination<JournalDestination.Journal> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        // 挂载时它是顶层，根页面没有返回；未挂载时作为普通页面提供返回。
        JournalRoute(
            onBack = if (navigator.isTopLevel(JournalDestination.Journal)) null else ({ navigator.goBack() }),
        )
    }
}
