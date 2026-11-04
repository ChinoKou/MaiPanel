package io.github.chinokou.maipanel.core.ui.link

import android.app.Application
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * 链接打开的行为（docs/ARCHITECTURE.md §11.5）。
 *
 * Robolectric 默认不校验 Activity 能否被解析，`startActivity` 因此不会抛出
 * `ActivityNotFoundException`；用例打开 `ShadowApplication.checkActivities` 后校验真实解析结果，
 * 当前环境没有处理 `ACTION_VIEW` 的应用（`resolveActivity` 为 null）。
 */
@RunWith(AndroidJUnit4::class)
class LinkOpenerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun enableActivityChecks() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
    }

    @Test
    fun noBrowserGivesNoBrowser() {
        val result: LinkResult = openUrl("https://example.com/docs")

        assertEquals(LinkResult.NoBrowser, result)
    }

    @Test
    fun ftpLinkIsUnsupported() {
        val result: LinkResult = openUrl("ftp://example.com/file")

        assertEquals(LinkResult.Unsupported, result)
    }

    private fun openUrl(url: String): LinkResult {
        var result: LinkResult? = null
        composeRule.setContent {
            val opener: LinkOpener = rememberLinkOpener()
            LaunchedEffect(opener) { result = opener.open(url) }
        }
        composeRule.waitForIdle()
        val opened: LinkResult? = result
        assertNotNull("链接打开结果未产生", opened)
        return opened ?: error("链接打开结果未产生")
    }
}
