package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.network.pipeline.parseRetryAfter
import okhttp3.Headers
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `Retry-After` 的解析（RFC 9110 §10.2.3、docs/ARCHITECTURE.md §6.4）。 */
class RetryAfterTest {
    private val now: Instant = Instant.parse("2026-11-03T00:00:00Z")

    @Test
    fun seconds() {
        assertEquals(Duration.ofSeconds(120), parseRetryAfter(headers("120"), now))
    }

    @Test
    fun date() {
        val retryAt: Instant = now.plusSeconds(30)

        assertEquals(Duration.ofSeconds(30), parseRetryAfter(headers(httpDate(retryAt)), now))
    }

    @Test
    fun pastDateIsZero() {
        assertEquals(Duration.ZERO, parseRetryAfter(headers("Sun, 06 Nov 1994 08:49:37 GMT"), now))
    }

    @Test
    fun emptyValue() {
        assertNull(parseRetryAfter(headers(""), now))
    }

    @Test
    fun missingOrInvalid() {
        assertNull(parseRetryAfter(Headers.headersOf(), now))
        assertNull(parseRetryAfter(headers("soon"), now))
    }

    private fun headers(value: String): Headers = Headers.headersOf("Retry-After", value)

    private fun httpDate(instant: Instant): String =
        DateTimeFormatter
            .ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
            .withZone(ZoneOffset.UTC)
            .format(instant)
}
