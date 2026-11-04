package io.github.chinokou.maipanel.core.ui.markdown

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Markdown 渲染的行为（docs/ARCHITECTURE.md §11.6 第 10 条）。
 *
 * 解析是异步的（`LocalInspectionMode` 为 false），每个用例先等待内容出现再断言。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiMarkdownTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun standaloneImageShowsAltTextInsteadOfImage() {
        setMarkdown(content = "![更新示意图](https://example.com/update.png)")

        waitForText(text = "图片：更新示意图")

        composeRule.onNodeWithText("图片：更新示意图").assertExists()
        assertTrue(
            "独立成段的图片不应渲染图片节点",
            composeRule.onAllNodesWithContentDescription("更新示意图").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun inlineImageIsNotRendered() {
        setMarkdown(content = "开头 ![行内示意图](https://example.com/inline.png) 结尾")

        waitForText(text = "开头", substring = true)

        assertTrue(
            "行内图片不应显示替代文字",
            composeRule.onAllNodesWithText("图片：行内示意图").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "行内图片不应渲染图片节点",
            composeRule.onAllNodesWithContentDescription("行内示意图").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun httpsLinkGoesToTheLinkOpener() {
        val opener: FakeLinkOpener = FakeLinkOpener(result = LinkResult.Opened)
        val results: MutableList<LinkResult> = mutableListOf()
        setMarkdown(
            content = "[官方文档](https://example.com/docs)",
            opener = opener,
            onLinkResult = { result -> results += result },
        )
        waitForText(text = "官方文档")

        composeRule.onNodeWithText("官方文档").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("https://example.com/docs"), opener.opened)
        assertTrue("打开成功不产生提示", results.isEmpty())
    }

    @Test
    fun relativeLinkIsReportedWithoutTheLinkOpener() {
        val opener: FakeLinkOpener = FakeLinkOpener(result = LinkResult.Opened)
        val results: MutableList<LinkResult> = mutableListOf()
        setMarkdown(
            content = "[更新日志](changelog_dev.md)",
            opener = opener,
            onLinkResult = { result -> results += result },
        )
        waitForText(text = "更新日志")

        composeRule.onNodeWithText("更新日志").performClick()
        composeRule.waitForIdle()

        assertTrue("相对链接不经过 LinkOpener", opener.opened.isEmpty())
        assertEquals(listOf(LinkResult.Unsupported), results)
    }

    @Test
    fun failedLinkResultIsReported() {
        val opener: FakeLinkOpener = FakeLinkOpener(result = LinkResult.NoBrowser)
        val results: MutableList<LinkResult> = mutableListOf()
        setMarkdown(
            content = "[官方文档](https://example.com/docs)",
            opener = opener,
            onLinkResult = { result -> results += result },
        )
        waitForText(text = "官方文档")

        composeRule.onNodeWithText("官方文档").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("https://example.com/docs"), opener.opened)
        assertEquals(listOf(LinkResult.NoBrowser), results)
    }

    private fun setMarkdown(
        content: String,
        opener: FakeLinkOpener = FakeLinkOpener(result = LinkResult.Opened),
        onLinkResult: (LinkResult) -> Unit = {},
    ) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                CompositionLocalProvider(LocalLinkOpener provides opener) {
                    MaiMarkdown(content = content, onLinkResult = onLinkResult)
                }
            }
        }
    }

    private fun waitForText(
        text: String,
        substring: Boolean = false,
    ) {
        composeRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            composeRule
                .onAllNodesWithText(text = text, substring = substring)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private companion object {
        private const val TIMEOUT_MILLIS: Long = 5_000L
    }
}
