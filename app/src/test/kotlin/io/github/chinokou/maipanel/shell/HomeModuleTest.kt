package io.github.chinokou.maipanel.shell

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 首页模块描述的唯一来源（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页不在模块注册表中：外壳与 `feature:home` 共用 `core:navigation` 的常量。这里核对图标标识与
 * 图标集一致、两个字符串资源都有取值，避免两处各写一份描述后失配。
 */
@RunWith(AndroidJUnit4::class)
class HomeModuleTest {
    @Test
    fun homeDescriptionMatchesTheIconSetAndResources() {
        assertEquals(MaiIcons.Navigation.home, HomeModule.icon, "首页图标取图标集中已有的 home 标识")

        val context: Context = ApplicationProvider.getApplicationContext()
        assertTrue(context.getString(HomeModule.title).isNotBlank())
        assertTrue(context.getString(HomeModule.shortTitle).isNotBlank())
    }
}
