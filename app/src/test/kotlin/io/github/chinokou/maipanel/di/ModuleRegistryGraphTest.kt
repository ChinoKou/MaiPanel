package io.github.chinokou.maipanel.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.core.navigation.module.resolveNavModules
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 真实装配下的模块注册表（docs/ARCHITECTURE.md §10.2）。
 *
 * 校验应用标识、入口和资源，检查固定导航与性能诊断装配。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class ModuleRegistryGraphTest {
    @get:Rule
    val hiltRule: HiltAndroidRule = HiltAndroidRule(this)

    @Inject
    lateinit var moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>

    @Inject
    lateinit var homeCards: Set<@JvmSuppressWildcards HomeCard>

    @Inject
    lateinit var benchmarkWorkloads: Set<@JvmSuppressWildcards BenchmarkWorkload>

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun inject() {
        hiltRule.inject()
    }

    @Test
    fun productionModuleSetMatchesFeatureModules() {
        assertTrue(moduleDescriptors.map { it.id }.containsAll(listOf("maibot-settings", "model-config", "logs")))
        assertEquals(moduleDescriptors.size, moduleDescriptors.distinctBy { it.entry }.size)
    }

    @Test
    fun defaultBottomBarMountsEveryMountableModule() {
        val defaultNavModules: List<ModuleDescriptor> =
            resolveNavModules(
                moduleIds = emptyList(),
                modules = moduleDescriptors.toList(),
                customized = false,
            )

        val eligible = moduleDescriptors.filter { it.mountable && it.defaultNavPinned }
        assertEquals(minOf(NAV_MODULE_LIMIT, eligible.size), defaultNavModules.size)
        assertTrue(defaultNavModules.all { it in eligible })
        assertEquals(defaultNavModules.size, defaultNavModules.distinctBy { it.id }.size)
    }

    @Test
    fun everyModuleDescriptorHasItsResources() {
        moduleDescriptors.forEach { module ->
            assertTrue(context.getString(module.title).isNotBlank(), "模块 ${module.id} 的标题资源")
            assertTrue(context.getString(module.shortTitle).isNotBlank(), "模块 ${module.id} 的简称资源")
            assertTrue(
                context.resources.getStringArray(module.keywords).isNotEmpty(),
                "模块 ${module.id} 的关键词资源",
            )
        }
        assertTrue(homeCards.isNotEmpty(), "首页卡片由 feature:home 提供")
    }

    @Test
    fun fixedBenchmarkContainsEveryProductionWorkloadExactlyOnce() {
        val ids = benchmarkWorkloads.map { workload -> workload.id }
        assertTrue(ids.containsAll(listOf("home", "catalog", "settings", "instances", "components")))
        assertEquals(ids.size, ids.toSet().size)
    }
}
