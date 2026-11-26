package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile

/**
 * 保存实例档案的结果（docs/ARCHITECTURE.md §6.1、§6.3）。
 *
 * 实例档案与访问令牌在同一个本地数据库事务中原子保存，[sessionState] 记录随后是否执行了重新握手。
 */
public data class ProfileSaveOutcome(
    /** 已写入档案列表的实例。 */
    val profile: BackendProfile,
    /** 保存后执行的握手结果；没有重新握手时为 null。 */
    val sessionState: SessionState?,
)
