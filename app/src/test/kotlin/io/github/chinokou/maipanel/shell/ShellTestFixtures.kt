package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiOverlays
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeCards
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import kotlinx.serialization.Serializable

/** 外壳测试用的实例档案。 */
internal fun testProfile(id: String = "profile-1"): BackendProfile =
    BackendProfile(
        id = ProfileId(id),
        displayName = "实例 $id",
        endpoint = ServerEndpoint(scheme = Scheme.Http, host = "127.0.0.1", port = 8001, basePath = ""),
        trustPolicy = TrustPolicy.System,
        cleartextAcknowledged = true,
        credential = CredentialRef("credential-$id"),
    )

/** 探针页面的子目的地：只用于测试外壳的导航与条目注册。 */
@Serializable
internal data object TestChild : Destination

/** 模块页面：运行分组。 */
@Serializable
internal data object TestModuleNews : Destination

/** 模块页面：运行分组。 */
@Serializable
internal data object TestModuleAbout : Destination

/** 模块页面：配置分组。 */
@Serializable
internal data object TestModuleInstance : Destination

/** 模块页面：长简称的模块，用于验证底栏标签单行省略。 */
@Serializable
internal data object TestModuleLongLabel : Destination

/** 模块页面：交互分组，用于五项底栏的样本。 */
@Serializable
internal data object TestModuleExtra : Destination

/** 记录清除状态的 ViewModel；用于验证会话作用域。 */
internal class ProbeViewModel : ViewModel() {
    /** 是否已经收到 `onCleared`。 */
    var cleared: Boolean = false
        private set

    override fun onCleared() {
        cleared = true
    }
}

/**
 * 外壳测试的条目注册。
 *
 * 首页页记录 ViewModel 实例，并提供进入子页面、打开编辑小组件面板与打开搜索的按钮；"全部应用"页与
 * 编辑小组件面板注册为探针内容。编辑小组件面板压进首页顶层的返回记录，供外壳验证入口与关闭。
 */
internal fun probeInstaller(observed: MutableList<ProbeViewModel> = mutableListOf()): EntryInstaller =
    EntryInstaller { scope ->
        scope.registerProbeEntries(observed = observed)
    }

private fun EntryProviderScope<NavKey>.registerProbeEntries(observed: MutableList<ProbeViewModel>) {
    destination<Home> {
        val navigator = LocalMaiNavigator.current
        val search = LocalGlobalSearch.current
        val viewModel: ProbeViewModel = viewModel()
        SideEffect { observed += viewModel }
        Column {
            Text(text = "home-page")
            MaiButton(text = "前进", onClick = { navigator.navigate(TestChild) })
            MaiButton(text = "编辑小组件", onClick = { navigator.navigate(HomeCards) })
            MaiButton(text = "搜索", onClick = { search.open() })
        }
    }
    destination<Settings> { Text(text = "settings-page") }
    destination<TestChild> {
        val navigator = LocalMaiNavigator.current
        Column {
            Text(text = "child-page")
            MaiButton(text = "回到首页", onClick = navigator::popToStart)
        }
    }
    destination<ModuleCatalog> { Text(text = "catalog-page") }
    destination<HomeCards>(metadata = MaiOverlays.bottomSheet()) { Text(text = "cards-page") }
    destination<TestModuleNews> { Text(text = "module-news") }
    destination<TestModuleAbout> { Text(text = "module-about") }
    destination<TestModuleInstance> { Text(text = "module-instance") }
    destination<TestModuleLongLabel> { Text(text = "module-long-label") }
    destination<TestModuleExtra> { Text(text = "module-extra") }
}

/** 测试模块：运行分组，标题取外壳测试的中性应用名。 */
internal val moduleNews: ModuleDescriptor =
    ModuleDescriptor(
        id = "news",
        group = AreaGroup.Run,
        title = R.string.test_module_news_title,
        shortTitle = R.string.test_module_news_short_title,
        icon = MaiIcons.Domain.statistics,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleNews,
        mountable = true,
    )

/** 测试模块：运行分组。 */
internal val moduleAbout: ModuleDescriptor =
    ModuleDescriptor(
        id = "about",
        group = AreaGroup.Run,
        title = R.string.test_module_about_title,
        shortTitle = R.string.test_module_about_short_title,
        icon = MaiIcons.Status.info,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleAbout,
        mountable = true,
    )

/** 测试模块：配置分组。 */
internal val moduleInstance: ModuleDescriptor =
    ModuleDescriptor(
        id = "instance",
        group = AreaGroup.Configure,
        title = R.string.test_module_instance_title,
        shortTitle = R.string.test_module_instance_short_title,
        icon = MaiIcons.Domain.connection,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleInstance,
        mountable = true,
    )

/** 测试模块：简称长于两个字，底栏标签需要单行省略。 */
internal val moduleLongLabel: ModuleDescriptor =
    ModuleDescriptor(
        id = "long-label",
        group = AreaGroup.Interact,
        title = R.string.test_module_long_title,
        shortTitle = R.string.test_module_long_short_title,
        icon = MaiIcons.Domain.expert,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleLongLabel,
        mountable = true,
    )

/** 测试模块：交互分组，补齐五项底栏的样本。 */
internal val moduleExtra: ModuleDescriptor =
    ModuleDescriptor(
        id = "extra",
        group = AreaGroup.Interact,
        title = R.string.test_module_extra_title,
        shortTitle = R.string.test_module_extra_short_title,
        icon = MaiIcons.Domain.chat,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleExtra,
        mountable = true,
    )

/** 测试模块列表：三个分组。 */
internal val testModules: List<ModuleDescriptor> =
    listOf(moduleAbout, moduleInstance, moduleNews, moduleLongLabel, moduleExtra)

/** 默认的底栏挂载：两个模块，加上首页共三项。 */
internal val testNavModules: List<ModuleDescriptor> = listOf(moduleNews, moduleAbout)

/** 五项底栏的样本：首页加四个挂载模块。 */
internal val testFiveNavModules: List<ModuleDescriptor> =
    listOf(moduleNews, moduleAbout, moduleInstance, moduleLongLabel)
