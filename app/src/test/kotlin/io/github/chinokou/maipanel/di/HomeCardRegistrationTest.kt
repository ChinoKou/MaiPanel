package io.github.chinokou.maipanel.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 首页卡片注册表的完整集合（docs/ARCHITECTURE.md §11.2）。
 *
 * 卡片经 Hilt multibinding 汇总；标识、排序与默认添加状态在装配阶段核对，缺少或多出都在这里暴露。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class HomeCardRegistrationTest {
    @get:Rule
    val hiltRule: HiltAndroidRule = HiltAndroidRule(this)

    @Inject
    lateinit var cards: Set<@JvmSuppressWildcards HomeCard>

    @Before
    fun inject() {
        hiltRule.inject()
    }

    @Test
    fun registryContainsTheFullSet() {
        val byId: Map<String, HomeCard> = cards.associateBy { card -> card.id }

        assertEquals(EXPECTED_CARDS, byId.keys)
        assertEquals(
            "默认顺序在注册表内唯一",
            byId.size,
            cards.map { card -> card.defaultOrder }.toSet().size,
        )
        assertFalse("兼容说明不再作为小组件注册", "compatibility" in byId)
        assertTrue("每张卡片都有标题资源", cards.all { card -> card.title != 0 })
    }

    @Test
    fun defaultVisibilityFollowsTheRegistry() {
        val byId: Map<String, HomeCard> = cards.associateBy { card -> card.id }

        val defaultVisible: Set<String> =
            byId.filterValues { card -> card.defaultVisible }.keys
        assertEquals(DEFAULT_VISIBLE, defaultVisible)
    }

    private companion object {
        private val EXPECTED_CARDS: Set<String> =
            setOf(
                "instance-status",
                "statistics-overview",
                "server-storage",
                "request-trend",
                "token-trend",
                "news",
                "update-notice",
                "prompt-cache",
                "cost-trend",
                "model-distribution",
                "model-details",
                "daily-statistics",
            )

        private val DEFAULT_VISIBLE: Set<String> =
            setOf(
                "instance-status",
                "statistics-overview",
                "server-storage",
                "request-trend",
                "token-trend",
                "news",
                "update-notice",
            )
    }
}
