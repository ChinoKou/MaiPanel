package io.github.chinokou.maipanel.core.ui.screenshot

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ColorImage
import coil3.ImageLoader
import coil3.test.FakeImageLoaderEngine
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.common.json.PrimitiveKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.hex.MaiHexView
import io.github.chinokou.maipanel.core.ui.json.JSON_ROOT_PATH
import io.github.chinokou.maipanel.core.ui.json.MaiJsonTestTags
import io.github.chinokou.maipanel.core.ui.json.MaiJsonTree
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MaiMediaView
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 内容组件的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * JSON 树、十六进制与图片响应各覆盖 compact 与 expanded 宽度。编辑器页面的截图在 `feature:expert`
 * 的请求编辑器页面上录制；JSON 树与图片的加载器由 `coil-test` 的假引擎提供。
 */
@RunWith(AndroidJUnit4::class)
class ContentScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactJsonTree() {
        captureJsonTree(name = "compact-zh/json-tree")
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedJsonTree() {
        captureJsonTree(name = "expanded-zh/json-tree")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactHexView() {
        capture(name = "compact-zh/hex") { MaiHexView(bytes = SAMPLE_BYTES) }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedHexView() {
        capture(name = "expanded-zh/hex") { MaiHexView(bytes = SAMPLE_BYTES) }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactInlineImage() {
        captureImage(name = "compact-zh/media")
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedInlineImage() {
        captureImage(name = "expanded-zh/media")
    }

    private fun captureJsonTree(name: String) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiJsonTree(root = SAMPLE_TREE, onCopy = { _, _ -> })
            }
        }
        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                Column(modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page)) {
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    private fun captureImage(name: String) {
        val engine: FakeImageLoaderEngine =
            FakeImageLoaderEngine
                .Builder()
                .intercept({ data -> data is ByteArray }, ColorImage(color = Color.rgb(42, 120, 200), width = 480, height = 270))
                .default(ColorImage(color = Color.GRAY, width = 480, height = 270))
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
                    Column(modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page)) {
                        MaiMediaView(
                            source = MediaSource.Inline(bytes = SAMPLE_BYTES, contentType = "image/png"),
                            onCopy = {},
                        )
                    }
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasContentDescription("图片"),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"
        private const val WAIT_TIMEOUT_MILLIS: Long = 10_000L

        private val SAMPLE_BYTES: ByteArray = "MaiPanel raw response bytes".encodeToByteArray()

        private val SAMPLE_TREE: MaiJsonNode =
            MaiJsonNode.Object(
                entries =
                    listOf(
                        MaiJsonNode.Object.Entry(
                            key = "status",
                            value = MaiJsonNode.Primitive(text = "ok", kind = PrimitiveKind.String),
                        ),
                        MaiJsonNode.Object.Entry(
                            key = "token",
                            value = MaiJsonNode.Primitive(text = "masked-value", kind = PrimitiveKind.String),
                        ),
                        MaiJsonNode.Object.Entry(
                            key = "items",
                            value =
                                MaiJsonNode.Array(
                                    items =
                                        listOf(
                                            MaiJsonNode.Primitive(text = "1", kind = PrimitiveKind.Number),
                                            MaiJsonNode.Primitive(text = "2", kind = PrimitiveKind.Number),
                                        ),
                                ),
                        ),
                    ),
            )
    }
}
