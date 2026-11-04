package io.github.chinokou.maipanel.platform.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 按应用语言的读写（docs/ARCHITECTURE.md §12 第 2 条）。
 *
 * 在 API 33 以下运行：API 33 及以上 `AppCompatDelegate` 转发给框架的 `LocaleManager`，
 * Robolectric 没有该服务的实现；本项目在 API 33 以下使用 AppCompat 的保存路径。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class LocaleControllerTest {
    private val controller = AppCompatLocaleController()

    @After
    fun resetLocales() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
    }

    @Test
    fun emptyLocalesFollowTheSystem() {
        controller.apply(tags = emptyList())
        assertEquals(emptyList<String>(), controller.current())
    }

    @Test
    fun twoTagsRoundTrip() {
        controller.apply(tags = listOf("zh-CN", "en-US"))
        assertEquals(listOf("zh-CN", "en-US"), controller.current())
    }
}
