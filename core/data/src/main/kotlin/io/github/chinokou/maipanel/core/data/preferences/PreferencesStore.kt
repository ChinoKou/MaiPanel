package io.github.chinokou.maipanel.core.data.preferences

import kotlinx.coroutines.flow.Flow

/**
 * 应用设置的保存处（docs/ARCHITECTURE.md §8）。
 *
 * 只在用户修改设置时写入。界面语言由系统的按应用语言设置保存，不进入本 Store。
 * 实现方是 DataStore 文件，同一文件只能有一个活动实例，因此本接口继承 [AutoCloseable]。
 */
public interface PreferencesStore : AutoCloseable {
    /** 当前设置；文件更新后发出新值。 */
    public val preferences: Flow<AppPreferences>

    /** 以 [transform] 修改设置并写入文件；[transform] 必须是纯函数。 */
    public suspend fun update(transform: (AppPreferences) -> AppPreferences)
}
