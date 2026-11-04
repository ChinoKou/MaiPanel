package io.github.chinokou.maipanel.core.common.coroutines

import javax.inject.Qualifier

/**
 * 编辑器草稿写入使用的应用级协程作用域（docs/ARCHITECTURE.md §8）。
 *
 * 草稿的写入不在 ViewModel 的作用域中启动：条目的 ViewModel 离开组合时被清除，
 * `viewModelScope` 随之取消，写入只能保护已经开始的部分。应用外壳提供
 * `CoroutineScope(SupervisorJob() + 调度器)`，向导的 ViewModel 以 `flushDraft` 在这个作用域中写入。
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FIELD,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.VALUE_PARAMETER,
)
public annotation class DraftScope
