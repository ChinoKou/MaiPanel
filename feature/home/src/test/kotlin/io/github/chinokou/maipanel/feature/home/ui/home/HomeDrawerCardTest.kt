package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.TestModuleDestination
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 固定抽屉卡的行列排布与容量（docs/ARCHITECTURE.md §10.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class HomeDrawerCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class Recorded {
        var catalogClicks: Int = 0
        val openedModules: MutableList<Destination> = mutableListOf()
    }

    private val recorded = Recorded()

    private fun modules(count: Int): List<ModuleDescriptor> =
        (1..count).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }

    @Test
    fun fiveColumnsShowNineAppsAndMoreInTwoRows() {
        render(modules = modules(10))

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-9")).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-10")).assertDoesNotExist()
        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).assertIsDisplayed()

        val firstRowCell = composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-1")).getBoundsInRoot()
        val secondRowCell = composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-6")).getBoundsInRoot()
        assertEquals(firstRowCell.left.value, secondRowCell.left.value, 0.5f, "两行从同一列开始")
        assertEquals(
            (firstRowCell.right.value - firstRowCell.left.value).toDouble(),
            (secondRowCell.right.value - secondRowCell.left.value).toDouble(),
            0.5,
            "两行等宽",
        )
    }

    @Test
    fun fourColumnsShowSevenAppsAndMore() {
        render(modules = modules(8), widthDp = 300, columns = 4)

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-7")).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-8")).assertDoesNotExist()
        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).assertIsDisplayed()
    }

    @Test
    fun fontScaleTwoUsesFourColumnsWithSevenApps() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    Host {
                        HomeDrawerCard(
                            modules = modules(8),
                            columns = 4,
                            onOpenModule = { destination -> recorded.openedModules += destination },
                            onOpenCatalog = { recorded.catalogClicks += 1 },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-7")).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-8")).assertDoesNotExist()
        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).assertIsDisplayed()
    }

    @Test
    fun moreCellFollowsTheLastVisibleApp() {
        render(modules = modules(9))

        val lastApp = composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-9")).getBoundsInRoot()
        val more = composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).getBoundsInRoot()

        assertTrue(abs(lastApp.top.value - more.top.value) < 0.5f, "更多格与最后一个应用同一行")
        assertTrue(more.left.value > lastApp.left.value, "更多格排在可见应用之后")
    }

    @Test
    fun emptyAppsShowOnlyTheMoreCell() {
        render(modules = emptyList())

        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).assertIsDisplayed()
        assertTrue(
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
                .fetchSemanticsNodes()
                .isNotEmpty(),
            "只有更多格时抽屉卡仍然渲染",
        )
    }

    @Test
    fun rowsStayEquallyWideWithPlaceholders() {
        render(modules = modules(6))

        val firstRowCell = composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-1")).getBoundsInRoot()
        val secondRowCell = composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-6")).getBoundsInRoot()
        assertEquals(firstRowCell.left.value, secondRowCell.left.value, 0.5f)
        assertEquals(
            (firstRowCell.right.value - firstRowCell.left.value).toDouble(),
            (secondRowCell.right.value - secondRowCell.left.value).toDouble(),
            0.5,
            "占位格保证两行等宽",
        )
    }

    @Test
    fun callbacksFireForAppsAndMore() {
        render(modules = modules(2))

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-2")).performClick()
        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<Destination>(TestModuleDestination("module-2")), recorded.openedModules)
        assertEquals(1, recorded.catalogClicks)
    }

    @Test
    fun cardDoesNotNestAScrollableContainer() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(5), modifier = Modifier.width(360.dp)) {
                    item {
                        HomeDrawerCard(
                            modules = modules(8),
                            columns = 5,
                            onOpenModule = { destination -> recorded.openedModules += destination },
                            onOpenCatalog = { recorded.catalogClicks += 1 },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val scrollables: Int =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .fetchSemanticsNodes()
                .size

        assertEquals(1, scrollables, "抽屉卡内部不嵌套惰性容器")
    }

    private fun render(
        modules: List<ModuleDescriptor>,
        widthDp: Int = 360,
        columns: Int = 5,
    ) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                Host(widthDp = widthDp) {
                    HomeDrawerCard(
                        modules = modules,
                        columns = columns,
                        onOpenModule = { destination -> recorded.openedModules += destination },
                        onOpenCatalog = { recorded.catalogClicks += 1 },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Host(
        widthDp: Int = 360,
        content: @Composable () -> Unit,
    ) {
        androidx.compose.foundation.layout
            .Box(modifier = Modifier.width(widthDp.dp)) { content() }
    }
}
