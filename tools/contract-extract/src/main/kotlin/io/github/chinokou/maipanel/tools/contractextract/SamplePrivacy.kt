package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.nio.file.Path

private val credentialName = Regex("(?i)(?:.*[_-])?(?:token|secret|password|api[_-]?key|cookie|authorization)")
private val tokenValue = Regex("\\b[0-9a-fA-F]{64}\\b")

internal fun sanitize(
    response: JsonObject,
    paths: List<Path>,
): JsonObject {
    val localPaths = paths.map(Path::toString) + System.getProperty("user.home")
    val privatePaths = localPaths.flatMap { listOf(it, it.replace('\\', '/')) }.distinct().sortedByDescending(String::length)

    fun scrub(
        element: JsonElement,
        field: String = "",
    ): JsonElement =
        when (element) {
            is JsonObject -> {
                val name = (element["name"] as? JsonPrimitive)?.content.orEmpty()
                val credential = credentialName.matches(field) || credentialName.matches(name)
                val sensitive = credential || element["x-widget"] == JsonPrimitive("password")
                JsonObject(
                    element.mapValues { (key, value) ->
                        val sensitiveValue = sensitive && key in setOf("default", "example", "examples", "value")
                        when {
                            sensitiveValue && (value.hasText() || value is JsonArray) -> maskSensitiveValue(value)
                            credentialName.matches(key) && value is JsonPrimitive && value.isString -> JsonPrimitive("<已脱敏>")
                            else -> scrub(value, key)
                        }
                    },
                )
            }

            is JsonArray -> {
                JsonArray(element.map { scrub(it, field) })
            }

            is JsonPrimitive -> {
                if (element.isString) {
                    val clean = tokenValue.replace(element.content, "<已脱敏>")
                    JsonPrimitive(privatePaths.fold(clean) { text, path -> text.replace(path, "<已脱敏>", ignoreCase = true) })
                } else {
                    element
                }
            }
        }
    return scrub(response).jsonObject
}

private fun JsonElement.hasText(): Boolean = this is JsonPrimitive && isString && content.isNotEmpty()

private fun maskSensitiveValue(value: JsonElement): JsonElement =
    when (value) {
        is JsonPrimitive -> if (value.hasText()) JsonPrimitive("<已脱敏>") else value
        is JsonArray -> JsonArray(value.map(::maskSensitiveValue))
        is JsonObject -> JsonObject(value.mapValues { (_, entry) -> maskSensitiveValue(entry) })
    }
