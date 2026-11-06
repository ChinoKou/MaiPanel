package io.github.chinokou.maipanel.core.navigation.shell

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 功能目录的 NavKey，只用于恢复旧保存状态（docs/ARCHITECTURE.md §10.2）。
 *
 * 功能目录不再作为顶层目的地；本类型保留反序列化能力，不注册条目、不出现在任何顶层清单里，
 * 旧保存状态恢复后由恢复校验丢弃。
 */
@Deprecated("功能目录不再作为顶层目的地；本类型只用于反序列化旧保存状态。")
@Serializable
public data object Catalog : Destination
