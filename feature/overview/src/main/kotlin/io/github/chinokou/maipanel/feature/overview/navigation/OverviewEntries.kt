package io.github.chinokou.maipanel.feature.overview.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill
import io.github.chinokou.maipanel.core.navigation.openArea
import io.github.chinokou.maipanel.core.navigation.overview.Overview
import io.github.chinokou.maipanel.core.navigation.shell.Catalog
import io.github.chinokou.maipanel.feature.overview.ui.overview.OverviewRoute

/**
 * 概览的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 概览是顶层目的地；固定入口先切换到功能目录顶层再打开区域，区域页因此不压进概览的 back stack。
 * 数据卡片的"查看原始数据"以失败请求的方法与路径模板打开专家模式的请求编辑器。
 */
internal fun EntryProviderScope<NavKey>.overviewEntries() {
    destination<Overview> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        OverviewRoute(
            onOpenArea = { entry -> navigator.openArea(Catalog, entry) },
            onOpenRawData = { request ->
                navigator.openArea(Catalog, rawDataPrefill(method = request.method, pathTemplate = request.pathTemplate))
            },
        )
    }
}
