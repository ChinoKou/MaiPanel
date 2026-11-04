package io.github.chinokou.maipanel.platform.logging

import android.util.Log
import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.logging.Logger

/**
 * 用 `android.util.Log` 实现的日志入口（docs/ARCHITECTURE.md §9.1 第 3 条）。
 *
 * 标签固定为 `MaiPanel`。调试信息只在调试构建输出，发布构建只输出 info 及以上；
 * 凭证与消息正文由调用方负责不传入。
 */
internal class AndroidLogger : Logger {
    override fun debug(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    override fun info(message: String) {
        Log.i(TAG, message)
    }

    override fun warn(
        message: String,
        error: Throwable?,
    ) {
        Log.w(TAG, message, error)
    }

    override fun error(
        message: String,
        error: Throwable?,
    ) {
        Log.e(TAG, message, error)
    }
}

private const val TAG: String = "MaiPanel"
