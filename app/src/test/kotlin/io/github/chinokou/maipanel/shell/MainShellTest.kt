package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 外壳的导航与搜索入口（docs/ARCHITECTURE.md §10.2、§10.3、§11.3）。
 *
 * 首页是唯一的顶层；顶层内的页面压进同一条 back stack，返回与 `popToStart` 都回到首页根页面。
 * 未验证提示条出现时在首页内容之上，搜索覆盖层由外壳持有、页面只调用打开。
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
        composeRule.onNodeWithText("公告").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("module-news").assertIsDisplayed()
    }

    private fun render(unverified: Boolean = false) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                MainShell(
                    profile = testProfile(),
                    sessionId = "session-1",
                    installers = setOf(probeInstaller()),
                    modules = testModules,
                    unverified = unverified,
                    appViewModel = appViewModel,
                    dispatchers = DefaultAppDispatchers,
                )
            }
        }
        composeRule.waitForIdle()
    }
}
