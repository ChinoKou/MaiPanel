package io.github.chinokou.maipanel.feature.overview.ui.overview

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.feature.overview.OverviewTestAreas
import io.github.chinokou.maipanel.feature.overview.domain.OverviewRepository
import io.github.chinokou.maipanel.feature.overview.statusBody
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * 概览的 Route（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。
 *
 * 用真实调度器装配会话环境与 ViewModel：界面测试不需要虚拟时间，实例状态的轮询按真实时间推进。
 * 生命周期由 [TestLifecycleOwner] 手动推进，验证页面离开前台时轮询停止、回到前台时立即读取。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class OverviewRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened: MutableList<Destination> = mutableListOf()

    private val rawDataRequests: MutableList<RequestSummary> = mutableListOf()

    private var environment: TestSessionEnvironment? = null

    @After
    fun tearDown() {
        environment?.close()
    }

    @Test
    fun pinnedEntryOpensAreaAndPollingFollowsLifecycle() {
        val sessionEnvironment: TestSessionEnvironment = newEnvironment()
        val lifecycleOwner: TestLifecycleOwner = TestLifecycleOwner(initialState = Lifecycle.State.RESUMED)
        val viewModel: OverviewViewModel = newViewModel(sessionEnvironment)
        composeRule.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides lifecycleOwner,
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    OverviewRoute(
                        onOpenArea = { entry -> opened += entry },
                        onOpenRawData = { request -> rawDataRequests += request },
                        viewModel = viewModel,
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            statusRequestCount(sessionEnvironment) >= 1
        }

        val areaTitle: String =
            ApplicationProvider.getApplicationContext<Context>().getString(android.R.string.ok)
        composeRule.onNodeWithText(areaTitle).performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf<Destination>(OverviewTestAreas.system.entry),
            opened,
            "点击固定入口把区域 NavKey 交给回调",
        )

        lifecycleOwner.currentState = Lifecycle.State.CREATED
        composeRule.waitForIdle()
        val pausedCount: Int = statusRequestCount(sessionEnvironment)
        composeRule.waitForIdle()
        assertEquals(pausedCount, statusRequestCount(sessionEnvironment), "暂停后立即检查没有新增读取")

        lifecycleOwner.currentState = Lifecycle.State.RESUMED
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            statusRequestCount(sessionEnvironment) > pausedCount
        }
    }

    private fun newEnvironment(): TestSessionEnvironment {
        val created: TestSessionEnvironment = TestSessionEnvironment()
        environment = created
        created.routeHandshake()
        runBlocking {
            created.seedProfile()
            created.controller.connect()
        }
        created.routeSystemStatusSequence(
            bodies = listOf(statusBody(1L), statusBody(2L), statusBody(3L)),
        )
        created.routeNews(body = Fixtures.read("system", "news-empty"))
        created.routeUpdateNotice()
        return created
    }

    private fun newViewModel(sessionEnvironment: TestSessionEnvironment): OverviewViewModel =
        OverviewViewModel(
            repository = OverviewRepository(sessionController = sessionEnvironment.controller),
            preferencesStore = InMemoryPreferencesStore(AppPreferences(pinnedAreaIds = listOf("system"))),
            sessionController = sessionEnvironment.controller,
            areas = setOf(OverviewTestAreas.system),
        )

    private fun statusRequestCount(sessionEnvironment: TestSessionEnvironment): Int =
        sessionEnvironment
            .requests()
            .count { request -> request.method == "GET" && request.url.encodedPath == "/api/webui/system/status" }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 10_000L
    }
}
