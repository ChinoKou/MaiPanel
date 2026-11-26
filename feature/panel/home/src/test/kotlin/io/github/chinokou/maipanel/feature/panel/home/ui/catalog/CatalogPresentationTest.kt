package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.domain.NavMountResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogPresentationTest {
    private val appAlpha: ModuleDescriptor =
        HomeTestModules.module(id = "alpha", group = AreaGroup.Run, mountable = true)
    private val appBeta: ModuleDescriptor =
        HomeTestModules.module(id = "beta", group = AreaGroup.Configure, mountable = true)
    private val appGamma: ModuleDescriptor =
        HomeTestModules.module(id = "gamma", group = AreaGroup.Extend, mountable = false)
    private val appHidden: ModuleDescriptor =
        HomeTestModules.module(id = "hidden-one", group = AreaGroup.Tools, defaultHomeVisible = false, mountable = true)

    @Test
    fun resolveAppStatusDistinguishesHomeNavOverflowAndHidden() {
        val drawer: List<ModuleDescriptor> = listOf(appAlpha, appBeta, appGamma)
        val nav: List<ModuleDescriptor> = listOf(appBeta)

        val alphaStatus: CatalogAppStatus =
            resolveAppStatus(
                module = appAlpha,
                effectiveDrawerModules = drawer,
                effectiveNavModules = nav,
                homeCapacity = 2,
            )
        assertTrue(alphaStatus.visibleOnHome)
        assertEquals(0, alphaStatus.drawerIndex)
        assertFalse(alphaStatus.overflowOnHome)
        assertFalse(alphaStatus.pinnedToNav)

        val gammaStatus: CatalogAppStatus =
            resolveAppStatus(
                module = appGamma,
                effectiveDrawerModules = drawer,
                effectiveNavModules = nav,
                homeCapacity = 2,
            )
        assertTrue(gammaStatus.visibleOnHome)
        assertEquals(2, gammaStatus.drawerIndex)
        assertTrue(gammaStatus.overflowOnHome)

        val betaStatus: CatalogAppStatus =
            resolveAppStatus(
                module = appBeta,
                effectiveDrawerModules = drawer,
                effectiveNavModules = nav,
                homeCapacity = 2,
            )
        assertTrue(betaStatus.pinnedToNav)
        assertEquals(0, betaStatus.navIndex)

        val hiddenStatus: CatalogAppStatus =
            resolveAppStatus(
                module = appHidden,
                effectiveDrawerModules = drawer,
                effectiveNavModules = nav,
                homeCapacity = 2,
            )
        assertFalse(hiddenStatus.visibleOnHome)
        assertEquals(-1, hiddenStatus.drawerIndex)
        assertFalse(hiddenStatus.overflowOnHome)
    }

    @Test
    fun browseListSortsByTitleAndExcludesDuplicates() {
        val drawer: List<ModuleDescriptor> = listOf(appBeta, appAlpha, appGamma)
        val hidden: List<ModuleDescriptor> = listOf(appHidden)
        val titles: Map<String, String> =
            mapOf(
                appAlpha.id to "Zulu Runner",
                appBeta.id to "Alpha Config",
                appGamma.id to "Charlie Extend",
                appHidden.id to "Beta Tools",
            )

        val allSorted: List<ModuleDescriptor> =
            catalogBrowseModules(
                effectiveDrawerModules = drawer,
                effectiveHiddenModules = hidden,
                titleOf = { module -> titles.getValue(module.id) },
            )
        assertEquals(listOf(appBeta.id, appHidden.id, appGamma.id, appAlpha.id), allSorted.map { it.id })
    }

    @Test
    fun draftVisibilityAndNavMutationsUpdateSharedDraftCleanly() {
        val initialDraft =
            CatalogLayoutDraft(
                drawerModules = listOf(appAlpha, appBeta),
                hiddenModules = listOf(appHidden, appGamma),
                navModules = listOf(appAlpha),
            )

        val afterHide = applyVisibilityToDraft(initialDraft, moduleId = appBeta.id, visible = false)
        assertEquals(listOf(appAlpha.id), afterHide.drawerModules.map { it.id })
        assertTrue(afterHide.hiddenModules.any { it.id == appBeta.id })

        val afterShowHidden = applyVisibilityToDraft(afterHide, moduleId = appHidden.id, visible = true)
        assertEquals(listOf(appAlpha.id, appHidden.id), afterShowHidden.drawerModules.map { it.id })
        assertFalse(afterShowHidden.hiddenModules.any { it.id == appHidden.id })

        val mountSuccess =
            applyMountNavToDraft(current = initialDraft, moduleId = appBeta.id, limit = NAV_MODULE_LIMIT)
        val mounted = assertIs<DraftNavMountOutcome.Updated>(mountSuccess)
        assertEquals(listOf(appAlpha.id, appBeta.id), mounted.draft.navModules.map { it.id })

        val duplicateOutcome =
            applyMountNavToDraft(current = mounted.draft, moduleId = appBeta.id, limit = NAV_MODULE_LIMIT)
        assertEquals(NavMountResult.Duplicate, assertIs<DraftNavMountOutcome.Rejected>(duplicateOutcome).reason)

        val unmountableOutcome =
            applyMountNavToDraft(current = mounted.draft, moduleId = appGamma.id, limit = NAV_MODULE_LIMIT)
        assertEquals(
            NavMountResult.NotMountable,
            assertIs<DraftNavMountOutcome.Rejected>(unmountableOutcome).reason,
        )

        val unmounted = applyUnmountNavToDraft(current = mounted.draft, moduleId = appBeta.id)
        assertEquals(listOf(appAlpha.id), unmounted.navModules.map { it.id })
    }

    @Test
    fun orderHelpersAndDirtyComparisonWorkAcrossSharedDraft() {
        val savedDrawer: List<ModuleDescriptor> = listOf(appAlpha, appBeta)
        val savedHidden: List<ModuleDescriptor> = listOf(appHidden)
        val savedNav: List<ModuleDescriptor> = listOf(appAlpha)

        val sameDraft = CatalogLayoutDraft(savedDrawer, savedHidden, savedNav)
        assertFalse(sameDraft.hasChangesAgainst(savedDrawer, savedHidden, savedNav))

        val reorderedDrawer = reorderModulesByIds(savedDrawer, listOf(appBeta.id, appAlpha.id))
        assertEquals(listOf(appBeta.id, appAlpha.id), reorderedDrawer?.map { it.id })
        val dirtyDraft = sameDraft.copy(drawerModules = reorderedDrawer.orEmpty())
        assertTrue(dirtyDraft.hasChangesAgainst(savedDrawer, savedHidden, savedNav))

        assertNull(reorderModulesByIds(savedDrawer, listOf(appAlpha.id, appAlpha.id)))
        assertNull(moveModuleInListByDelta(savedDrawer, moduleId = appAlpha.id, delta = -1))
        assertEquals(
            listOf(appBeta.id, appAlpha.id),
            moveModuleInListByDelta(savedDrawer, moduleId = appBeta.id, delta = -1)?.map { it.id },
        )
    }

    @Test
    fun browseListPlacesBotSettingsBeforeModelConfigViaDefaultOrder() {
        val model = HomeTestModules.module(id = "model-config", group = AreaGroup.Configure)
        val bot = HomeTestModules.module(id = "maibot-settings", group = AreaGroup.Configure)
        val titles: Map<String, String> =
            mapOf(
                "model-config" to "模型管理",
                "maibot-settings" to "麦麦设置",
            )

        val allSorted: List<ModuleDescriptor> =
            catalogBrowseModules(
                effectiveDrawerModules = listOf(model, bot),
                effectiveHiddenModules = emptyList(),
                titleOf = { module -> titles.getValue(module.id) },
            )

        assertEquals(listOf("maibot-settings", "model-config"), allSorted.map { it.id })
    }
}
