package io.github.chinokou.maipanel.feature.home.ui.home

import io.github.chinokou.maipanel.core.navigation.Destination

/** 记录首页回调的测试替身；只记录调用，不执行任何业务。 */
internal class RecordingHomeCallbacks {
    var openMenuCount: Int = 0
        private set

    var openSearchCount: Int = 0
        private set

    var openNotificationsCount: Int = 0
        private set

    var openCatalogCount: Int = 0
        private set

    var openCardsCount: Int = 0
        private set

    var openProfileSwitcherCount: Int = 0
        private set

    var refreshCount: Int = 0
        private set

    val openedModules: MutableList<Destination> = mutableListOf()

    /** 生成传给页面的回调集合。 */
    fun callbacks(): HomeCallbacks =
        HomeCallbacks(
            onOpenMenu = { openMenuCount += 1 },
            onOpenSearch = { openSearchCount += 1 },
            onOpenNotifications = { openNotificationsCount += 1 },
            onOpenModule = { destination -> openedModules += destination },
            onOpenCatalog = { openCatalogCount += 1 },
            onOpenCards = { openCardsCount += 1 },
            onOpenProfileSwitcher = { openProfileSwitcherCount += 1 },
            onRefresh = { refreshCount += 1 },
        )
}
