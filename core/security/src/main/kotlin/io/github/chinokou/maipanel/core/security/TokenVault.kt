package io.github.chinokou.maipanel.core.security

/**
 * 按 [CredentialRef] 存取凭证（docs/ARCHITECTURE.md §9.1 第 1 条）。
 *
 * 方法都是挂起的：读写涉及磁盘与加密。[read] 在没有条目时返回 null；[delete] 在条目不存在时
 * 不做任何事。
 *
 * 实现方在 `app/platform/security`：用 Android Keystore 生成的 AES-GCM 密钥加密 vault 文件，
 * 密钥不绑定用户身份验证，应用锁定时后台传输仍能读取凭证；密钥失效时清空 vault，全部实例进入
 * `NeedsLogin`（§9.1 第 2 条）。
 *
 * 删除必须可靠：删除实例、关闭记住令牌或更换令牌时，本地条目必须按调用方要求消失。实现遇到不可恢复的失败
 * （密钥失效、vault 文件无法解密等）时清空整个 vault 并让后续 [read] 返回 null，向外只抛出文件
 * 系统或加密库的具体异常类型，不把失败伪装成删除成功。
 */
public interface TokenVault {
    /** 读取 [ref] 对应的凭证；没有条目时返回 null。 */
    public suspend fun read(ref: CredentialRef): Secret?

    /** 写入 [ref] 对应的凭证，已有条目被替换。 */
    public suspend fun write(
        ref: CredentialRef,
        secret: Secret,
    )

    /**
     * 删除 [ref] 对应的凭证；条目不存在时不做任何事。
     *
     * 实现必须保证调用返回后条目不再可读；不可恢复的失败按接口 KDoc 的约定清空 vault 并让
     * 后续读取返回 null。
     */
    public suspend fun delete(ref: CredentialRef)
}
