package io.github.chinokou.maipanel.core.security

import javax.crypto.SecretKey

/**
 * vault 加密密钥的来源（docs/ARCHITECTURE.md §5.1、§9.1 第 2 条）。
 *
 * 生产实现读写 AndroidKeyStore；测试注入 JCA 软件密钥（`core:testing` 的
 * `SoftwareVaultKeyProvider`）。实现负责在密钥不存在或不可用时新建密钥：接口只暴露取得密钥，
 * 删除失效别名的处理属于实现内部。
 */
public fun interface VaultKeyProvider {
    /** 取得现有密钥；没有可用密钥时新建一个。 */
    public fun key(): SecretKey
}
