package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

/**
 * 内存实现的 [PreferencesStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 行为与 DataStore 实现一致：`update` 以纯函数变换当前设置并立即对订阅方发出新值。[close] 不做任何事。
 * 传入 [writeFailure] 时 `update` 每次抛出它，用于验证写入失败时调用方的结果与设置内容；
 * 读取与已保存的值不受影响。
 */
public class InMemoryPreferencesStore(
    initial: AppPreferences = AppPreferences(),
    private val writeFailure: IOException? = null,
) : PreferencesStore {
    private val mutable: MutableStateFlow<AppPreferences> = MutableStateFlow(initial)

    override val preferences: Flow<AppPreferences> = mutable.asStateFlow()

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        writeFailure?.let { failure -> throw failure }
        mutable.update(transform)
    }

    override fun close() {}
}
