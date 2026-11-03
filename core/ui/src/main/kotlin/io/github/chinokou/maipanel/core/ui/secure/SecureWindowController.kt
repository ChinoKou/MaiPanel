package io.github.chinokou.maipanel.core.ui.secure

import android.os.Looper
import android.view.Window
import android.view.WindowManager

/**
 * 窗口 `FLAG_SECURE` 的引用计数（docs/ARCHITECTURE.md §9.2、§11.6 第 12 条）。
 *
 * 窗口标志只有一位，多个页面同时请求保护时按计数共享：从 0 变 1 时加上标志，归零时清除。
 * 只能在主线程调用。
 */
public class SecureWindowController(
    private val window: Window,
) {
    private var holders: Int = 0

    /** 申请保护；第一个申请者加上窗口标志。 */
    public fun acquire() {
        requireMainThread()
        if (holders++ == 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /** 释放保护；最后一个释放者清除窗口标志。 */
    public fun release() {
        requireMainThread()
        if (holders > 0 && --holders == 0) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun requireMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) { "FLAG_SECURE 只能在主线程修改" }
    }
}
