package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.data.profile.BackendProfile

/**
 * 保存实例档案的结果（docs/ARCHITECTURE.md §6.1、§6.3）。
 *
 * 档案写入、本地凭证写入与随后的握手是三个可以分别失败的步骤：界面按 [credentialSaveFailed] 与
 * [sessionState] 分别说明已完成的部分，重试沿用同一个实例 id 与凭证引用。
 */
public data class ProfileSaveOutcome(
    /** 已写入档案列表的实例。 */
    val profile: BackendProfile,
    /** 连接令牌没有写入本机存储；内存缓存保留该凭证供重试保存。 */
    val credentialSaveFailed: Boolean,
    /** 保存后执行的握手结果；没有重新握手时为 null。 */
    val sessionState: SessionState?,
)
