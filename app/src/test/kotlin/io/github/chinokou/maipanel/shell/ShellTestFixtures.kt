package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.home.Home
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
 * 首页页记录 ViewModel 实例并提供进入子页面的按钮；子页面提供回到首页根页面的按钮；
 * 设置与模块页面只显示标记文字。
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
            Button(onClick = { navigator.navigate(TestChild) }) { Text(text = "前进") }
            Button(onClick = { search.open() }) { Text(text = "搜索") }
        }
    }
    destination<Settings> { Text(text = "settings-page") }
    destination<TestChild> {
        val navigator = LocalMaiNavigator.current
        Column {
            Text(text = "child-page")
            Button(onClick = navigator::popToStart) { Text(text = "回到首页") }
        }
    }
    destination<TestModuleNews> { Text(text = "module-news") }
    destination<TestModuleAbout> { Text(text = "module-about") }
    destination<TestModuleInstance> { Text(text = "module-instance") }
}

/** 测试模块：运行分组，标题取首页的公告文案。 */
internal val moduleNews: ModuleDescriptor =
    ModuleDescriptor(
        id = "news",
        group = AreaGroup.Run,
        title = io.github.chinokou.maipanel.feature.home.R.string.home_news_title,
        shortTitle = io.github.chinokou.maipanel.feature.home.R.string.home_news_title,
        icon = MaiIcons.Domain.statistics,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleNews,
    )

/** 测试模块：运行分组，标题取设置的应用锁文案（中文排序在"通知"之后）。 */
internal val moduleAbout: ModuleDescriptor =
    ModuleDescriptor(
        id = "about",
        group = AreaGroup.Run,
        title = io.github.chinokou.maipanel.feature.settings.R.string.settings_about_title,
        shortTitle = io.github.chinokou.maipanel.feature.settings.R.string.settings_about_title,
        icon = MaiIcons.Status.info,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleAbout,
    )

/** 测试模块：配置分组。 */
internal val moduleInstance: ModuleDescriptor =
    ModuleDescriptor(
        id = "instance",
        group = AreaGroup.Configure,
        title = io.github.chinokou.maipanel.feature.settings.R.string.settings_instance_title,
        shortTitle = io.github.chinokou.maipanel.feature.settings.R.string.settings_instance_title,
        icon = MaiIcons.Domain.connection,
        keywords = android.R.array.emailAddressTypes,
        entry = TestModuleInstance,
    )

/** 测试模块列表：两个分组。 */
internal val testModules: List<ModuleDescriptor> = listOf(moduleAbout, moduleInstance, moduleNews)
