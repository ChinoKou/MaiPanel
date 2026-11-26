package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.security.Secret
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型条目与任务分配的类型化解析（docs/ARCHITECTURE.md §11.8）。 */
class ModelConfigDtosTest {
    @Test
    fun modelEntryUsesDefaultsAndKeepsUnknownKeys() {
        val parsed: ModelEntry = ModelEntryParser.parse(JsonObject(mapOf("name" to JsonPrimitive("聊天模型"))))

        assertEquals("聊天模型", parsed.name)
        assertEquals("", parsed.modelIdentifier)
        assertEquals("", parsed.apiProvider)
        assertEquals(DEFAULT_MODEL_TYPE, parsed.modelType)
        assertFalse(parsed.visual)
        assertTrue(parsed.extraParams.isEmpty())

        val withUnknown: ModelEntry =
            ModelEntryParser.parse(
                JsonObject(
                    mapOf(
                        "name" to JsonPrimitive("a"),
                        "model_identifier" to JsonPrimitive("a-1"),
                        "api_provider" to JsonPrimitive("P"),
                        "model_type" to JsonPrimitive("embedding"),
                        "visual" to JsonPrimitive(true),
                        "extra_params" to JsonObject(mapOf("temperature" to JsonPrimitive(0.5))),
                        "future_key" to JsonObject(mapOf("nested" to JsonPrimitive("保留"))),
                    ),
                ),
            )
        assertEquals("embedding", withUnknown.modelType)
        assertTrue(withUnknown.visual)
        assertEquals(
            0.5,
            withUnknown.extraParams["temperature"]
                ?.jsonPrimitive
                ?.content
                ?.toDouble(),
        )
        assertEquals(
            "保留",
            withUnknown.unknown["future_key"]
                ?.jsonObject
                ?.get("nested")
                ?.jsonPrimitive
                ?.content,
        )

        val encoded: JsonObject = ModelEntryParser.encode(withUnknown)
        assertEquals(
            "保留",
            encoded["future_key"]
                ?.jsonObject
                ?.get("nested")
                ?.jsonPrimitive
                ?.content,
        )
        assertEquals("a-1", encoded["model_identifier"]?.jsonPrimitive?.content)
    }

    @Test
    fun malformedModelEntryThrows() {
        val failure: Throwable? = runCatching { ModelEntryParser.parse(JsonPrimitive("not-object")) }.exceptionOrNull()

        assertIs<SerializationException>(failure)
    }

    @Test
    fun taskAssignmentDefaultsAndUnknownKeys() {
        val parsed: TaskAssignment =
            TaskAssignmentParser.parse(
                taskName = "planner",
                element = JsonObject(mapOf("model_list" to JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive(1), JsonPrimitive("b"))))),
            )

        assertEquals("planner", parsed.taskName)
        assertEquals(listOf("a", "b"), parsed.modelNames, "非字符串元素被忽略")
        val withUnknown: TaskAssignment =
            TaskAssignmentParser.parse(
                taskName = "planner",
                element = JsonObject(mapOf("model_list" to JsonArray(emptyList()), "max_length" to JsonPrimitive(1))),
            )
        assertEquals(
            1,
            TaskAssignmentParser
                .encode(withUnknown)["max_length"]
                ?.jsonPrimitive
                ?.content
                ?.toInt(),
        )
        assertTrue(TaskAssignmentParser.parse("replyer", JsonPrimitive("bad")).modelNames.isEmpty())
    }

    @Test
    fun documentHelpersRoundTripTypedSections() {
        val document: ModelConfigDocument =
            ModelConfigDocument(
                apiProviders = emptyList(),
                rest =
                    JsonObject(
                        mapOf(
                            MODELS_SECTION to JsonArray(listOf(ModelEntryParser.encode(ModelEntry(name = "model-a")))),
                            MODEL_TASK_CONFIG_SECTION to
                                JsonObject(
                                    mapOf("planner" to TaskAssignmentParser.encode(TaskAssignment("planner", listOf("model-a")))),
                                ),
                        ),
                    ),
            )

        assertEquals("model-a", document.modelEntriesTyped().single().name)
        assertEquals(listOf("model-a"), document.taskAssignmentsTyped().single().modelNames)
        val updated: ModelConfigDocument =
            document.withTaskAssignments(listOf(TaskAssignment("planner", listOf("model-a", "model-b"))))
        assertEquals(listOf("model-a", "model-b"), updated.taskAssignmentsTyped().single().modelNames)
    }

    @Test
    fun presentSecretIsReadableInProviders() {
        val provider: ApiProviderEntry =
            parseApiProvider(
                JsonObject(
                    mapOf(
                        "name" to JsonPrimitive("P"),
                        "base_url" to JsonPrimitive("https://example.invalid"),
                        "api_key" to JsonPrimitive("secret-value"),
                    ),
                ),
            )

        assertEquals(Secret.of("secret-value"), provider.apiKey)
        assertNull(parseApiProvider(JsonObject(mapOf("name" to JsonPrimitive("P"), "base_url" to JsonPrimitive("u")))).apiKey)
    }
}
