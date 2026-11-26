package io.github.chinokou.maipanel.core.data.panel.connection

import kotlinx.serialization.Serializable

/**
 * 实例档案的稳定标识（docs/ARCHITECTURE.md §6.1）。
 *
 * 实例改名或改地址后标识不变，会话重建与本地持久化外键都以它作为索引。
 */
@JvmInline
@Serializable
public value class ProfileId(
    public val value: String,
) {
    init {
        require(value.isNotBlank()) { "实例标识不能为空" }
    }
}
