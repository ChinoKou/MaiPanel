package io.github.chinokou.maipanel.feature.connection.ui.credential

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 凭证展示页的复制与"已保存"（docs/ARCHITECTURE.md §9.2 第 1、2 条）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class CredentialRevealTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tokenIsShownOnce() {
        composeRule.setContent {
            MaiPreviewSurface {
                CredentialReveal(secret = Secret.of(TOKEN), profileName = "家里", onSaved = {}, onDismiss = {})
            }
        }

        composeRule.onNodeWithText(TOKEN).assertIsDisplayed()
    }

    @Test
    fun copyWritesSensitiveClipboardEntry() {
        composeRule.setContent {
            MaiPreviewSurface {
                CredentialReveal(secret = Secret.of(TOKEN), profileName = "家里", onSaved = {}, onDismiss = {})
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.CREDENTIAL_COPY).performClick()
        composeRule.waitForIdle()

        val clipboard: ClipboardManager =
            ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)
        val clip = clipboard.primaryClip ?: error("复制后剪贴板应有内容")
        assertEquals(TOKEN, clip.getItemAt(0).text?.toString(), "复制的应为令牌原值")
        assertTrue(
            clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true,
            "凭证应标记为敏感内容",
        )
    }

    @Test
    fun savedActionIsReported() {
        var saved: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                CredentialReveal(secret = Secret.of(TOKEN), profileName = "家里", onSaved = { saved = true }, onDismiss = {})
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.CREDENTIAL_SAVED).performClick()

        assertTrue(saved, "点击已保存应通知调用方清除展示值")
    }

    private companion object {
        private const val TOKEN: String = "3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"
    }
}
