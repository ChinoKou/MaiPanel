package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.VersionCompatibilityDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [ContractJson] 的配置用例（docs/ARCHITECTURE.md §5.4 第 2 条、R6）。 */
class ContractJsonTest {
    @Test
    fun ignoresUnknownFields() {
        val json: String =
            """{"status":"healthy","service":"MaiBot WebUI","unknown_flag":true,"extra":{"nested":[1,2]}}"""

        val health: HealthDto = ContractJson.decodeFromString(json)

        assertEquals("healthy", health.status)
        assertEquals("MaiBot WebUI", health.service)
    }

    @Test
    fun missingRequiredFieldFails() {
        val json: String = """{"status":"compatible","webui_version":"1.2.3"}"""

        val failure: SerializationException =
            assertFailsWith<SerializationException> {
                ContractJson.decodeFromString<VersionCompatibilityDto>(json)
            }

        assertTrue(failure.message.orEmpty().contains("main_program_version"))
    }

    @Test
    fun explicitNullDecodesToDefault() {
        val health: HealthDto = ContractJson.decodeFromString("""{"status":null}""")

        assertNull(health.status)
        assertNull(health.service)
    }

    @Test
    fun explicitNullIsOmittedOnEncode() {
        val encoded: String = ContractJson.encodeToString(NullableFieldDto(note = null))

        assertEquals("{}", encoded)
    }
}

/** 可空且没有默认值的字段：编码时是否写出 null 只由 `explicitNulls` 决定。 */
@Serializable
private data class NullableFieldDto(
    @SerialName("note") val note: String?,
)
