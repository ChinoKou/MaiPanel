package io.github.chinokou.maipanel.platform.logging

import android.util.Log
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore

/**
 * Android 平台的 [Logger] 实现，脱敏后写入 Logcat 并异步投递到本机 [PanelLogStore] 队列批量落盘。
 */
internal class AndroidLogger(
    private val store: PanelLogStore,
) : Logger {
    override fun debug(message: String) {
        log(Log.DEBUG, "DEBUG", message)
    }

    override fun info(message: String) {
        log(Log.INFO, "INFO", message)
    }

    override fun warn(
        message: String,
        error: Throwable?,
    ) {
        log(Log.WARN, "WARN", message, error)
    }

    override fun error(
        message: String,
        error: Throwable?,
    ) {
        log(Log.ERROR, "ERROR", message, error)
    }

    private fun log(
        priority: Int,
        level: String,
        message: String,
        throwable: Throwable? = null,
    ) {
        val text: String =
            if (throwable == null) {
                sanitize(message)
            } else {
                "${sanitize(message)} (${throwable::class.simpleName ?: "Throwable"})"
            }
        Log.println(priority, TAG, text)
        if (priority >= Log.DEBUG) {
            store.enqueue(level, text)
        }
    }

    private fun sanitize(message: String): String =
        message
            .lineSequence()
            .firstOrNull()
            .orEmpty()
            .take(512)

    private companion object {
        const val TAG: String = "MaiPanel"
    }
}
