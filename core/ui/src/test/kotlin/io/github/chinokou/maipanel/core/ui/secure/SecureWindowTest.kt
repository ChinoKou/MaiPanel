package io.github.chinokou.maipanel.core.ui.secure

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 窗口 `FLAG_SECURE` 的共享计数（docs/ARCHITECTURE.md §9.2、§11.6 第 12 条）。 */
@RunWith(AndroidJUnit4::class)
class SecureWindowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun flagStaysUntilLastSecureWindowLeaves() {
        var window: Window? = null
        var showOuter: Boolean by mutableStateOf(true)
        var showInner: Boolean by mutableStateOf(true)
        composeRule.setContent {
            window = LocalActivity.current?.window
            MaiTheme(dynamicColor = false) {
                ProvideSecureWindow {
                    if (showOuter) {
                        SecureWindow { MaiText(text = "外层页面") }
                    }
                    if (showInner) {
                        SecureWindow { MaiText(text = "内层页面") }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertSecureFlag(checkNotNull(window), expected = true)

        composeRule.runOnIdle { showInner = false }
        composeRule.waitForIdle()
        assertSecureFlag(checkNotNull(window), expected = true)

        composeRule.runOnIdle { showOuter = false }
        composeRule.waitForIdle()
        assertSecureFlag(checkNotNull(window), expected = false)
    }

    @Test
    fun singleWindowSetsAndClearsFlag() {
        var window: Window? = null
        var show: Boolean by mutableStateOf(true)
        composeRule.setContent {
            window = LocalActivity.current?.window
            MaiTheme(dynamicColor = false) {
                ProvideSecureWindow {
                    if (show) {
                        SecureWindow { MaiText(text = "凭证页面") }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertSecureFlag(checkNotNull(window), expected = true)

        composeRule.runOnIdle { show = false }
        composeRule.waitForIdle()
        assertSecureFlag(checkNotNull(window), expected = false)
    }

    @Test
    fun missingControllerThrowsIllegalStateException() {
        assertThrows(IllegalStateException::class.java) {
            composeRule.setContent {
                MaiTheme(dynamicColor = false) {
                    SecureWindow { MaiText(text = "无控制器") }
                }
            }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun previewModeShowsContentWithoutController() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    SecureWindow { MaiText(text = "预览内容") }
                }
            }
        }

        composeRule.onNodeWithText("预览内容").assertIsDisplayed()
    }

    private fun assertSecureFlag(
        window: Window,
        expected: Boolean,
    ) {
        val hasFlag: Boolean = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        if (expected) {
            assertTrue("窗口应设置 FLAG_SECURE", hasFlag)
        } else {
            assertFalse("窗口不应再设置 FLAG_SECURE", hasFlag)
        }
    }
}
