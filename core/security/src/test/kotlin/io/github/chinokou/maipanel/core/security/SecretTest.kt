package io.github.chinokou.maipanel.core.security

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [Secret] 与 [SecretSerializer] 的用例（docs/ARCHITECTURE.md R5）。 */
class SecretTest {
    @Test
    fun toStringMasksValue() {
        val secret: Secret = Secret.of("abc-123")

        assertEquals("Secret(***)", secret.toString())
        assertFalse(secret.toString().contains("abc"))
    }

    @Test
    fun revealReturnsValue() {
        val secret: Secret = Secret.of("abc-123")

        assertEquals("abc-123", secret.reveal())
    }

    @Test
    fun serializerWritesRawValue() {
        val encoded: String = Json.Default.encodeToString(SecretSerializer, Secret.of("abc-123"))

        assertEquals("\"abc-123\"", encoded)
    }

    @Test
    fun equalityByValue() {
        val first: Secret = Secret.of("abc-123")
        val second: Secret = Secret.of("abc-123")
        val different: Secret = Secret.of("abc-456")

        assertTrue(first == second)
        assertEquals(first.hashCode(), second.hashCode())
        assertFalse(first == different)
    }

    @Test
    fun emptyRejected() {
        assertFailsWith<IllegalArgumentException> { Secret.of("") }
    }
}
