package io.github.chinokou.maipanel.feature.home.ui.catalog

/** 记录"全部应用"页回调的测试替身。 */
internal class RecordingCatalogCallbacks {
    var savedCount: Int = 0
        private set

    var discardedCount: Int = 0
        private set

    var dismissedNavMessageCount: Int = 0
        private set

    val moduleVisibility: MutableList<Pair<String, Boolean>> = mutableListOf()
    val opened: MutableList<String> = mutableListOf()
    val movedDrawerUp: MutableList<String> = mutableListOf()
    val movedDrawerDown: MutableList<String> = mutableListOf()
    val reorderedDrawer: MutableList<List<String>> = mutableListOf()
    val mountedNavModules: MutableList<String> = mutableListOf()
    val unmountedNavModules: MutableList<String> = mutableListOf()
    val movedNavUp: MutableList<String> = mutableListOf()
    val movedNavDown: MutableList<String> = mutableListOf()
    val reorderedNav: MutableList<List<String>> = mutableListOf()

    /** 生成传给页面的回调集合。 */
    fun callbacks(): ModuleCatalogCallbacks =
        ModuleCatalogCallbacks(
            onBack = {},
            onOpen = { opened += it.id },
            onSave = { savedCount += 1 },
            onDiscard = { discardedCount += 1 },
            onMoveDrawerModuleUp = { moduleId -> movedDrawerUp += moduleId },
            onMoveDrawerModuleDown = { moduleId -> movedDrawerDown += moduleId },
            onReorderDrawerModules = { ordered -> reorderedDrawer += ordered },
            onSetModuleVisible = { moduleId, visible -> moduleVisibility += moduleId to visible },
            onMountNavModule = { moduleId -> mountedNavModules += moduleId },
            onUnmountNavModule = { moduleId -> unmountedNavModules += moduleId },
            onMoveNavModuleUp = { moduleId -> movedNavUp += moduleId },
            onMoveNavModuleDown = { moduleId -> movedNavDown += moduleId },
            onReorderNavModules = { ordered -> reorderedNav += ordered },
            onDismissNavMessage = { dismissedNavMessageCount += 1 },
        )
}
