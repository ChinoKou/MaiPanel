package io.github.chinokou.maipanel.core.data.profile

/**
 * 实例档案的标识（docs/ARCHITECTURE.md §6.1）。
 *
 * 值由创建实例时生成的 UUID 文字给出。
 */
@JvmInline
public value class ProfileId(
    public val value: String,
)
