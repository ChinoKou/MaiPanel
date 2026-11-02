package io.github.chinokou.maipanel.core.security

/**
 * 实例档案对 TokenVault 条目的不透明引用（docs/ARCHITECTURE.md §6.1 第 1 条、§9.1 第 1 条）。
 *
 * 值由实例 id 推出，不含任何凭证内容。档案只保存这个引用，凭证本身只存在于 vault 中。
 */
@JvmInline
public value class CredentialRef(
    public val value: String,
)
