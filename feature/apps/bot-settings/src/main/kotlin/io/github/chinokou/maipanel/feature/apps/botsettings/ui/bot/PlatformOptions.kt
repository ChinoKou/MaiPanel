package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.form.ui.FormEditorKey
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 专用编辑器读取的平台列表。 */
internal object PlatformOptionsKey : FormEditorKey<List<String>>("platform_options")

/**
 * 从整棵配置解析平台列表：`bot.platform` 与 `bot.platforms` 中的 `platform:账号` 取冒号前，
 * 去空、去重，保持出现顺序。
 */
internal fun platformOptionsOf(config: JsonObject): List<String> {
    val bot: JsonObject = config["bot"] as? JsonObject ?: return emptyList()
    val primary: String? = (bot["platform"] as? JsonPrimitive)?.takeIf { value -> value.isString }?.content
    val others: List<String> =
        (bot["platforms"] as? JsonArray)
            .orEmpty()
            .mapNotNull { element -> (element as? JsonPrimitive)?.takeIf { value -> value.isString }?.content }
    return (listOfNotNull(primary) + others)
        .map { value -> value.substringBefore(':').trim() }
        .filter { value -> value.isNotEmpty() }
        .distinct()
}
