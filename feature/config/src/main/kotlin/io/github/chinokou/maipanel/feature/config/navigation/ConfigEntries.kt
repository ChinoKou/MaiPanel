package io.github.chinokou.maipanel.feature.config.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.config.ConfigDestination
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.feature.config.ui.bot.BotSettingsRoute
import io.github.chinokou.maipanel.feature.config.ui.model.ModelConfigRoute

/**
 * 配置能力区域的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 两个模块各有一个页面级入口；页面内的分区、共享组、源文件编辑、提供商与模型二级编辑页、任务详情、
 * 联网服务编辑与版本管理都是页内状态或浮层，不增加页面级导航记录。
 */
internal fun EntryProviderScope<NavKey>.configEntries() {
    destination<ConfigDestination.BotSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        BotSettingsRoute(onBack = navigator::goBack)
    }
    destination<ConfigDestination.ModelConfig>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ModelConfigRoute(onBack = navigator::goBack)
    }
}
