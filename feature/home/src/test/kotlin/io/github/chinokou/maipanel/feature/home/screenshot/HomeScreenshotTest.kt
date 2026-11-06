package io.github.chinokou.maipanel.feature.home.screenshot

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.HomeCardSpan
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.IncompatiblePlugin
import io.github.chinokou.maipanel.feature.home.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeState
import io.github.chinokou.maipanel.feature.home.testCard
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import io.github.chinokou.maipanel.feature.home.ui.cards.CompatibilityCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.CompatibilityCardState
import io.github.chinokou.maipanel.feature.home.ui.cards.HomeCardsCallbacks
import io.github.chinokou.maipanel.feature.home.ui.cards.HomeCardsSheet
import io.github.chinokou.maipanel.feature.home.ui.cards.HomeCardsUiState
import io.github.chinokou.maipanel.feature.home.ui.cards.InstanceStatusCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.NewsCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.UpdateNoticeCardContent
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogCallbacks
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogScreen
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogUiState
import io.github.chinokou.maipanel.feature.home.ui.home.HomeCallbacks
import io.github.chinokou.maipanel.feature.home.ui.home.HomeConnection
import io.github.chinokou.maipanel.feature.home.ui.home.HomeScreen
import io.github.chinokou.maipanel.feature.home.ui.home.HomeUiState
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationDetailCallbacks
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationDetailScreen
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationDetailUiState
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationsCallbacks
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationsScreen
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

/**
 * 首页、抽屉卡、编辑小组件面板、全部应用页与通知的截图基线
 * （docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖 compact、medium、expanded 三种宽度，浅色与深色，中文与英文，字号 2.0 下的 4 列，小组件状态
 * 与编辑小组件面板；全部应用页的三段各有独立画面。
 */
