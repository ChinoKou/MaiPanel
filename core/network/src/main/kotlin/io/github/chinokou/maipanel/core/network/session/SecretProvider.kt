package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.security.Secret

/**
 * 当前会话的凭证来源（docs/ARCHITECTURE.md §6.1、§6.3）。
 *
 * 请求管线每次请求都重新读取，不在会话中缓存凭证。返回 null 表示当前没有凭证，请求不带 Cookie。
 */
public fun interface SecretProvider {
    /** 取得当前凭证；没有凭证时返回 null。 */
    public fun currentSecret(): Secret?
}
