package io.github.chinokou.maipanel.shell

import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 全局搜索过滤与去端点校验（docs/ARCHITECTURE.md §10.1）。 */
class GlobalSearchCandidatesTest {
    @Test
    fun filtersByTitleSubtitleGroupAndKeywordsAndExcludesRawEndpoints() {
        val candidates =
            listOf(
                GlobalSearchCandidate(
                    id = "source:appearance",
                    title = "外观设置",
                    subtitle = "主题、千禧风格与动态色彩",
                    groupLabel = "设置",
                    icon = MaiIcons.Domain.theme,
                    keywords = listOf("theme", "millennium"),
                    action = GlobalSearchAction.Navigate(AppearanceSettings),
                ),
                GlobalSearchCandidate(
                    id = "source:notifications",
                    title = "通知设置",
                    subtitle = "应用内提示与渠道开关",
                    groupLabel = "设置",
                    icon = MaiIcons.Action.notifications,
                    keywords = listOf("alert", "banner"),
                    action = GlobalSearchAction.Navigate(NotificationSettings),
                ),
                GlobalSearchCandidate(
                    id = "profile:prod",
                    title = "Production Bot",
                    subtitle = "切换至此实例 · https://bot.example.com:8000",
                    groupLabel = "实例",
                    icon = MaiIcons.Domain.server,
                    keywords = listOf("bot.example.com"),
                    action =
                        GlobalSearchAction.SwitchProfile(
                            io.github.chinokou.maipanel.core.data.panel.connection
                                .ProfileId("prod"),
                        ),
                ),
            )

        assertEquals(3, filterSearchCandidates(candidates, "").size)
        assertEquals(listOf("source:appearance"), filterSearchCandidates(candidates, "millennium").map { it.id })
        assertEquals(listOf("profile:prod"), filterSearchCandidates(candidates, "bot.example.com").map { it.id })
        assertTrue(filterSearchCandidates(candidates, "/api/webui/auth/check").isEmpty())
        assertFalse(candidates.any { it.title.contains("GET /api/") })
    }
}
