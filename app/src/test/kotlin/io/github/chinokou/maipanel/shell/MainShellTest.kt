package io.github.chinokou.maipanel.shell

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 外壳的导航、全部应用页与编辑小组件面板（docs/ARCHITECTURE.md §10.2、§10.3、§11.3）。
 *
 * 首页与底栏挂载的模块是顶层；顶层内的页面压进同一条 back stack，返回与 `popToStart` 都回到当前
 * 顶层的根页面。底栏用当前顶层表达选中，模块进入子页面后底栏仍然高亮；卸载当前顶层后回到首页。
 * wide 宽度由常驻侧导航列出首页、全部模块与"全部应用"入口，编辑小组件面板由首页入口打开并以浮层呈现。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class MainShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appViewModel: AppViewModel = AppViewModel()

    @Test
    fun systemBackReturnsFromChildToHome() {
        render()
        composeRule.onNodeWithText("home-page").assertIsDisplayed()

        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
    }

    @Test
    fun popToStartReturnsToHomeRoot() {
        render()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertIsDisplayed()

        composeRule.onNodeWithText("回到首页").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNodeWithText("child-page").assertDoesNotExist()
    }

    @Test
    fun unverifiedBannerIsShownAboveHome() {
        render(unverified = true)

        composeRule.onNodeWithText("版本未经验证").assertIsDisplayed()
        composeRule.onNodeWithText("home-page").assertIsDisplayed()
    }

    @Test
    fun searchOverlayOpensFromHomeAndSelectsModule() {
        render()

        composeRule.onNodeWithText("搜索").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(newsTitle()).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("module-news").assertIsDisplayed()
    }

    @Test
    fun unmountedModuleOpensAsOrdinaryPage() {
        render(navModules = emptyList())

        composeRule.onNodeWithText("搜索").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(newsTitle()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("module-news").assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
    }

    @Test
    fun bottomBarSwitchesBetweenTopLevels() {
        render()

        composeRule.onNodeWithText(newsLabel()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("module-news").assertIsDisplayed()
        composeRule.onNode(hasText(newsLabel()) and isSelected()).assertIsDisplayed()

        composeRule.onNodeWithText("首页").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNode(hasText("首页") and isSelected()).assertIsDisplayed()

        composeRule.onNodeWithText(newsLabel()).performClick()
        composeRule.waitForIdle()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNode(hasText("首页") and isSelected()).assertIsDisplayed()
    }

    @Test
    fun childPageHidesTheMainNavigation() {
        render()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertIsDisplayed()

        // 主导航只在顶层根页面出现：二级页面占满区域，选中状态随导航一起隐藏。
        composeRule.onNode(hasText("首页") and isSelected()).assertDoesNotExist()
    }

    @Test
    fun unmountingTheCurrentTopLevelReturnsToHome() {
        var navModules: List<ModuleDescriptor> by mutableStateOf(testNavModules)
        render(navModulesProvider = { navModules })

        composeRule.onNodeWithText(newsLabel()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("module-news").assertIsDisplayed()

        composeRule.runOnIdle { navModules = emptyList() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNodeWithText("module-news").assertDoesNotExist()
        composeRule.onNodeWithText(newsLabel()).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun wideSideNavigationMarksTheModuleOnce() {
        render()

        composeRule.onNodeWithText(newsTitle()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("module-news").assertIsDisplayed()

        composeRule.onAllNodes(hasText(newsTitle()) and isSelected()).assertCountEquals(1)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun wideSideNavigationLastRowOpensTheAllAppsPage() {
        render()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.shell_nav_all_apps)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("catalog-page").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun wideSideNavigationKeepsOneSelectionAndReturnsToTheModuleRoot() {
        render()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.shell_nav_all_apps)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("catalog-page").assertIsDisplayed()
        composeRule.onAllNodes(isSelected()).assertCountEquals(1)

        composeRule.onNodeWithText(newsTitle()).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("module-news").assertIsDisplayed()
        composeRule.onAllNodes(isSelected()).assertCountEquals(1)

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("catalog-page").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun shrinkingTheWindowKeepsTheSameContent() {
        var widthDp: Int by mutableStateOf(1280)
        render(windowWidthDp = { widthDp })
        composeRule.onNodeWithText("home-page").assertIsDisplayed()

        widthDp = 360
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun growingTheWindowKeepsTheSameContent() {
        var widthDp: Int by mutableStateOf(360)
        render(windowWidthDp = { widthDp })
        composeRule.onNodeWithText("home-page").assertIsDisplayed()

        widthDp = 1280
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun wideWindowsShowTheWidgetPanelOnTheRightSide() {
        render()

        composeRule.onNodeWithText("编辑小组件").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("cards-page").assertIsDisplayed()
        val bounds = composeRule.onNodeWithText("cards-page").getBoundsInRoot()

        assertTrue("宽窗口的面板贴在右侧", bounds.left.value >= 800f)
    }

    @Test
    fun homeWidgetPanelOpensAsOverlayAndSystemBackReturnsToHome() {
        render()

        composeRule.onNodeWithText("编辑小组件").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("cards-page").assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        // 系统返回由浮层消费：首页的返回记录没有被弹出，再前进仍进入首页的子页面。
        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertIsDisplayed()
    }

    @Test
    fun millenniumBottomSheetUsesTheHeatGrilleHandle() {
        render(themeStyle = MaiThemeStyle.Millennium)

        composeRule.onNodeWithText("编辑小组件").performClick()
        composeRule.waitForIdle()

        val handleDescription: String =
            composeRule.activity.getString(io.github.chinokou.maipanel.core.designsystem.R.string.mai_bottom_sheet_handle)
        val handles =
            composeRule
                .onAllNodes(hasContentDescription(handleDescription))
                .fetchSemanticsNodes()
        assertTrue("导航底部面板应当带散热栅格手柄", handles.isNotEmpty())
    }

    @Test
    fun originalBottomSheetUsesTheMaterialHandle() {
        render(themeStyle = MaiThemeStyle.Original)

        composeRule.onNodeWithText("编辑小组件").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("cards-page").assertIsDisplayed()

        val handleDescription: String =
            composeRule.activity.getString(io.github.chinokou.maipanel.core.designsystem.R.string.mai_bottom_sheet_handle)
        composeRule
            .onAllNodes(hasContentDescription(handleDescription))
            .assertCountEquals(0)
    }

    @Test
    fun bottomBarLabelsAreNotShownWithASingleTopLevel() {
        render(navModules = emptyList())

        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onAllNodesWithText("首页").assertCountEquals(0)
    }

    private fun render(
        unverified: Boolean = false,
        navModules: List<ModuleDescriptor> = testNavModules,
        navModulesProvider: () -> List<ModuleDescriptor> = { navModules },
        themeStyle: MaiThemeStyle = MaiThemeStyle.Original,
        windowWidthDp: (() -> Int)? = null,
    ) {
        composeRule.setContent {
            val shell: @Composable () -> Unit = {
                MaiTheme(style = themeStyle, darkTheme = false, dynamicColor = false) {
                    MainShell(
                        profile = testProfile(),
                        sessionId = "session-1",
                        installers = setOf(probeInstaller()),
                        modules = testModules,
                        navModules = navModulesProvider(),
                        unverified = unverified,
                        appViewModel = appViewModel,
                        dispatchers = DefaultAppDispatchers,
                        themeStyle = themeStyle,
                    )
                }
            }
            if (windowWidthDp == null) {
                shell()
            } else {
                val widthDp: Int = windowWidthDp()
                val base: Configuration = LocalConfiguration.current
                val configuration: Configuration =
                    remember(base, widthDp) {
                        Configuration(base).apply {
                            screenWidthDp = widthDp
                            smallestScreenWidthDp = widthDp
                        }
                    }
                CompositionLocalProvider(LocalConfiguration provides configuration) { shell() }
            }
        }
        composeRule.waitForIdle()
    }

    private fun newsLabel(): String = composeRule.activity.getString(R.string.test_module_news_short_title)

    private fun newsTitle(): String = composeRule.activity.getString(R.string.test_module_news_title)
}
