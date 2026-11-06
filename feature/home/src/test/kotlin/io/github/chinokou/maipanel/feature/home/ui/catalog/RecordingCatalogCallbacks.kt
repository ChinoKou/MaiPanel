package io.github.chinokou.maipanel.feature.home.ui.catalog

/** 记录"全部模块"页回调的测试替身。 */
internal class RecordingCatalogCallbacks {
    var savedOrderCount: Int = 0
        private set

    var cancelledOrderCount: Int = 0
        private set

    var savedNavOrderCount: Int = 0
        private set

    var cancelledNavOrderCount: Int = 0
        private set

    var dismissedNavMessageCount: Int = 0
        private set

    val moduleVisibility: MutableList<Pair<String, Boolean>> = mutableListOf()

    val movedDrawerUp: MutableList<String> = mutableListOf()

    val movedDrawerDown: MutableList<String> = mutableListOf()

    val movedCardsUp: MutableList<String> = mutableListOf()

    val movedCardsDown: MutableList<String> = mutableListOf()

    val cardVisibility: MutableList<Pair<String, Boolean>> = mutableListOf()

    val mountedNavModules: MutableList<String> = mutableListOf()

    val unmountedNavModules: MutableList<String> = mutableListOf()

    val movedNavUp: MutableList<String> = mutableListOf()

    val movedNavDown: MutableList<String> = mutableListOf()

    /** 生成传给页面的回调集合。 */
    fun callbacks(): ModuleCatalogCallbacks =
        ModuleCatalogCallbacks(
            onBack = {},
            onOpenHomeEdit = {},
            onSaveDrawerOrder = { savedOrderCount += 1 },
            onCancelDrawerOrder = { cancelledOrderCount += 1 },
            onMoveDrawerModuleUp = { moduleId -> movedDrawerUp += moduleId },
            onMoveDrawerModuleDown = { moduleId -> movedDrawerDown += moduleId },
            onSetModuleVisible = { moduleId, visible -> moduleVisibility += moduleId to visible },
            onMoveCardUp = { cardId -> movedCardsUp += cardId },
            onMoveCardDown = { cardId -> movedCardsDown += cardId },
            onSetCardVisible = { cardId, visible -> cardVisibility += cardId to visible },
            onMountNavModule = { moduleId -> mountedNavModules += moduleId },
            onUnmountNavModule = { moduleId -> unmountedNavModules += moduleId },
            onMoveNavModuleUp = { moduleId -> movedNavUp += moduleId },
            onMoveNavModuleDown = { moduleId -> movedNavDown += moduleId },
            onSaveNavOrder = { savedNavOrderCount += 1 },
            onCancelNavOrder = { cancelledNavOrderCount += 1 },
            onDismissNavMessage = { dismissedNavMessageCount += 1 },
        )
}
