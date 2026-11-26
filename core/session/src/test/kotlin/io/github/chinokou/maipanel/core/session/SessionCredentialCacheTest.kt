package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.security.Secret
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

    @Test
    fun acceptIsIgnoredOutsideReceivingState() {
        val cache: SessionCredentialCache = SessionCredentialCache()

        cache.accept(Secret.of("issued-token"))

        assertNull(cache.endReceiving(), "非接收状态下收到的值不应被保留")
        assertNull(cache.currentSecret(), "接收签发值不应改变当前凭证")
    }

    @Test
    fun acceptIsKeptUntilReceivingEnds() {
        val cache: SessionCredentialCache = SessionCredentialCache()
        val issued: Secret = Secret.of("issued-token")
        cache.beginReceiving()

        cache.accept(issued)

        assertEquals(issued, cache.endReceiving(), "接收状态下收到的值应在结束时交付")
        assertNull(cache.endReceiving(), "取出后不应再次交付")
        assertNull(cache.currentSecret(), "接收签发值不应改变当前凭证")
    }

    @Test
    fun beginReceivingDiscardsStaleValue() {
        val cache: SessionCredentialCache = SessionCredentialCache()
        cache.beginReceiving()
        cache.accept(Secret.of("first-issued"))
        cache.endReceiving()

        cache.beginReceiving()

        assertNull(cache.endReceiving(), "重新进入接收状态时应丢弃上一次的值")
    }
}
