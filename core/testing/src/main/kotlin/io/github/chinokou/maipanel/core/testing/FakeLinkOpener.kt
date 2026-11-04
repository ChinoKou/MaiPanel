package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult

/**
 * 结果固定、记录收到的地址的 [LinkOpener] 替身（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * [open] 返回构造时给定的结果，调用方据此验证链接打开失败时的界面提示。
 */
public class FakeLinkOpener(
    private val result: LinkResult,
) : LinkOpener {
    private val lock: Any = Any()

    private val mutableOpened: MutableList<String> = mutableListOf()

    /** 收到的地址，按调用顺序。 */
    public val opened: List<String>
        get() = synchronized(lock) { mutableOpened.toList() }

    override fun open(url: String): LinkResult {
        synchronized(lock) { mutableOpened += url }
        return result
    }
}
