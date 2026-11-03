package io.github.chinokou.maipanel.core.ui.secure

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 敏感剪贴板的标记（docs/ARCHITECTURE.md §9.2 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class SensitiveClipboardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(sdk = [33])
    fun marksClipAsSensitiveOnApi33() {
        assertClipboard(expectSensitive = true)
    }

    @Test
    @Config(sdk = [29])
    fun writesNoSensitiveExtraBelowApi33() {
        assertClipboard(expectSensitive = false)
    }

    private fun assertClipboard(expectSensitive: Boolean) {
        composeRule.setContent {
            val sensitiveClipboard: SensitiveClipboard = rememberSensitiveClipboard()
            LaunchedEffect(Unit) {
                sensitiveClipboard.copy(label = "访问令牌", text = "token-value")
            }
        }
        composeRule.waitForIdle()

        val context: Context = ApplicationProvider.getApplicationContext()
        val manager: ClipboardManager = checkNotNull(context.getSystemService(ClipboardManager::class.java))
        val clip: ClipData = checkNotNull(manager.primaryClip)
        assertEquals("访问令牌", clip.description.label?.toString())
        assertEquals("token-value", clip.getItemAt(0).text?.toString())
        if (expectSensitive) {
            assertEquals(true, clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        } else {
            assertNull(clip.description.extras)
        }
    }
}
