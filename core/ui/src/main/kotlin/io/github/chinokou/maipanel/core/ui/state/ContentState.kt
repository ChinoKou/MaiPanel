package io.github.chinokou.maipanel.core.ui.state

import io.github.chinokou.maipanel.core.common.result.ApiError

/**
 * 页面内容状态（docs/ARCHITECTURE.md §11.6 第 1 条）。
 *
 * `ApiError` 到界面文案的映射只发生在状态容器中，页面不自行解释错误。
 */
public sealed interface ContentState<out T> {
    /** 正在读取内容。 */
    public data object Loading : ContentState<Nothing>

    /** 内容为空；空状态的文案与操作由页面给出。 */
    public data object Empty : ContentState<Nothing>

    /** 有内容可显示；[partialErrors] 非空表示部分内容加载失败。 */
    public data class Content<out T>(
        public val value: T,
        public val partialErrors: List<ApiError> = emptyList(),
    ) : ContentState<T>

    /** 读取失败。 */
    public data class Failed(
        public val error: ApiError,
    ) : ContentState<Nothing>
}

/** 写入操作的状态（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
public sealed interface SubmitState {
    /** 没有进行中的写入。 */
    public data object Idle : SubmitState

    /** 正在提交。 */
    public data object Submitting : SubmitState

    /** 提交成功。 */
    public data object Succeeded : SubmitState

    /** 提交失败。 */
    public data class Failed(
        public val error: ApiError,
    ) : SubmitState
}
