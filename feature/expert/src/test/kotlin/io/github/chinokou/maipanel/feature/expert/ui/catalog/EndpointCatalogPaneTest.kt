package io.github.chinokou.maipanel.feature.expert.ui.catalog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.domain.catalogEntries
import io.github.chinokou.maipanel.feature.expert.ui.ExpertTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 工作区左栏的端点目录（docs/ARCHITECTURE.md §7.4 第 2 条）。
 *
 * 搜索按方法与路径过滤；命中条目显示所属领域标题，点击打开请求编辑器。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
class EndpointCatalogPaneTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchFiltersAndOpensTheMatchingEndpoint() {
        val entry: EndpointCatalogEntry = catalogEntries().first { candidate -> candidate.title == ENDPOINT_TITLE }
        var opened: EndpointCatalogEntry? = null
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                EndpointCatalogPane(onOpenEndpoint = { candidate -> opened = candidate })
            }
        }

        composeRule.onNodeWithTag(ExpertTestTags.CATALOG_SEARCH).performTextInput("auth/check")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ExpertTestTags.domainHeader(EndpointDomain.Auth)).assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.catalogRow(entry)).assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.catalogRow(entry)).performClick()

        assertEquals(entry, opened)
    }

    private companion object {
        private const val ENDPOINT_TITLE: String = "GET /api/webui/auth/check"
    }
}
