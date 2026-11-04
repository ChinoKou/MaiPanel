package io.github.chinokou.maipanel.core.common.platform

/**
 * 按应用语言的读写入口（docs/ARCHITECTURE.md §5.1、§11.9 第 1 条）。
 *
 * 界面语言由系统的按应用语言设置保存，不进入 `PreferencesStore`（§8 第 2 条）。
 * 生产实现基于 `AppCompatDelegate`，由 `:app` 的 `platform/locale` 提供。
 */
public interface LocaleController {
    /** 当前的应用语言标签；空列表表示跟随系统。 */
    public fun current(): List<String>

    /** 设置应用语言标签；空列表表示跟随系统。调用可能重建宿主 Activity。 */
    public fun apply(tags: List<String>)
}
