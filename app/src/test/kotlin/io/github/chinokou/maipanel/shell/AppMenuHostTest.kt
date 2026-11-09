package io.github.chinokou.maipanel.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 应用菜单的外壳行为（docs/ARCHITECTURE.md §10.2）。
 *
 * 菜单三个主条目固定为应用设置、实例管理、关于 MaiPanel，主界面底部另有退出登录；条目点击先收起抽屉再导航一次。宽度取
 * `min(320dp, 窗口宽度 - 56dp)`，外部始终保留可点击区域；字号 2.0 时按同一公式变窄并保持条目可点击。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class AppMenuHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var opened: String? = null
    private var menu: AppMenuController? = null

    @Test
    fun entriesAreTheThreeApplicationDestinations() {
        render()

        openMenu()

        composeRule.onNodeWithTag(drawerItem("app-settings")).assertIsDisplayed()
        composeRule.onNodeWithTag(drawerItem("instances")).assertIsDisplayed()
        composeRule.onNodeWithTag(drawerItem("about")).assertIsDisplayed()
    }

    @Test
    fun selectingAnEntryClosesTheMenuThenNavigates() {
        render()

        openMenu()
        composeRule.onNodeWithTag(drawerItem("instances")).performClick()
        composeRule.waitForIdle()

        assertEquals("instances", opened)
        composeRule.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed()
    }

    @Test
    fun drawerLeavesTheExternalAreaReachableAt360Dp() {
        render()

        openMenu()

        val drawer = composeRule.onNodeWithTag(DRAWER_TAG).getBoundsInRoot()
        assertEquals("360dp 窗口取窗口宽度的 3/4", 270f, drawer.right.value, 1f)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w320dp-h900dp-mdpi")
    fun drawerNarrowsAt320Dp() {
        render()

        openMenu()

        val drawer = composeRule.onNodeWithTag(DRAWER_TAG).getBoundsInRoot()
        assertEquals(240f, drawer.right.value, 1f)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi", fontScale = 2.0f)
    fun drawerKeepsEntriesClickableAtFontScaleTwo() {
        render()

        openMenu()

        val drawer = composeRule.onNodeWithTag(DRAWER_TAG).getBoundsInRoot()
        assertTrue("字号放大后仍保留外部区域：${drawer.right.value}", drawer.right.value <= 270f)
        composeRule.onNodeWithTag(drawerItem("about")).assertIsDisplayed()
    }

    @Test
    fun disabledMenuDoesNotOpen() {
        render(menuEnabled = false)

        openMenu()

        composeRule.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed()
    }

    @Test
    fun swipeGestureDoesNotOpenTheDrawer() {
        render()

        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed()
    }

    @Test
    fun tappingOutsideTheDrawerClosesIt() {
        render()

        openMenu()
        composeRule.onRoot().performTouchInput {
            click(Offset(x = width * 0.9f, y = height / 2f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed()
    }

    @Test
    fun logoutEntryIsShownAtTheBottomAndLogsOut() {
        var loggedOut: Boolean = false
        render(onLogout = { loggedOut = true })

        openMenu()
        composeRule.onNodeWithText("退出登录").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue("底部操作应退出登录", loggedOut)
        composeRule.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed()
    }

    private fun openMenu() {
        composeRule.runOnUiThread { menu?.open() }
        composeRule.waitForIdle()
    }

    private fun render(
        menuEnabled: Boolean = true,
        onLogout: (() -> Unit)? = null,
    ) {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false) {
                AppMenuHost(
                    selectedItem = null,
                    menuEnabled = menuEnabled,
                    onOpenSettings = { opened = "app-settings" },
                    onOpenProfiles = { opened = "instances" },
                    onOpenAbout = { opened = "about" },
                    onLogout = onLogout,
                ) {
                    MenuContent(onController = { controller -> menu = controller })
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun MenuContent(onController: (AppMenuController?) -> Unit) {
        onController(LocalAppMenu.current)
    }

    private companion object {
        private const val DRAWER_TAG: String = "mai-app-drawer"

        private fun drawerItem(id: String): String = "mai-app-drawer-item-$id"
    }
}
