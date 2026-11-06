package io.github.chinokou.maipanel.feature.journal.ui.journal

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.feature.journal.R

/**
 * 日志页面的状态（docs/ARCHITECTURE.md §11.1）。
 *
 * 骨架阶段只有空状态的说明文字：实时日志、筛选与跟随在日志端点接入后加入，不定义可用性状态。
 *
 * @param emptyMessage 空状态说明的字符串资源。
 */
internal data class JournalUiState(
    @param:StringRes val emptyMessage: Int = R.string.journal_empty_message,
)
