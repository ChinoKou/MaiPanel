package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.LocaleController

/** 记录 [LocaleController.apply] 调用、返回最后一次设置值的替身。 */
public class FakeLocaleController(
    initial: List<String> = emptyList(),
) : LocaleController {
    private var tags: List<String> = initial

    private val mutableApplied: MutableList<List<String>> = mutableListOf()

    /** 已经收到的 `apply` 调用，按调用顺序。 */
    public val applied: List<List<String>>
        get() = mutableApplied.toList()

    override fun current(): List<String> = tags

    override fun apply(tags: List<String>) {
        this.tags = tags
        mutableApplied += tags
    }
}
