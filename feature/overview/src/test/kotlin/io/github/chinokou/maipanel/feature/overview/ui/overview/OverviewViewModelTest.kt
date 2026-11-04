package io.github.chinokou.maipanel.feature.overview.ui.overview

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.overview.OverviewTestAreas
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.OverviewRepository
import io.github.chinokou.maipanel.feature.overview.statusBody
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 概览的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与虚拟时间是协程库的实验 API。
class OverviewViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun allCardsLoad() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-pending"))
                val viewModel = newViewModel(environment)
                val polling = launch { viewModel.statusUpdates().collect { } }

                viewModel.state.test {
                    val state: OverviewUiState =
                        awaitState { current ->
                            current.status is ContentState.Content &&
                                current.news is ContentState.Content &&
                                current.updateNotice is ContentState.Content &&
                                current.compatibility != null
                        }
                    assertEquals("1.2.4", (state.status as ContentState.Content).value.version)
                    assertEquals(2, (state.news as ContentState.Content).value.size)
                    assertEquals(
                        listOf("1.2.4", "1.2.3"),
                        (state.updateNotice as ContentState.Content).value.versions,
                    )
                    assertEquals(true, state.compatibility?.verified)
                    assertEquals(
                        emptyList(),
                        state.pinnedAreas.map { area -> area.id },
                    )
                    cancelAndIgnoreRemainingEvents()
                }
                polling.cancelAndJoin()
            } finally {
                environment.close()
            }
        }

    @Test
    fun newsFailureDoesNotAffectOtherCards() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews(
                    status = 502,
                    body = Fixtures.read("system", "news-source-failed"),
                )
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)
                val polling = launch { viewModel.statusUpdates().collect { } }

                viewModel.state.test {
                    val state: OverviewUiState =
                        awaitState { current ->
                            current.news is ContentState.Failed &&
                                current.status is ContentState.Content &&
                                current.updateNotice == ContentState.Empty
                        }
                    val failure: ApiError = (state.news as ContentState.Failed).error
                    assertEquals(502, (failure as ApiError.Http).status)
                    assertTrue(state.status is ContentState.Content, "实例状态不受公告失败影响")
                    assertEquals(ContentState.Empty, state.updateNotice)
                    cancelAndIgnoreRemainingEvents()
                }
                polling.cancelAndJoin()
            } finally {
                environment.close()
            }
        }

    @Test
    fun newsRefreshFailureKeepsExistingEntries() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNewsSequence(
                    responses =
                        listOf(
                            FakeResponse(body = Fixtures.read("system", "news")),
                            FakeResponse(status = 502, body = Fixtures.read("system", "news-source-failed")),
                        ),
                )
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    awaitState { current -> current.news is ContentState.Content }
                    viewModel.refresh()
                    val state: OverviewUiState =
                        awaitState { current ->
                            current.news is ContentState.Content && current.news.partialErrors.isNotEmpty()
                        }
                    val news: ContentState.Content<List<NewsEntry>> = state.news as ContentState.Content
                    assertEquals(2, news.value.size, "刷新失败时保留已有数据")
                    assertEquals(502, (news.partialErrors.single() as ApiError.Http).status)
                    val newsRequests: List<Boolean> =
                        environment
                            .requests()
                            .filter { request -> request.url.encodedPath == "/api/webui/news" }
                            .map { request -> request.url.queryParameter("force") == "true" }
                    assertEquals(listOf(false, true), newsRequests, "手动刷新跳过服务端缓存")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun updateNoticeNotPendingHidesCard() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-none"))
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    val state: OverviewUiState =
                        awaitState { current -> current.updateNotice == ContentState.Empty }
                    assertEquals(ContentState.Empty, state.updateNotice)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun updateNoticeFailureCanBeRetried() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNoticeSequence(
                    responses =
                        listOf(
                            FakeResponse(status = 500, body = """{"detail": "获取更新公告失败：读取状态失败"}"""),
                            FakeResponse(body = Fixtures.read("system", "update-notice-pending")),
                        ),
                )
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    val failed: OverviewUiState =
                        awaitState { current -> current.updateNotice is ContentState.Failed }
                    assertEquals(
                        500,
                        ((failed.updateNotice as ContentState.Failed).error as ApiError.Http).status,
                    )

                    viewModel.refreshUpdateNotice()
                    val retried: OverviewUiState =
                        awaitState { current -> current.updateNotice is ContentState.Content }
                    assertEquals(
                        listOf("1.2.4", "1.2.3"),
                        (retried.updateNotice as ContentState.Content).value.versions,
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun acknowledgeSuccessRemovesCard() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-pending"))
                environment.routeUpdateNoticeAck()
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    awaitState { current -> current.updateNotice is ContentState.Content }
                    viewModel.openUpdateNotice()
                    viewModel.acknowledgeNotice()
                    val state: OverviewUiState =
                        awaitState { current -> current.acknowledge is SubmitState.Succeeded }
                    assertEquals(ContentState.Empty, state.updateNotice, "成功后卡片消失")
                    assertEquals(null, state.sheet, "成功后关闭详情面板")
                    val ackRequests: Int =
                        environment
                            .requests()
                            .count { request -> request.url.encodedPath == "/api/webui/system/update-notice/ack" }
                    assertEquals(1, ackRequests)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun acknowledgeFailureKeepsCard() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-pending"))
                environment.routeUpdateNoticeAck(
                    status = 500,
                    body = """{"detail": "确认更新公告失败：写入失败"}""",
                )
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    awaitState { current -> current.updateNotice is ContentState.Content }
                    viewModel.acknowledgeNotice()
                    val state: OverviewUiState =
                        awaitState { current -> current.acknowledge is SubmitState.Failed }
                    assertEquals(500, ((state.acknowledge as SubmitState.Failed).error as ApiError.Http).status)
                    assertTrue(state.updateNotice is ContentState.Content, "失败时保留卡片")

                    viewModel.dismissSheet()
                    val dismissed: OverviewUiState = awaitState { current -> current.sheet == null }
                    assertEquals(SubmitState.Idle, dismissed.acknowledge, "关闭详情时清空上一次的提交结果")

                    viewModel.openUpdateNotice()
                    val reopened: OverviewUiState =
                        awaitState { current -> current.sheet is OverviewSheet.UpdateNoticeDetail }
                    assertEquals(SubmitState.Idle, reopened.acknowledge, "重新打开详情不显示上一次的错误")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun statusUpdatesReadImmediatelyThenEveryThirtySeconds() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatusSequence(
                    bodies =
                        listOf(
                            statusBody(1L),
                            statusBody(2L),
                            statusBody(3L),
                            statusBody(4L),
                        ),
                )
                environment.routeNews(body = Fixtures.read("system", "news-empty"))
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)

                // take(3) 让收集方就是测试协程，三次读取之间的 30 秒延迟按虚拟时间确定地推进。
                viewModel.statusUpdates().take(3).toList()

                assertEquals(3, statusRequestCount(environment), "立即读取一次，之后每 30 秒一次")
                assertEquals(60_000L, testScheduler.currentTime, "三次读取跨越两个 30 秒间隔")
                testScheduler.advanceTimeBy(60_000L)
                testScheduler.runCurrent()
                assertEquals(3, statusRequestCount(environment), "收集结束后不再读取")
            } finally {
                environment.close()
            }
        }

    @Test
    fun cancelledStatusUpdatesStopReading() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatusSequence(bodies = listOf(statusBody(1L), statusBody(2L)))
                environment.routeNews(body = Fixtures.read("system", "news-empty"))
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)

                // take(1) 在第一次读取后取消上游；之后推进 60 秒不应产生新的请求。
                viewModel.statusUpdates().take(1).toList()

                assertEquals(1, statusRequestCount(environment))
                testScheduler.advanceTimeBy(60_000L)
                testScheduler.runCurrent()
                assertEquals(1, statusRequestCount(environment), "取消收集后不再读取")
            } finally {
                environment.close()
            }
        }

    @Test
    fun pinnedEntriesFollowPreferences() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice()
                val preferencesStore: InMemoryPreferencesStore =
                    InMemoryPreferencesStore(AppPreferences(pinnedAreaIds = listOf("system", "missing")))
                val viewModel =
                    newViewModel(
                        environment = environment,
                        preferencesStore = preferencesStore,
                        areas = setOf(OverviewTestAreas.system, OverviewTestAreas.monitor, OverviewTestAreas.config),
                    )

                viewModel.state.test {
                    val state: OverviewUiState =
                        awaitState { current -> current.pinnedAreas.isNotEmpty() }
                    assertEquals(listOf("system"), state.pinnedAreas.map { area -> area.id }, "不存在的区域被忽略")
                    assertEquals(
                        listOf(AreaGroup.Run, AreaGroup.Configure),
                        state.availableGroups.map { group -> group.group },
                    )

                    viewModel.togglePinned("monitor")
                    val afterAdd: OverviewUiState =
                        awaitState { current -> current.pinnedAreas.size == 2 }
                    assertEquals(listOf("system", "monitor"), afterAdd.pinnedAreas.map { area -> area.id })

                    viewModel.togglePinned("missing")
                    testScheduler.runCurrent()
                    assertEquals(2, viewModel.state.value.pinnedAreas.size, "未知区域不会被写入")

                    viewModel.togglePinned("system")
                    val afterRemove: OverviewUiState =
                        awaitState { current -> current.pinnedAreas.size == 1 }
                    assertEquals(listOf("monitor"), afterRemove.pinnedAreas.map { area -> area.id })
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun linkFeedbackIsOnlyShownForFailedLinks() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)

                viewModel.onLinkResult(LinkResult.Opened)
                testScheduler.runCurrent()
                assertEquals(null, viewModel.state.value.linkFeedback, "打开成功不产生提示")

                viewModel.onLinkResult(LinkResult.NoBrowser)
                testScheduler.runCurrent()
                assertEquals(LinkResult.NoBrowser, viewModel.state.value.linkFeedback)

                viewModel.dismissLinkFeedback()
                testScheduler.runCurrent()
                assertEquals(null, viewModel.state.value.linkFeedback)
            } finally {
                environment.close()
            }
        }

    @Test
    fun sheetsOpenExpandAndClose() =
        runTest {
            val environment = readyEnvironment()
            try {
                environment.routeSystemStatus()
                environment.routeNews()
                environment.routeUpdateNotice()
                val viewModel = newViewModel(environment)

                viewModel.openPinnedAreaPicker()
                assertEquals(OverviewSheet.PinnedAreaPicker, viewModel.state.value.sheet)
                viewModel.setSheetExpanded(true)
                assertEquals(true, viewModel.state.value.sheetExpanded)
                viewModel.openUpdateNotice()
                assertEquals(OverviewSheet.UpdateNoticeDetail, viewModel.state.value.sheet)
                assertEquals(false, viewModel.state.value.sheetExpanded, "打开新面板时回到半展开")
                viewModel.dismissSheet()
                assertEquals(null, viewModel.state.value.sheet)
            } finally {
                environment.close()
            }
        }

    private suspend fun TestScope.readyEnvironment(): TestSessionEnvironment {
        val environment = TestSessionEnvironment(this)
        environment.routeHandshake()
        environment.seedProfile()
        environment.controller.connect()
        return environment
    }

    private fun newViewModel(
        environment: TestSessionEnvironment,
        preferencesStore: InMemoryPreferencesStore = InMemoryPreferencesStore(),
        areas: Set<AreaDescriptor> = emptySet(),
    ): OverviewViewModel =
        OverviewViewModel(
            repository = OverviewRepository(sessionController = environment.controller),
            preferencesStore = preferencesStore,
            sessionController = environment.controller,
            areas = areas,
        )

    private suspend fun ReceiveTurbine<OverviewUiState>.awaitState(predicate: (OverviewUiState) -> Boolean): OverviewUiState {
        var item: OverviewUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private fun statusRequestCount(environment: TestSessionEnvironment): Int =
        environment
            .requests()
            .count { request -> request.method == "GET" && request.url.encodedPath == "/api/webui/system/status" }
}
