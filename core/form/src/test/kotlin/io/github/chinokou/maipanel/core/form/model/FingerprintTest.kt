package io.github.chinokou.maipanel.core.form.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 基线指纹对键序不敏感（docs/ARCHITECTURE.md §11.6 第 7 条）。 */
class FingerprintTest {
    @Test
    fun equivalentObjectsWithDifferentKeyOrderShareFingerprint() {
        val first: JsonObject =
            buildJsonObject {
                put(
                    "bot",
                    buildJsonObject {
                        put("nickname", "麦麦")
                        put("platform", "qq")
                    },
                )
                put("inner", buildJsonObject { put("version", "1.3.19") })
            }
        val second: JsonObject =
            buildJsonObject {
                put("inner", buildJsonObject { put("version", "1.3.19") })
                put(
                    "bot",
                    buildJsonObject {
                        put("platform", "qq")
                        put("nickname", "麦麦")
                    },
                )
            }

        assertEquals(first.fingerprint(), second.fingerprint())
        assertEquals("SHA-256 的十六进制长度为 64", 64, first.fingerprint().length)
    }

    @Test
    fun differentValuesHaveDifferentFingerprints() {
        val first: JsonObject = buildJsonObject { put("nickname", "麦麦") }
        val second: JsonObject = buildJsonObject { put("nickname", "麦子") }

        assertNotEquals(first.fingerprint(), second.fingerprint())
    }

    @Test
    fun arraysKeepOrderInFingerprint() {
        val first: JsonObject =
            buildJsonObject { put("values", JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b")))) }
        val second: JsonObject =
            buildJsonObject { put("values", JsonArray(listOf(JsonPrimitive("b"), JsonPrimitive("a")))) }

        assertNotEquals(first.fingerprint(), second.fingerprint())
    }
}
