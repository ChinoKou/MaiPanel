package io.github.chinokou.maipanel.feature.home.ui.home

import io.github.chinokou.maipanel.core.navigation.Destination

/** 记录首页回调的测试替身；只记录调用，不执行任何业务。 */
internal class RecordingHomeCallbacks {
    var openSettingsCount: Int = 0
        private set

    var openSearchCount: Int = 0
        private set

    var openNotificationsCount: Int = 0
        private set

    var openCatalogCount: Int = 0
        private set

    var openCardSettingsCount: Int = 0
        private set

    var openProfileSwitcherCount: Int = 0
        private set

    var startEditCount: Int = 0
        private set

    var cancelEditCount: Int = 0
        private set

    var completeEditCount: Int = 0
        private set

    val openedModules: MutableList<Destination> = mutableListOf()

    val movedModules: MutableList<Pair<Int, Int>> = mutableListOf()

    val movedModuleUp: MutableList<String> = mutableListOf()

    val movedModuleDown: MutableList<String> = mutableListOf()

    val toggledHiddenModules: MutableList<String> = mutableListOf()

    val hiddenPanelChanges: MutableList<Boolean> = mutableListOf()

    /** 记录移动之外的可选动作；测试用它把移动写回自己的状态。 */
    var onMoved: ((fromIndex: Int, toIndex: Int) -> Unit)? = null

    /** 生成传给页面的回调集合。 */
    fun callbacks(): HomeCallbacks =
        HomeCallbacks(
            onOpenSettings = { openSettingsCount += 1 },
            onOpenSearch = { openSearchCount += 1 },
            onOpenNotifications = { openNotificationsCount += 1 },
            onOpenModule = { destination -> openedModules += destination },
            onOpenCatalog = { openCatalogCount += 1 },
            onOpenCardSettings = { openCardSettingsCount += 1 },
            onOpenProfileSwitcher = { openProfileSwitcherCount += 1 },
            onStartEdit = { startEditCount += 1 },
            onCancelEdit = { cancelEditCount += 1 },
            onCompleteEdit = { completeEditCount += 1 },
            onMoveModule = { from, to ->
                movedModules += from to to
                onMoved?.invoke(from, to)
            },
            onMoveModuleUp = { moduleId -> movedModuleUp += moduleId },
            onMoveModuleDown = { moduleId -> movedModuleDown += moduleId },
            onToggleModuleHidden = { moduleId -> toggledHiddenModules += moduleId },
            onHiddenPanelExpandedChange = { expanded -> hiddenPanelChanges += expanded },
        )
}
