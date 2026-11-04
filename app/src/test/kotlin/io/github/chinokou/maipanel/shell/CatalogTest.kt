package io.github.chinokou.maipanel.shell

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 功能目录与 expanded 抽屉（docs/ARCHITECTURE.md §10.2）。
 *
 * 分组按固定顺序、组内按本地化标题排序；expanded 宽度的抽屉直接列出区域条目，当前区域按功能目录
 * 栈顶高亮。
 */
@RunWith(AndroidJUnit4::class)
class CatalogTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appViewModel = AppViewModel()

    private val installer = probeInstaller()

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun areaGroupsFollowFixedOrderAndLocalizedTitles() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val groups = orderedAreaGroups(areas = testAreas) { area -> context.getString(area.title) }

        assertEquals(listOf(AreaGroup.Run, AreaGroup.Configure), groups.map { group -> group.group })
        assertEquals(
            listOf("公告", "关于"),
            groups.first().areas.map { area -> context.getString(area.title) },
        )
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun catalogPageListsAreasAndOpensSelectedArea() {
        renderMainShell()
        composeRule.onNodeWithText("功能目录").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("运行").assertIsDisplayed()
        composeRule.onNodeWithText("配置").assertIsDisplayed()
        composeRule.onNodeWithText("公告").assertIsDisplayed()

        composeRule.onNodeWithText("公告").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("area-news").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun expandedDrawerListsAreasAndHighlightsCurrentArea() {
        renderMainShell()
        composeRule.onNodeWithText("公告").assertIsDisplayed()
        composeRule.onNodeWithText("关于").assertIsDisplayed()
        composeRule.onNodeWithText("实例管理").assertIsDisplayed()

        composeRule.onNodeWithText("公告").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("area-news").assertIsDisplayed()
        composeRule.onAllNodesWithText("公告").filterToOne(isSelected()).assertIsSelected()
    }

    private fun renderMainShell() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MainShell(
                    profile = testProfile(),
                    sessionId = "session-1",
                    installers = setOf(installer),
                    areas = testAreas,
                    unverified = false,
                    appViewModel = appViewModel,
                    dispatchers = DefaultAppDispatchers,
                )
            }
        }
        composeRule.waitForIdle()
    }
}
