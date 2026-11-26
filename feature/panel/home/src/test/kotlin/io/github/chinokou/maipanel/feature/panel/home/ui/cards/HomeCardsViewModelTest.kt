package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.testCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 编辑小组件面板的写入时机（docs/ARCHITECTURE.md §11.2、§10.2）。 */
class HomeCardsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun addingAHiddenWidgetAppendsItAndWritesImmediately() =
        runBlocking {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore(AppPreferences(hiddenCardIds = setOf("news")))
            val viewModel: HomeCardsViewModel = newViewModel(store)
            viewModel.awaitState { current -> current.hiddenCards.map { card -> card.id } == listOf("news") }

            viewModel.addCard("news")

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.hiddenCardIds.isEmpty() }
                }
            assertEquals(listOf("status", "news"), preferences.homeCardIds, "添加的小组件排到已添加列表末尾")
            viewModel.awaitState { current -> current.visibleCards.map { card -> card.id } == listOf("status", "news") }
        }

    @Test
    fun removingAWidgetKeepsItAvailableAndWritesImmediately() =
        runBlocking {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: HomeCardsViewModel = newViewModel(store)
            viewModel.awaitState { current -> current.visibleCards.isNotEmpty() }

            viewModel.removeCard("status")

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> "status" in current.hiddenCardIds }
                }
            assertEquals(setOf("status"), preferences.hiddenCardIds)
            viewModel.awaitState { current ->
                current.visibleCards.map { card -> card.id } == listOf("news") &&
                    current.hiddenCards.map { card -> card.id } == listOf("status")
            }
        }

    @Test
    fun movingAWidgetWritesTheNewOrderImmediately() =
        runBlocking {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: HomeCardsViewModel = newViewModel(store)
            viewModel.awaitState { current -> current.visibleCards.size == 2 }

            viewModel.moveCardDown("status")

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.homeCardIds.firstOrNull() == "news" }
                }
            assertEquals(listOf("news", "status"), preferences.homeCardIds)
            viewModel.awaitState { current -> current.visibleCards.map { card -> card.id } == listOf("news", "status") }
        }

    @Test
    fun reorderingWidgetsPersistsDraggedOrderImmediately() =
        runBlocking {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: HomeCardsViewModel = newViewModel(store)
            viewModel.awaitState { current -> current.visibleCards.size == 2 }

            viewModel.reorderCards(listOf("news", "status"))

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.homeCardIds.firstOrNull() == "news" }
                }
            assertEquals(listOf("news", "status"), preferences.homeCardIds)
            viewModel.awaitState { current -> current.visibleCards.map { card -> card.id } == listOf("news", "status") }
        }

    @Test
    fun writeFailurePropagatesInsteadOfBeingHidden() =
        runBlocking {
            val failure: IOException = IOException("磁盘写入失败")
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore(writeFailure = failure)
            val viewModel: HomeCardsViewModel = newViewModel(store)
            viewModel.awaitState { current -> current.visibleCards.size == 2 }
            val uncaught: MutableList<Throwable> = mutableListOf()
            val previousHandler: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { _, throwable -> uncaught += throwable }
            try {
                viewModel.removeCard("status")
            } finally {
                Thread.setDefaultUncaughtExceptionHandler(previousHandler)
            }

            assertTrue(uncaught.any { throwable -> throwable == failure }, "写入失败向上抛出，面板不伪装成功")
            assertEquals(
                listOf("status", "news"),
                viewModel.state.value.visibleCards
                    .map { card -> card.id },
                "写入失败后已添加列表保持原样",
            )
        }

    private fun newViewModel(store: InMemoryPreferencesStore): HomeCardsViewModel {
        val repository: HomeLayoutRepository =
            HomeLayoutRepository(
                preferencesStore = store,
                controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                moduleDescriptors = emptySet(),
                homeCards = testCards.toSet(),
                dispatchers = DefaultAppDispatchers,
            )
        return HomeCardsViewModel(layoutRepository = repository)
    }

    private fun HomeCardsViewModel.awaitState(predicate: (HomeCardsUiState) -> Boolean) {
        repeat(WAIT_ATTEMPTS) {
            if (predicate(state.value)) {
                return
            }
            Thread.sleep(WAIT_INTERVAL_MILLIS)
        }
        throw AssertionError("等待编辑小组件面板状态超时：${state.value}")
    }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 5_000L

        private const val WAIT_ATTEMPTS: Int = 500

        private const val WAIT_INTERVAL_MILLIS: Long = 20L
    }
}
