package io.github.chinokou.maipanel.core.network.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 在 Android 主线程上执行同步关闭时，将可能触发网络写入（如 TLS `close_notify`）的清理操作
 * 调度到 IO 调度器执行，防止触发 `NetworkOnMainThreadException`；非主线程（含 JVM 单元测试）直接同步执行。
 */
internal fun runNetworkCloseOffMainThread(
    ioDispatcher: CoroutineDispatcher,
    block: () -> Unit,
) {
    if (isAndroidMainThread()) {
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            block()
        }
    } else {
        block()
    }
}

private val androidMainThread: Thread? by lazy(LazyThreadSafetyMode.PUBLICATION) {
    runCatching {
        val looperClass: Class<*> = Class.forName("android.os.Looper")
        val mainLooper: Any? = looperClass.getMethod("getMainLooper").invoke(null)
        mainLooper?.let { looper -> looperClass.getMethod("getThread").invoke(looper) as? Thread }
    }.getOrNull()
}

private fun isAndroidMainThread(): Boolean {
    val main: Thread = androidMainThread ?: return false
    return Thread.currentThread() === main
}
