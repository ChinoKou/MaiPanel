package io.github.chinokou.maipanel.feature.chat.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.chat.ChatDestination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.chat.R
import io.github.chinokou.maipanel.feature.chat.navigation.chatEntries

/**
 * 聊天模块的依赖注入（docs/ARCHITECTURE.md §10.3、§10.2）。
 *
 * 条目注册与模块描述以 multibinding 提供；模块默认可挂载，底栏的默认项是它和麦麦日志。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ChatModule {
    /** 聊天模块的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.chatEntries() }

    /** 聊天模块的描述。 */
    @Provides
    @IntoSet
    fun module(): ModuleDescriptor =
        ModuleDescriptor(
            id = "chat",
            group = AreaGroup.Interact,
            title = R.string.chat_area_title,
            shortTitle = R.string.chat_area_short_title,
            icon = MaiIcons.Domain.chat,
            keywords = R.array.chat_area_keywords,
            entry = ChatDestination.Chat,
            defaultHomeVisible = true,
            mountable = true,
        )
}
