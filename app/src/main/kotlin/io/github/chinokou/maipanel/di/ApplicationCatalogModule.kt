package io.github.chinokou.maipanel.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.PanelApplication

@Module
@InstallIn(SingletonComponent::class)
internal object ApplicationCatalogModule {
    @Provides
    @ElementsIntoSet
    fun descriptors(apps: Set<@JvmSuppressWildcards PanelApplication>): Set<ModuleDescriptor> {
        require(apps.distinctBy { it.descriptor.id }.size == apps.size) { "应用标识重复" }
        require(apps.distinctBy { it.descriptor.entry }.size == apps.size) { "应用入口重复" }
        return apps.mapTo(linkedSetOf()) { it.descriptor }
    }

    @Provides
    @ElementsIntoSet
    fun entries(apps: Set<@JvmSuppressWildcards PanelApplication>): Set<EntryInstaller> = apps.mapTo(linkedSetOf()) { it.installer }
}
