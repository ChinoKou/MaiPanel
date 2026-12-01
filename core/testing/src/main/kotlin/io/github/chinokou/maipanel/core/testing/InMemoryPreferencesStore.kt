package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import java.io.IOException

/**
 * 内存实现的 [PreferencesStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 行为与 SQLite 实现一致：`update` 以纯函数变换当前设置并立即对订阅方发出新值。
 * 传入 [writeFailure] 时 `update` 每次抛出它，用于验证写入失败时调用方的结果与设置内容；
 * 读取与已保存的值不受影响。
 *
 * `holdRead` 为 true 时第一次读取停在 [allowRead] 之前，用于验证外壳在读取完成前只显示中性启动外观；
 * [setReadFailure] 让读取抛出 `IOException`，用于验证读取失败的启动错误与重试。
 *
 * @param initial 初始设置。
 * @param writeFailure 写入时抛出的失败；为 null 时写入成功。
 * @param holdRead 是否暂停第一次读取直到 [allowRead]。
 * @param readFailure 读取时抛出的失败；为 null 时读取成功。
 */
public class InMemoryPreferencesStore(
    initial: AppPreferences = AppPreferences(),
    private val writeFailure: IOException? = null,
    holdRead: Boolean = false,
    private var readFailure: IOException? = null,
    private var clientDeviceId: String? = null,
) : PreferencesStore {
    private val mutable: MutableStateFlow<AppPreferences> = MutableStateFlow(initial)
    private val gate: CompletableDeferred<Unit> = CompletableDeferred()
    private val clientIdLock: Any = Any()

    init {
        if (!holdRead) {
            gate.complete(Unit)
        }
    }

    override val preferences: Flow<AppPreferences> =
        flow {
            gate.await()
            readFailure?.let { failure -> throw failure }
            emitAll(mutable)
        }

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        writeFailure?.let { failure -> throw failure }
        mutable.update(transform)
    }

    override suspend fun ensureClientDeviceId(): String =
        synchronized(clientIdLock) {
            clientDeviceId ?: "maipanel-test00000001".also { generated -> clientDeviceId = generated }
        }

    /** 放行第一次读取；重复调用没有副作用。 */
    public fun allowRead() {
        gate.complete(Unit)
    }

    /** 设置下一次读取的失败；传 null 恢复成功读取。 */
    public fun setReadFailure(failure: IOException?) {
        readFailure = failure
    }
}
