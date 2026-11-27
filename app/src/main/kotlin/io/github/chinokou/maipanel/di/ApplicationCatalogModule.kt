package io.github.chinokou.maipanel.di

import androidx.compose.runtime.CompositionLocalProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.LocalAppLaunchArgs
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.shell.UnavailableModuleScreen

/**
 * 可插拔应用能力注册表装配（docs/ARCHITECTURE.md §10.2）。
 *
 * 所有功能模块共享同一个 [AppDestination] 条目分发器；若某个应用标识因构建裁剪或 KSP 丢失而缺席，
 * 宿主自动回退到不可用提示页而非抛出未注册目的地异常。
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ApplicationCatalogModule {
    @Multibinds
    abstract fun panelApplications(): Set<PanelApplication>

    companion object {
        @Provides
        @ElementsIntoSet
        fun descriptors(apps: Set<@JvmSuppressWildcards PanelApplication>): Set<ModuleDescriptor> {
            require(apps.distinctBy { it.descriptor.id }.size == apps.size) { "应用标识重复" }
            require(apps.distinctBy { it.descriptor.entry }.size == apps.size) { "应用入口重复" }
            return apps.mapTo(linkedSetOf()) { it.descriptor }
        }

        @Provides
        @IntoSet
        fun applicationHostEntry(apps: Set<@JvmSuppressWildcards PanelApplication>): EntryInstaller {
            val appsById: Map<String, PanelApplication> = apps.associateBy { app -> app.descriptor.id }
            return EntryInstaller { scope ->
                scope.destination<AppDestination>(metadata = EntryMetadata.None) { key ->
                    val navigator: MaiNavigator = LocalMaiNavigator.current
                    val app: PanelApplication? = appsById[key.appId]
                    if (app != null) {
                        val onBack: (() -> Unit)? = if (navigator.isTopLevel(key)) null else ({ navigator.goBack() })
                        val topLevelArgs: Map<String, String> =
                            (navigator as? TopLevelNavigation)?.launchArgsFor(key.appId).orEmpty()
                        val effectiveArgs: Map<String, String> =
                            if (key.args.isNotEmpty()) key.args else topLevelArgs
                        CompositionLocalProvider(LocalAppLaunchArgs provides effectiveArgs) {
                            app.content(onBack)
                        }
                    } else {
                        UnavailableModuleScreen(
                            moduleId = key.appId,
                            onBack = {
                                if (navigator.canGoBack()) {
                                    navigator.goBack()
                                } else {
                                    navigator.select(Home)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
