package io.github.chinokou.maipanel.core.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ColorImage
import coil3.ImageLoader
import coil3.request.bitmapConfig
import coil3.test.FakeImageLoaderEngine
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 媒体查看（docs/ARCHITECTURE.md §11.6 第 11 条）。
 *
 * 内联图片经 [LocalMaiImageLoader] 注入的加载器解码；无法解码时显示占位与原因。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiMediaViewTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun inlineImageIsDrawnByTheInjectedLoader() {
        val engine: FakeImageLoaderEngine =
            FakeImageLoaderEngine
                .Builder()
                .intercept({ data -> data is ByteArray }, ColorImage(color = Color.RED, width = 64, height = 64))
                .default(ColorImage(color = Color.BLUE, width = 64, height = 64))
                .build()
        val loader: MaiImageLoader =
            MaiImageLoader(
                ImageLoader
                    .Builder(context)
                    .components { add(engine) }
                    .build(),
            )

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalMaiImageLoader provides loader) {
                    MaiMediaView(
                        source = MediaSource.Inline(bytes = byteArrayOf(1, 2, 3), contentType = "image/png"),
                        onCopy = {},
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodes(hasContentDescription("图片")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("图片").assertExists()
        composeRule.onNodeWithText("无法显示这张图片").assertDoesNotExist()
        composeRule.onNodeWithText("复制图片字节").assertExists()
    }

    @Test
    fun invalidBytesShowPlaceholderWithReason() {
        val loader: MaiImageLoader =
            MaiImageLoader(
                ImageLoader
                    .Builder(context)
                    .bitmapConfig(Bitmap.Config.ARGB_8888)
                    .build(),
            )

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalMaiImageLoader provides loader) {
                    MaiMediaView(
                        source = MediaSource.Inline(bytes = byteArrayOf(0, 1, 2, 3), contentType = "image/png"),
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodes(hasText("无法显示这张图片")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("无法显示这张图片").assertExists()
    }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 10_000L
    }
}
