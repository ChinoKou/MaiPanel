package io.github.chinokou.maipanel.core.contract.reasoning

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** 从服务端 `prompt_html_uri` 解析出的单次推理记录定位目标。 */
public data class PromptHtmlUriTarget(
    public val stage: String,
    public val session: String,
    public val stem: String,
)

/** 从 `maisaka_monitor` 或推理日志的 `prompt_html_uri` 提取 `stage/session/stem`。 */
public object PromptHtmlUriParser {
    public fun parse(uri: String?): PromptHtmlUriTarget? {
        val raw: String = uri?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val pathParam: String =
            if (raw.contains("path=")) {
                val queryPart: String = raw.substringAfter('?', "")
                queryPart
                    .split('&')
                    .firstOrNull { it.startsWith("path=") }
                    ?.substringAfter("path=")
                    ?.let { encoded ->
                        runCatching { URLDecoder.decode(encoded, StandardCharsets.UTF_8.name()) }.getOrDefault(encoded)
                    }.orEmpty()
            } else {
                raw
            }
        val normalized: String = pathParam.replace('\\', '/').trimStart('/')
        val segments: List<String> = normalized.split('/').filter(String::isNotBlank)
        if (segments.size < 3) return null
        val fileName: String = segments.last()
        val stem: String = fileName.substringBeforeLast('.')
        val session: String = segments[segments.size - 2]
        val stage: String = segments[segments.size - 3]
        if (stage.isBlank() || session.isBlank() || stem.isBlank()) return null
        return PromptHtmlUriTarget(stage = stage, session = session, stem = stem)
    }
}
