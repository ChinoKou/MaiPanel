package io.github.chinokou.maipanel.feature.home.ui.home

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.home.testCards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 首页的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.2）。 */
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private var environment: TestSessionEnvironment? = null

    @After
    fun tearDown() {
        environment?.close()
    }

    @Test
    fun layoutFollowsPreferencesAndDefaultOrder() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences(
                        homeModuleIds = listOf("plugins"),
                        hiddenModuleIds = setOf("config"),
                        homeCardIds = listOf("news"),
                        hiddenCardIds = setOf("status"),
                    ),
                )
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, store)

            val state: HomeUiState =
                viewModel.awaitState { current ->
                    current.moduleOrder.map { module -> module.id } == listOf("plugins", "monitor", "system")
                }

            assertEquals(listOf("plugins", "monitor", "system"), state.moduleOrder.map { module -> module.id })
            assertEquals(listOf("config"), state.hiddenModules.map { module -> module.id })
            assertEquals(listOf("news"), state.cards.map { card -> card.id })
            assertEquals(listOf("status"), state.hiddenCards.map { card -> card.id })
        }

    @Test
    fun updateNoticeIsRequestedOnceAndBadgeFollowsSharedState() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-pending"))
            sessionEnvironment.routeUpdateNoticeAck()
            val noticeRepository: UpdateNoticeRepository = noticeRepository(sessionEnvironment)
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, noticeRepository = noticeRepository)

            viewModel.awaitState { current -> current.hasNoticeBadge }
            assertEquals(1, updateNoticeRequestCount(sessionEnvironment), "首页只发出一次更新提示请求")

            noticeRepository.acknowledge()
            viewModel.awaitState { current -> !current.hasNoticeBadge }
            assertFalse(viewModel.state.value.hasNoticeBadge, "确认成功后角标清除")
        }

    @Test
    fun concurrentRefreshesShareOneRequest() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val body: String = Fixtures.read("system", "update-notice-pending")
            sessionEnvironment.server.on("GET", "/api/webui/system/update-notice") {
                Thread.sleep(150)
                io.github.chinokou.maipanel.core.testing
                    .FakeResponse(body = body)
            }
            val noticeRepository: UpdateNoticeRepository = noticeRepository(sessionEnvironment)

            noticeRepository.refresh()
            noticeRepository.refresh()

            noticeRepository.state.awaitValueBlocking { state ->
                state.notice is io.github.chinokou.maipanel.core.ui.state.ContentState.Content
            }
            assertEquals(1, updateNoticeRequestCount(sessionEnvironment), "刷新去重只发出一次请求")
        }

    @Test
    fun noPendingNoticeMeansNoBadge() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-none"))
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment)

            val state: HomeUiState =
                viewModel.awaitState { current -> current.moduleOrder.isNotEmpty() && !current.hasNoticeBadge }
            assertFalse(state.hasNoticeBadge)
        }

    @Test
    fun completeEditingWritesDraftAndCancelDiscardsIt() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, store)
            viewModel.awaitState { current -> current.moduleOrder.isNotEmpty() }

            viewModel.startEditing()
            assertNotNull(viewModel.state.value.edit)
            viewModel.moveModule(from = 0, to = 1)
            viewModel.toggleModuleHidden("config")
            viewModel.completeEditing()
            val written: AppPreferences =
                store.preferences.awaitValueBlocking { preferences -> preferences.homeModuleIds.isNotEmpty() }

            assertEquals(null, viewModel.state.value.edit, "完成后退出编辑态")
            assertEquals(listOf("system", "monitor", "plugins"), written.homeModuleIds)
            assertEquals(setOf("config"), written.hiddenModuleIds)

            viewModel.startEditing()
            viewModel.moveModule(from = 0, to = 2)
            viewModel.cancelEditing()

            assertEquals(null, viewModel.state.value.edit)
            assertEquals(written, store.preferences.first(), "取消不写入设置")
        }

    @Test
    fun editRequestFromCatalogEntersEditing() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val editController: HomeEditController = HomeEditController()
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, editController = editController)
            viewModel.awaitState { current -> current.moduleOrder.isNotEmpty() }

            editController.request()
            viewModel.awaitState { current -> current.edit != null }

            assertNotNull(viewModel.state.value.edit, "跨页面的编辑请求进入编辑态")
            assertFalse(editController.requested.value, "请求处理后被清除")
        }

    private suspend fun readyEnvironment(): TestSessionEnvironment {
        val created = TestSessionEnvironment()
        environment = created
        created.routeHandshake()
        created.seedProfile()
        created.controller.connect()
        return created
    }

    private fun noticeRepository(environment: TestSessionEnvironment): UpdateNoticeRepository =
        UpdateNoticeRepository(
            repository = HomeRepository(sessionController = environment.controller),
            dispatchers = DefaultAppDispatchers,
        )

    private fun newViewModel(
        environment: TestSessionEnvironment,
        store: InMemoryPreferencesStore = InMemoryPreferencesStore(),
        noticeRepository: UpdateNoticeRepository = noticeRepository(environment),
        editController: HomeEditController = HomeEditController(),
        modules: List<ModuleDescriptor> = HomeTestModules.four,
        cards: List<HomeCard> = testCards,
    ): HomeViewModel {
        val layoutRepository =
            HomeLayoutRepository(
                preferencesStore = store,
                controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                moduleDescriptors = modules.toSet(),
                homeCards = cards.toSet(),
                dispatchers = DefaultAppDispatchers,
            )
        return HomeViewModel(
            layoutRepository = layoutRepository,
            updateNoticeRepository = noticeRepository,
            editController = editController,
            profileStore = environment.profileStore,
            sessionController = environment.controller,
        )
    }

    private fun updateNoticeRequestCount(environment: TestSessionEnvironment): Int =
        environment
            .requests()
            .count { request -> request.url.encodedPath == "/api/webui/system/update-notice" }

    private fun HomeViewModel.awaitState(predicate: (HomeUiState) -> Boolean): HomeUiState {
        repeat(WAIT_ATTEMPTS) {
            val current: HomeUiState = state.value
            if (predicate(current)) {
                return current
            }
            Thread.sleep(WAIT_INTERVAL_MILLIS)
        }
        throw AssertionError("等待首页状态超时：${state.value}")
    }

    private fun <T> Flow<T>.awaitValueBlocking(predicate: (T) -> Boolean): T {
        repeat(WAIT_ATTEMPTS) {
            val current: T = runBlocking { first() }
            if (predicate(current)) {
                return current
            }
            Thread.sleep(WAIT_INTERVAL_MILLIS)
        }
        throw AssertionError("等待数据超时")
    }

    private companion object {
        private const val WAIT_ATTEMPTS: Int = 500

        private const val WAIT_INTERVAL_MILLIS: Long = 20L
    }
}
