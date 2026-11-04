package io.github.chinokou.maipanel.feature.overview.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.system.PluginUpdateStatus
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.overview.OverviewTestAreas
import io.github.chinokou.maipanel.feature.overview.domain.IncompatiblePlugin
import io.github.chinokou.maipanel.feature.overview.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.overview.ui.overview.AreaGroupAreas
import io.github.chinokou.maipanel.feature.overview.ui.overview.CompatibilityUi
import io.github.chinokou.maipanel.feature.overview.ui.overview.OverviewCallbacks
import io.github.chinokou.maipanel.feature.overview.ui.overview.OverviewScreen
import io.github.chinokou.maipanel.feature.overview.ui.overview.OverviewSheet
import io.github.chinokou.maipanel.feature.overview.ui.overview.OverviewUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

/**
 * 概览的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖 compact、medium、expanded 三档宽度的内容页，浅色与深色主题，部分可用状态与公告详情面板，
 * 共 8 张。
 */
@RunWith(AndroidJUnit4::class)
class OverviewScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightOverview() {
        capture(darkTheme = false, name = "compact-light/overview") { OverviewSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkOverview() {
        capture(darkTheme = true, name = "compact-dark/overview") { OverviewSample() }
    }

    @Test
    @Config(qualifiers = MEDIUM_QUALIFIERS)
    fun mediumLightOverview() {
        capture(darkTheme = false, name = "medium-light/overview") { OverviewSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightOverview() {
        capture(darkTheme = false, name = "expanded-light/overview") { OverviewSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkOverview() {
        capture(darkTheme = true, name = "expanded-dark/overview") { OverviewSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightPartial() {
        capture(darkTheme = false, name = "compact-light/partial") { OverviewSample(partial = true) }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightNewsDetail() {
        capture(
            darkTheme = false,
            name = "compact-light/news-detail",
            awaitText = "本次更新补充了概览页所需的状态接口",
        ) {
            OverviewSample(sheet = OverviewSheet.NewsDetail(entry = NEWS.first()))
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightUpdateNotice() {
        capture(
            darkTheme = false,
            name = "expanded-light/update-notice",
            awaitText = "概览页显示实例状态与公告",
        ) {
            OverviewSample(sheet = OverviewSheet.UpdateNoticeDetail)
        }
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        awaitText: String? = null,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            Host(darkTheme = darkTheme) { content() }
        }
        if (awaitText == null) {
            composeRule.waitForIdle()
        } else {
            // Markdown 的解析是异步的；等待正文出现后截图，基线不依赖解析与截图的先后。
            composeRule.waitUntil(timeoutMillis = MARKDOWN_TIMEOUT_MILLIS) {
                composeRule
                    .onAllNodesWithText(awaitText, substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        val linkOpener: LinkOpener = remember { FakeLinkOpener(result = LinkResult.Opened) }
        CompositionLocalProvider(
            LocalUnlockGate provides FakeUnlockGate(result = true),
            LocalLinkOpener provides linkOpener,
        ) {
            MaiTheme(darkTheme = darkTheme, dynamicColor = false) {
                content()
            }
        }
    }

    @Composable
    private fun OverviewSample(
        partial: Boolean = false,
        sheet: OverviewSheet? = null,
    ) {
        OverviewScreen(
            state = sampleState(partial = partial, sheet = sheet),
            callbacks = SAMPLE_CALLBACKS,
            modifier = Modifier,
        )
    }

    private fun sampleState(
        partial: Boolean,
        sheet: OverviewSheet?,
    ): OverviewUiState =
        OverviewUiState(
            status =
                ContentState.Content(
                    InstanceStatus(
                        running = true,
                        uptime = Duration.ofHours(26).plusMinutes(12),
                        version = "1.2.4",
                        startedAt = Instant.parse("2026-11-03T00:12:45Z"),
                    ),
                ),
            compatibility =
                CompatibilityUi(
                    verified = true,
                    minSupported = "1.2.0",
                    maxSupported = "1.2.4",
                ),
            news =
                if (partial) {
                    ContentState.Content(
                        value = NEWS,
                        partialErrors = listOf(ApiError.Http(request = NEWS_REQUEST, status = 502, message = "资讯服务返回 HTTP 503")),
                    )
                } else {
                    ContentState.Content(NEWS)
                },
            updateNotice = ContentState.Content(UPDATE_NOTICE),
            pinnedAreas = PINNED_AREAS,
            availableGroups = AVAILABLE_GROUPS,
            sheet = sheet,
            sheetExpanded = sheet != null,
        )

    private companion object {
        private const val COMPACT_QUALIFIERS: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val MEDIUM_QUALIFIERS: String = "zh-rCN-w700dp-h900dp-mdpi"
        private const val EXPANDED_QUALIFIERS: String = "zh-rCN-w1280dp-h900dp-mdpi"

        private const val MARKDOWN_TIMEOUT_MILLIS: Long = 5_000L

        private val NEWS_REQUEST: RequestSummary =
            RequestSummary(method = "GET", pathTemplate = "/api/webui/news")

        private val NEWS: List<NewsEntry> =
            listOf(
                NewsEntry(
                    id = "release",
                    title = "主程序 1.2.4 发布",
                    summary = "概览页所需的状态接口已就绪。",
                    content =
                        "# 主程序 1.2.4 发布\n\n" +
                            "本次更新补充了概览页所需的状态接口，并修复了若干问题。\n\n" +
                            "## 新增\n\n- 实例状态与公告\n- 版本更新提示\n\n" +
                            "## 修复\n\n- 部分插件无法加载的问题\n\n" +
                            "![更新示意图](https://example.com/news-cover.png)\n\n" +
                            "详见[更新日志](changelog_dev.md)。",
                    url = "https://example.com/news/release",
                    source = "官方公告",
                    publishedAt = Instant.parse("2026-10-31T04:00:00Z"),
                    pinned = true,
                ),
                NewsEntry(
                    id = "maintenance",
                    title = "服务维护通知",
                    summary = "本周日凌晨进行服务维护。",
                    content = "",
                    url = "",
                    source = "官方公告",
                    publishedAt = null,
                    pinned = false,
                ),
            )

        private val UPDATE_NOTICE: UpdateNotice =
            UpdateNotice(
                currentVersion = "1.2.4",
                fromVersion = "1.2.3",
                versions = listOf("1.2.4", "1.2.3"),
                content =
                    "# 麦麦已从 v1.2.3 更新到 v1.2.4\n\n" +
                        "## 新增\n\n- 概览页显示实例状态与公告\n\n" +
                        "## 修复\n\n- 部分插件无法加载的问题\n\n" +
                        "[完整更新日志](changelog_dev.md)",
                incompatiblePlugins =
                    listOf(
                        IncompatiblePlugin(
                            pluginId = "sample_plugin",
                            name = "示例插件",
                            installedVersion = "0.9.0",
                            hostMinVersion = "1.2.0",
                            hostMaxVersion = "1.2.3",
                            updateStatus = PluginUpdateStatus.Available,
                            updateVersion = "1.0.0",
                        ),
                    ),
            )

        private val PINNED_AREAS =
            listOf(OverviewTestAreas.system, OverviewTestAreas.monitor)

        private val AVAILABLE_GROUPS =
            listOf(
                AreaGroupAreas(
                    group = AreaGroup.Run,
                    areas = listOf(OverviewTestAreas.system, OverviewTestAreas.monitor),
                ),
                AreaGroupAreas(
                    group = AreaGroup.Configure,
                    areas = listOf(OverviewTestAreas.config),
                ),
            )

        private val SAMPLE_CALLBACKS: OverviewCallbacks =
            OverviewCallbacks(
                onRefresh = {},
                onRefreshUpdateNotice = {},
                onOpenNews = {},
                onOpenUpdateNotice = {},
                onOpenPinnedPicker = {},
                onTogglePinned = {},
                onAcknowledge = {},
                onDismissAcknowledge = {},
                onSheetExpandedChange = {},
                onDismissSheet = {},
                onOpenArea = {},
                onLinkResult = {},
                onDismissLinkFeedback = {},
                onViewRawData = {},
            )
    }
}
