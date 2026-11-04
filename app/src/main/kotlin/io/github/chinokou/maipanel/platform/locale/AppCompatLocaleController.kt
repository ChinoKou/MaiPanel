package io.github.chinokou.maipanel.platform.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import io.github.chinokou.maipanel.core.common.platform.LocaleController

/**
 * 用系统的按应用语言设置读写界面语言（docs/ARCHITECTURE.md §12 第 2 条）。
 *
 * 空列表表示跟随系统：读取时 `LocaleListCompat` 给出空串，按逗号分隔后过滤空项；写入时传
 * `LocaleListCompat.getEmptyLocaleList()`。设置可能重建宿主 Activity。
 */
internal class AppCompatLocaleController : LocaleController {
    override fun current(): List<String> =
        AppCompatDelegate
            .getApplicationLocales()
            .toLanguageTags()
            .split(SEPARATOR)
            .filter { tag -> tag.isNotEmpty() }

    override fun apply(tags: List<String>) {
        val locales: LocaleListCompat =
            if (tags.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tags.joinToString(SEPARATOR))
            }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}

private const val SEPARATOR: String = ","
