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
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.overview.Overview
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef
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

/** 探针页面的目的地：只用于测试外壳的导航与条目注册。 */
@Serializable
internal data object TestChild : Destination

/** 区域页面：运行分组。 */
@Serializable
internal data object TestAreaNews : Destination

/** 区域页面：运行分组。 */
@Serializable
internal data object TestAreaAbout : Destination

/** 区域页面：配置分组。 */
@Serializable
internal data object TestAreaInstance : Destination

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
 * 概览页记录 ViewModel 实例并提供一个进入子页面的按钮；设置与区域页面只显示标记文字。
 */
internal fun probeInstaller(observed: MutableList<ProbeViewModel> = mutableListOf()): EntryInstaller =
    EntryInstaller { scope ->
        scope.registerProbeEntries(observed = observed)
    }

private fun EntryProviderScope<NavKey>.registerProbeEntries(observed: MutableList<ProbeViewModel>) {
    destination<Overview> {
        val navigator = LocalMaiNavigator.current
        val viewModel: ProbeViewModel = viewModel()
        SideEffect { observed += viewModel }
        Column {
            Text(text = "overview-page")
            Button(onClick = { navigator.navigate(TestChild) }) { Text(text = "前进") }
        }
    }
    destination<Settings> { Text(text = "settings-page") }
    destination<TestChild> { Text(text = "child-page") }
    destination<TestAreaNews> { Text(text = "area-news") }
    destination<TestAreaAbout> { Text(text = "area-about") }
    destination<TestAreaInstance> { Text(text = "area-instance") }
}

/** 测试区域：运行分组，标题取概览的公告文案（中文排序在"关于"之前）。 */
internal val areaNews: AreaDescriptor =
    AreaDescriptor(
        id = "news",
        group = AreaGroup.Run,
        title = io.github.chinokou.maipanel.feature.overview.R.string.overview_news_title,
        icon = MaiIcons.Domain.statistics,
        keywords = android.R.array.emailAddressTypes,
        entry = TestAreaNews,
    )

/** 测试区域：运行分组，标题取设置的关于文案。 */
internal val areaAbout: AreaDescriptor =
    AreaDescriptor(
        id = "about",
        group = AreaGroup.Run,
        title = io.github.chinokou.maipanel.feature.settings.R.string.settings_about_title,
        icon = MaiIcons.Status.info,
        keywords = android.R.array.emailAddressTypes,
        entry = TestAreaAbout,
    )

/** 测试区域：配置分组，标题取设置的实例管理文案。 */
internal val areaInstance: AreaDescriptor =
    AreaDescriptor(
        id = "instance",
        group = AreaGroup.Configure,
        title = io.github.chinokou.maipanel.feature.settings.R.string.settings_section_instance,
        icon = MaiIcons.Domain.connection,
        keywords = android.R.array.emailAddressTypes,
        entry = TestAreaInstance,
    )

/** 测试区域列表：两个分组，运行分组内两个区域需要按本地化标题排序。 */
internal val testAreas: List<AreaDescriptor> = listOf(areaAbout, areaInstance, areaNews)
