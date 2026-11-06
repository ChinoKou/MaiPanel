package io.github.chinokou.maipanel.feature.journal.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.journal.JournalDestination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.journal.R
import io.github.chinokou.maipanel.feature.journal.navigation.journalEntries

/**
 * 日志模块的依赖注入（docs/ARCHITECTURE.md §10.3、§7.2）。
 *
 * 条目注册与模块描述以 multibinding 提供；模块默认可挂载，底栏的默认项是麦麦聊天与它。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object JournalModule {
    /** 日志模块的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.journalEntries() }

    /** 日志模块的描述。 */
    @Provides
    @IntoSet
    fun module(): ModuleDescriptor =
        ModuleDescriptor(
            id = "journal",
            group = AreaGroup.Run,
            title = R.string.journal_area_title,
            shortTitle = R.string.journal_area_short_title,
            icon = MaiIcons.Domain.journal,
            keywords = R.array.journal_area_keywords,
            entry = JournalDestination.Journal,
            defaultHomeVisible = true,
            mountable = true,
        )
}
