package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.security.Secret
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [SessionCredentialCache] 的读写与替换（docs/ARCHITECTURE.md §9.1）。 */
class SessionCredentialCacheTest {
    @Test
    fun initialIsNull() {
        val cache: SessionCredentialCache = SessionCredentialCache()

        assertNull(cache.currentSecret(), "新建缓存没有凭证")
    }

    @Test
    fun replaceWritesLatest() {
        val cache: SessionCredentialCache = SessionCredentialCache()
        val first: Secret = Secret.of("first-token")
        val second: Secret = Secret.of("second-token")

        cache.replace(first)
        assertEquals(first, cache.currentSecret(), "写入后的读取结果与写入值不一致")

        cache.replace(second)
        assertEquals(second, cache.currentSecret(), "替换后的读取结果与写入值不一致")
    }

    @Test
    fun clearRemovesCredential() {
        val cache: SessionCredentialCache = SessionCredentialCache()
        cache.replace(Secret.of("token"))

        cache.replace(null)

        assertNull(cache.currentSecret(), "清空后不应返回凭证")
    }
}
