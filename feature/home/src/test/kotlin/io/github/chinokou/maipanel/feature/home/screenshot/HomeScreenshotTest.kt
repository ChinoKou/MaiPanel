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
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalogSection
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
import io.github.chinokou.maipanel.feature.home.ui.cards.CompatibilityCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.CompatibilityCardState
import io.github.chinokou.maipanel.feature.home.ui.cards.InstanceStatusCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.NewsCardContent
import io.github.chinokou.maipanel.feature.home.ui.cards.UpdateNoticeCardContent
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogCallbacks
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogScreen
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogUiState
import io.github.chinokou.maipanel.feature.home.ui.home.HomeCallbacks
import io.github.chinokou.maipanel.feature.home.ui.home.HomeConnection
import io.github.chinokou.maipanel.feature.home.ui.home.HomeEditState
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
 * 首页、通知与"全部模块"页的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖 compact、medium、expanded 三种宽度，浅色与深色，中文与英文，字号 2.0 下的 4 列，
 * 编辑态与卡片的状态。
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
    fun compactHomeEditing() {
        capture(darkTheme = false, name = "compact-zh/home-edit") {
            HomeScreen(
                state =
                    HomeUiState(
                        moduleOrder = HomeTestModules.four,
                        cards = sampleCards(),
                        instanceName = "本地实例",
                        connection = HomeConnection.Connected,
                        edit =
                            HomeEditState(
                                moduleOrder = HomeTestModules.four,
                                hiddenModules = emptyList(),
                            ),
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
        capture(
            darkTheme = false,
            name = "compact-zh/module-catalog-top",
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_drawer)).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_cards)).assertIsDisplayed()
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_section_bottom_bar)).assertIsDisplayed()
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
    @Config(qualifiers = COMPACT_ZH)
    fun compactModuleCatalogAllModules() {
        capture(
            darkTheme = false,
            name = "compact-zh/module-catalog-all",
            assertions = {
                composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_section_all)).onLast().assertIsDisplayed()
                composeRule.onAllNodesWithText(context.getString(R.string.home_status_title)).onLast().assertIsDisplayed()
            },
        ) {
            ModuleCatalogScreen(
                state = sampleLongCatalogState(),
                columns = 5,
                callbacks = sampleCatalogCallbacks(),
                initialSection = ModuleCatalogSection.AllModules,
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactModuleCatalogBottomBar() {
        capture(
            darkTheme = false,
            name = "compact-zh/module-catalog-bottom-bar",
            assertions = {
                composeRule.onNodeWithText(context.getString(R.string.home_catalog_nav_fixed)).assertIsDisplayed()
                composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_nav_add)).onFirst().assertIsDisplayed()
                composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_nav_remove)).onFirst().assertIsDisplayed()
            },
        ) {
            ModuleCatalogScreen(
                state = sampleCatalogState(),
                columns = 5,
                callbacks = sampleCatalogCallbacks(),
                initialSection = ModuleCatalogSection.BottomBar,
            )
        }
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        assertions: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(darkTheme = darkTheme, dynamicColor = false) {
                    content()
                }
            }
        }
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

    private fun sampleCatalogState(): ModuleCatalogUiState =
        ModuleCatalogUiState(
            drawerModules = listOf(HomeTestModules.system, HomeTestModules.monitor),
            hiddenModules = listOf(HomeTestModules.config, HomeTestModules.plugins),
            cards = sampleCards(),
            navModules = listOf(HomeTestModules.monitor),
            mountableModules = listOf(HomeTestModules.system, HomeTestModules.config),
        )

    /**
     * "全部模块"段的截图样本：模块按分组铺满一屏以上，初始分段滚动能把该段停在顶部。
     *
     * 只有第四段本身高于一屏时，`scrollToItem` 才不会把它截断到列表末尾。
     */
    private fun sampleLongCatalogState(): ModuleCatalogUiState {
        val titles: List<Int> =
            listOf(
                R.string.home_status_title,
                R.string.home_compatibility_title,
                R.string.home_news_title,
                R.string.home_update_title,
                R.string.home_cards_title,
                R.string.home_edit_cancel,
                R.string.home_edit_complete,
                R.string.home_edit_hidden_hint,
                R.string.home_edit_hidden_restore,
                R.string.home_action_edit,
                R.string.home_action_open_module,
                R.string.home_action_move_up,
                R.string.home_action_move_down,
                R.string.home_action_hide_module,
                R.string.home_module_more,
                R.string.home_catalog_edit_home,
            )
        val modules: List<ModuleDescriptor> =
            titles.mapIndexed { index, title ->
                HomeTestModules.module(
                    id = "sample-$index",
                    group = AreaGroup.entries[index % AreaGroup.entries.size],
                    title = title,
                    shortTitle = title,
                )
            }
        return ModuleCatalogUiState(
            drawerModules = modules,
            cards = sampleCards(),
            navModules = modules.take(1),
            mountableModules = modules.takeLast(2),
        )
    }

    private fun sampleCatalogCallbacks(): ModuleCatalogCallbacks =
        ModuleCatalogCallbacks(
            onBack = {},
            onOpenHomeEdit = {},
            onSaveDrawerOrder = {},
            onCancelDrawerOrder = {},
            onMoveDrawerModuleUp = {},
            onMoveDrawerModuleDown = {},
            onSetModuleVisible = { _, _ -> },
            onMoveCardUp = {},
            onMoveCardDown = {},
            onSetCardVisible = { _, _ -> },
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
                defaultSpan = HomeCardSpan.Half,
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
                defaultSpan = HomeCardSpan.Half,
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
                onOpenCardSettings = {},
                onOpenProfileSwitcher = {},
                onStartEdit = {},
                onCancelEdit = {},
                onCompleteEdit = {},
                onMoveModule = { _, _ -> },
                onMoveModuleUp = {},
                onMoveModuleDown = {},
                onToggleModuleHidden = {},
                onHiddenPanelExpandedChange = {},
            )
    }
}
