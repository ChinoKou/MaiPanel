package io.github.chinokou.maipanel.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 真实装配下的模块注册表（docs/ARCHITECTURE.md §10.2）。
 *
 * 注入各 feature 提供的模块描述与首页卡片：生产模块是聊天、日志、麦麦设置与模型配置，只有聊天与日志
 * 可挂载；默认底栏是首页、麦麦聊天与麦麦日志；每个模块的标题、简称与关键词资源都存在。新增模块或
 * 误把普通页面注册成模块时，这里的断言会失败。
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
        assertEquals(
            setOf("chat", "journal", "maibot-settings", "model-config"),
            moduleDescriptors.map { module -> module.id }.toSet(),
            "生产模块是聊天、日志、麦麦设置与模型配置；端点目录在开发者工具里，不注册模块",
        )
    }

    @Test
    fun mountableModulesAreChatAndJournal() {
        assertEquals(
            setOf("chat", "journal"),
            moduleDescriptors.filter { module -> module.mountable }.map { module -> module.id }.toSet(),
            "只有拥有独立顶层页面的聊天与日志可以加入底栏",
        )
    }

    @Test
    fun mountableDefaultsToFalse() {
        val descriptor: ModuleDescriptor =
            ModuleDescriptor(
                id = "unmountable-test",
                group = AreaGroup.Tools,
                title = android.R.string.ok,
                shortTitle = android.R.string.cancel,
                icon = MaiIconRef("expert"),
                keywords = android.R.array.emailAddressTypes,
                entry = Home,
                defaultHomeVisible = false,
            )

        assertFalse(descriptor.mountable, "未写 mountable 的模块不能加入底栏")
    }

    @Test
    fun defaultBottomBarMountsEveryMountableModule() {
        val defaultNavModules: List<ModuleDescriptor> =
            resolveNavModules(
                moduleIds = emptyList(),
                modules = moduleDescriptors.toList(),
                customized = false,
            )

        assertEquals(
            moduleDescriptors.filter { module -> module.mountable }.map { module -> module.id }.toSet(),
            defaultNavModules.map { module -> module.id }.toSet(),
            "默认底栏挂载全部可挂载模块",
        )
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
        assertEquals(setOf("home", "catalog", "chat", "journal", "settings", "instances", "components"), ids.toSet())
        assertEquals(ids.size, ids.toSet().size)
    }
}
