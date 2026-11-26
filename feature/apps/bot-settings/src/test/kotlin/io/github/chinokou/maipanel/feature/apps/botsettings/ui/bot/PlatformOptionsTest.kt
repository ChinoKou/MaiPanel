package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 平台列表解析：`bot.platform` 与 `bot.platforms` 的 `platform:账号`（docs/ARCHITECTURE.md §11.8）。 */
class PlatformOptionsTest {
    @Test
    fun parsesPrimaryAndColonEntries() {
        val config: JsonObject =
            buildJsonObject {
                put(
                    "bot",
                    buildJsonObject {
                        put("platform", JsonPrimitive("qq"))
                        put("platforms", JsonArray(listOf(JsonPrimitive("telegram:123"), JsonPrimitive("qq:456"))))
                    },
                )
            }
        assertEquals(listOf("qq", "telegram"), platformOptionsOf(config))
    }

    @Test
    fun trimsDropsBlanksAndDeduplicates() {
        val config: JsonObject =
            buildJsonObject {
                put(
                    "bot",
                    buildJsonObject {
                        put("platform", JsonPrimitive(" qq "))
                        put(
                            "platforms",
                            JsonArray(
                                listOf(
                                    JsonPrimitive(""),
                                    JsonPrimitive("  :123"),
                                    JsonPrimitive("qq:1"),
                                    JsonPrimitive("telegram:2"),
                                ),
                            ),
                        )
                    },
                )
            }
        assertEquals(listOf("qq", "telegram"), platformOptionsOf(config))
    }

    @Test
    fun missingBotOrInvalidValuesYieldEmptyList() {
        assertEquals(emptyList<String>(), platformOptionsOf(JsonObject(emptyMap())))
        assertEquals(
            emptyList<String>(),
            platformOptionsOf(buildJsonObject { put("bot", JsonPrimitive("qq")) }),
        )
        assertEquals(
            emptyList<String>(),
            platformOptionsOf(
                buildJsonObject {
                    put("bot", buildJsonObject { put("platforms", JsonArray(listOf(JsonPrimitive(3)))) })
                },
            ),
        )
    }

    @Test
    fun keyNameIsStable() {
        assertEquals("platform_options", PlatformOptionsKey.name)
        assertTrue(platformOptionsOf(JsonObject(emptyMap())).isEmpty())
    }

    @Test
    fun blankPlatformOptionOnlyForSpecificChat() {
        assertFalse("" in learningPlatformChoices(options = listOf("qq"), current = "qq"))
        assertFalse("" in learningPlatformChoices(options = listOf("qq"), current = ""))
        assertEquals(
            listOf("", "qq"),
            learningPlatformChoices(options = listOf("qq"), current = "qq", allowAllPlatforms = true),
        )
        assertEquals(
            listOf("", "qq", "telegram"),
            learningPlatformChoices(options = listOf("qq"), current = "telegram", allowAllPlatforms = true),
        )
    }
}