@RunWith(AndroidJUnit4::class)
class HomeScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactLightHome() {
        capture(darkTheme = false, name = "compact-zh/home-light") { HomeSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactDarkHome() {
        capture(darkTheme = true, name = "compact-zh/home-dark") { HomeSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun compactEnglishHome() {
        capture(darkTheme = false, name = "compact-en/home") { HomeSample() }
    }

    @Test
    @Config(qualifiers = MEDIUM_ZH)
    fun mediumHome() {
        capture(darkTheme = false, name = "medium-zh/home") { HomeSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedHome() {
        capture(darkTheme = false, name = "expanded-zh/home") { HomeSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactHomeFontScale() {
        capture(darkTheme = false, name = "compact-zh/home-font-scale") {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                HomeSample()
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactHomeCardEntry() {
        capture(
            darkTheme = false,
            name = "compact-zh/home-card-entry",
            assertions = {
                composeRule.onNodeWithTag(HomeTestTags.CARD_ENTRY).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_card_entry_title)).assertIsDisplayed()
            },
        ) {
            HomeScreen(
                state =
                    HomeUiState(
                        moduleOrder = HomeTestModules.four,
                        instanceName = "本地实例",
                        connection = HomeConnection.Connected,
                    ),
                callbacks = sampleCallbacks(),
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactCardStates() {
        capture(darkTheme = false, name = "compact-zh/home-cards-states") {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                InstanceStatusCardContent(state = ContentState.Loading, onRetry = {}, onViewRawData = null)
                InstanceStatusCardContent(
                    state =
                        ContentState.Failed(
                            ApiError.Network(
                                request = RequestSummary(method = "GET", pathTemplate = "/api/webui/system/status"),
                                failure = NetworkFailure.Timeout,
                            ),
                        ),
                    onRetry = {},
                    onViewRawData = {},
                )
                CompatibilityCardContent(
                    state = CompatibilityCardState(verified = true, minSupported = "1.2.0", maxSupported = "1.2.4"),
                )
                NewsCardContent(
                    state = ContentState.Content(sampleNews()),
                    onRetry = {},
                    onViewRawData = null,
                    onOpenNotice = {},
                    onOpenAll = {},
                )
                UpdateNoticeCardContent(
                    notice = ContentState.Empty,
                    onRetry = {},
                    onViewRawData = null,
                    onOpenDetail = {},
                )
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactWidgetPanel() {
        capture(
            darkTheme = false,
            name = "compact-zh/home-cards-sheet",
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_cards_section_visible)).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_cards_section_hidden)).assertIsDisplayed()
            },
        ) {
            WidgetPanelSample()
        }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun compactEnglishWidgetPanel() {
        capture(darkTheme = false, name = "compact-en/home-cards-sheet") { WidgetPanelSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactNotifications() {
        capture(darkTheme = false, name = "compact-zh/notifications") {
            NotificationsScreen(
                state =
                    NotificationsUiState(
                        news = ContentState.Content(sampleNews()),
                        updateNotice =
                            UpdateNoticeState(
                                notice = ContentState.Content(sampleUpdateNotice()),
                                acknowledge = SubmitState.Idle,
                            ),
                    ),
                callbacks =
                    NotificationsCallbacks(
                        onBack = {},
                        onOpenNotice = {},
                        onRetry = {},
                        onViewRawData = {},
                    ),
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactNotificationDetail() {
        capture(darkTheme = false, name = "compact-zh/notification-detail") {
            NotificationDetailScreen(
                state =
                    NotificationDetailUiState(
                        noticeId = "update-notice",
                        news = ContentState.Content(sampleNews()),
                        updateNotice = UpdateNoticeState(notice = ContentState.Content(sampleUpdateNotice())),
                    ),
                callbacks =
                    NotificationDetailCallbacks(
                        onBack = {},
                        onAcknowledge = {},
                        onDismissAcknowledge = {},
                        onRetry = {},
                        onViewRawData = {},
                    ),
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactModuleCatalogTop() {
        captureCatalog(
            name = "compact-zh/module-catalog-top",
            state = sampleCatalogState(),
            scrollToIndex = 0,
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_apps)).assertIsDisplayed()
            },
        )
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactModuleCatalogBottomBar() {
        captureCatalog(
            name = "compact-zh/module-catalog-bottom-bar",
            state = sampleCatalogState(),
            scrollToIndex = 1,
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_bottom_bar)).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_nav_fixed)).assertIsDisplayed()
                composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_nav_add)).onFirst().assertIsDisplayed()
            },
        )
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactModuleCatalogAppList() {
        captureCatalog(
            name = "compact-zh/module-catalog-all",
            state = sampleLongCatalogState(),
            scrollToIndex = 2,
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_all)).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_switch_hint)).assertIsDisplayed()
            },
        )
    }

    private fun captureCatalog(
        name: String,
        state: ModuleCatalogUiState,
        scrollToIndex: Int,
        assertions: () -> Unit,
    ) {
        capture(
            darkTheme = false,
            name = name,
            assertions = assertions,
            beforeCapture = {
                composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(scrollToIndex)
                composeRule.waitForIdle()
            },
        ) {
            ModuleCatalogScreen(
                state = state,
                columns = 5,
                callbacks = sampleCatalogCallbacks(),
            )
        }
    }

    private fun captureCatalogMillennium() {
        capture(
            darkTheme = false,
            name = "millennium-compact-zh/module-catalog-top",
            style = MaiThemeStyle.Millennium,
            beforeCapture = {
                composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
                composeRule.waitForIdle()
            },
        ) {
            ModuleCatalogScreen(
                state = sampleCatalogState(),
                columns = 5,
                callbacks = sampleCatalogCallbacks(),
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun millenniumEnglishHome() {
        capture(darkTheme = false, name = "millennium-compact-en/home", style = MaiThemeStyle.Millennium) {
            HomeSample()
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactLightHome() {
        capture(darkTheme = false, name = "millennium-compact-zh/home-light", style = MaiThemeStyle.Millennium) {
            HomeSample()
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactDarkHome() {
        capture(
            darkTheme = true,
            name = "millennium-compact-dark/home-dark",
            style = MaiThemeStyle.Millennium,
        ) {
            HomeSample()
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactHomeFontScale() {
        capture(
            darkTheme = false,
            name = "millennium-compact-zh/home-font-scale",
            style = MaiThemeStyle.Millennium,
        ) {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                HomeSample()
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumWidgetPanel() {
        capture(
            darkTheme = false,
            name = "millennium-compact-zh/home-cards-sheet",
            style = MaiThemeStyle.Millennium,
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_cards_section_visible)).assertIsDisplayed()
            },
        ) {
            WidgetPanelSample()
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumModuleCatalogTop() {
        captureCatalogMillennium()
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumNotifications() {
        capture(
            darkTheme = false,
            name = "millennium-compact-zh/notifications",
            style = MaiThemeStyle.Millennium,
        ) {
            NotificationsScreen(
                state =
                    NotificationsUiState(
                        news = ContentState.Content(sampleNews()),
                        updateNotice =
                            UpdateNoticeState(
                                notice = ContentState.Content(sampleUpdateNotice()),
                                acknowledge = SubmitState.Idle,
                            ),
                    ),
                callbacks =
                    NotificationsCallbacks(
                        onBack = {},
                        onOpenNotice = {},
                        onRetry = {},
                        onViewRawData = {},
                    ),
            )
        }
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
        assertions: () -> Unit = {},
        beforeCapture: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(style = style, darkTheme = darkTheme, dynamicColor = false) {
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        beforeCapture()
        composeRule.waitForIdle()
        assertions()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun HomeSample() {
        HomeScreen(
            state =
                HomeUiState(
                    moduleOrder = HomeTestModules.four,
                    cards = sampleCards(),
                    instanceName = "本地实例",
                    connection = HomeConnection.Connected,
                    hasNoticeBadge = true,
                ),
            callbacks = sampleCallbacks(),
        )
    }

    @Composable
    private fun WidgetPanelSample() {
        HomeCardsSheet(
            state =
                HomeCardsUiState(
                    visibleCards =
                        listOf(
                            testCard(id = "status", order = 1, title = R.string.test_widget_title_status),
                            testCard(id = "news", order = 2, span = HomeCardSpan.Full, title = R.string.test_widget_title_news),
                        ),
                    hiddenCards =
                        listOf(
                            testCard(id = "extra", order = 3, title = R.string.test_widget_title_status),
                        ),
                ),
            callbacks =
                HomeCardsCallbacks(
                    onDone = {},
                    onAddCard = {},
                    onRemoveCard = {},
                    onMoveCardUp = {},
                    onMoveCardDown = {},
                ),
        )
    }

    private fun sampleCatalogState(): ModuleCatalogUiState =
        ModuleCatalogUiState(
            drawerModules = catalogModules(*(1..8).toList().toIntArray()),
            navModules = catalogModules(9),
            mountableModules = catalogModules(10, 11),
        )

    /**
     * 应用列表段的截图样本：16 个应用铺满一屏以上，应用列表段能停在列表顶部。
     */
    private fun sampleLongCatalogState(): ModuleCatalogUiState {
        val modules: List<ModuleDescriptor> = catalogModules(*(1..16).toList().toIntArray())
        return ModuleCatalogUiState(
            drawerModules = modules,
            navModules = modules.take(1),
            mountableModules = modules.takeLast(2),
        )
    }

    private fun catalogModules(vararg indexes: Int): List<ModuleDescriptor> =
        indexes.map { index ->
            HomeTestModules.module(
                id = "sample-$index",
                group = AreaGroup.entries[index % AreaGroup.entries.size],
                title = catalogTitle(index),
                shortTitle = catalogTitle(index),
            )
        }

    private fun catalogTitle(index: Int): Int =
        when (index) {
            1 -> R.string.test_catalog_app_title_1
            2 -> R.string.test_catalog_app_title_2
            3 -> R.string.test_catalog_app_title_3
            4 -> R.string.test_catalog_app_title_4
            5 -> R.string.test_catalog_app_title_5
            6 -> R.string.test_catalog_app_title_6
            7 -> R.string.test_catalog_app_title_7
            8 -> R.string.test_catalog_app_title_8
            9 -> R.string.test_catalog_app_title_9
            10 -> R.string.test_catalog_app_title_10
            11 -> R.string.test_catalog_app_title_11
            12 -> R.string.test_catalog_app_title_12
            13 -> R.string.test_catalog_app_title_13
            14 -> R.string.test_catalog_app_title_14
            15 -> R.string.test_catalog_app_title_15
            else -> R.string.test_catalog_app_title_16
        }

    private fun sampleCatalogCallbacks(): ModuleCatalogCallbacks =
        ModuleCatalogCallbacks(
            onBack = {},
            onSaveDrawerOrder = {},
            onCancelDrawerOrder = {},
            onMoveDrawerModuleUp = {},
            onMoveDrawerModuleDown = {},
            onSetModuleVisible = { _, _ -> },
            onMountNavModule = {},
            onUnmountNavModule = {},
            onMoveNavModuleUp = {},
            onMoveNavModuleDown = {},
            onSaveNavOrder = {},
            onCancelNavOrder = {},
            onDismissNavMessage = {},
        )

    private fun sampleCards(): List<HomeCard> =
        listOf(
            HomeCard(
                id = "instance-status",
                title = R.string.home_status_title,
                defaultOrder = 1,
                defaultSpan = HomeCardSpan.Full,
                content = {
                    InstanceStatusCardContent(
                        state = ContentState.Content(sampleStatus()),
                        onRetry = {},
                        onViewRawData = null,
                    )
                },
            ),
            HomeCard(
                id = "compatibility",
                title = R.string.home_compatibility_title,
                defaultOrder = 2,
                defaultSpan = HomeCardSpan.Full,
                content = {
                    CompatibilityCardContent(
                        state = CompatibilityCardState(verified = true, minSupported = "1.2.0", maxSupported = "1.2.4"),
                    )
                },
            ),
            HomeCard(
                id = "news",
                title = R.string.home_news_title,
                defaultOrder = 3,
                defaultSpan = HomeCardSpan.Full,
                content = {
                    NewsCardContent(
                        state = ContentState.Content(sampleNews()),
                        onRetry = {},
                        onViewRawData = null,
                        onOpenNotice = {},
                        onOpenAll = {},
                    )
                },
            ),
            HomeCard(
                id = "update-notice",
                title = R.string.home_update_title,
                defaultOrder = 4,
                defaultSpan = HomeCardSpan.Full,
                content = {
                    UpdateNoticeCardContent(
                        notice = ContentState.Content(sampleUpdateNotice()),
                        onRetry = {},
                        onViewRawData = null,
                        onOpenDetail = {},
                    )
                },
            ),
        )

    private fun sampleStatus(): InstanceStatus =
        InstanceStatus(
            running = true,
            uptime = Duration.ofHours(26).plusMinutes(12),
            version = "1.2.4",
            startedAt = Instant.parse("2026-11-03T08:12:45Z"),
        )

    private fun sampleNews(): List<NewsEntry> =
        listOf(
            NewsEntry(
                id = "release",
                title = "主程序 1.2.4 发布",
                summary = "状态接口已就绪。",
                content = "# 正文\n\n包含 **加粗** 文本与[更新日志](changelog_dev.md)链接。",
                url = "https://example.com/news",
                source = "官方公告",
                publishedAt = Instant.parse("2026-10-31T12:00:00Z"),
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

    private fun sampleUpdateNotice(): UpdateNotice =
        UpdateNotice(
            currentVersion = "1.2.4",
            fromVersion = "1.2.3",
            versions = listOf("1.2.4", "1.2.3"),
            content = "# 已从 v1.2.3 更新到 v1.2.4\n\n- 首页显示实例状态与公告",
            incompatiblePlugins =
                listOf(
                    IncompatiblePlugin(
                        pluginId = "sample",
                        name = "示例插件",
                        installedVersion = "0.9.0",
                        hostMinVersion = "1.0.0",
                        hostMaxVersion = "1.1.0",
                        updateStatus = io.github.chinokou.maipanel.core.contract.system.PluginUpdateStatus.Available,
                        updateVersion = "1.0.0",
                    ),
                ),
        )

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val COMPACT_EN: String = "en-rUS-w360dp-h900dp-mdpi"
        private const val MEDIUM_ZH: String = "zh-rCN-w700dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"

        private fun sampleCallbacks(): HomeCallbacks =
            HomeCallbacks(
                onOpenSettings = {},
                onOpenSearch = {},
                onOpenNotifications = {},
                onOpenModule = {},
                onOpenCatalog = {},
                onOpenCards = {},
                onOpenProfileSwitcher = {},
            )
    }
}
