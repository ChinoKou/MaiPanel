package io.github.chinokou.maipanel.feature.expert.ui.response

import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.contract.raw.RawJsonResult
import io.github.chinokou.maipanel.core.contract.raw.parseRawJson
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import java.time.Duration
import java.util.Locale

/** 响应的查看方式（docs/ARCHITECTURE.md §7.4 第 2 条）。 */
internal enum class ResponseView {
    /** JSON 树。 */
    Json,

    /** 原始文本。 */
    Text,

    /** 十六进制。 */
    Hex,

    /** 内联图片。 */
    Image,
}

/** JSON 解析失败的位置与说明。 */
internal data class JsonParseError(
    val offset: Int,
    val path: String?,
    val message: String,
)

/** 响应头的一项。 */
internal data class ResponseHeader(
    val name: String,
    val value: String,
)

/**
 * 响应查看器需要的全部显示数据。
 *
 * 这里只有字节、状态、耗时与解析结果，`UiState` 不出现 `core:network` 的类型（docs/ARCHITECTURE.md §11.1）。
 */
internal data class ResponseBodyUi(
    val status: Int,
    val headers: List<ResponseHeader>,
    val contentType: String?,
    val bytes: ByteArray,
    val truncated: Boolean,
    val elapsed: Duration,
    val availableViews: List<ResponseView>,
    val defaultView: ResponseView,
    val jsonRoot: MaiJsonNode?,
    val jsonError: JsonParseError?,
)

/**
 * 由原始响应生成显示数据（docs/ARCHITECTURE.md §7.4 第 2 条）。
 *
 * 内容类型为 JSON 或响应体可以解析为 JSON 时默认显示 JSON 树；图片默认显示图片；文本默认显示文本；
 * 其余默认显示十六进制。可切换的查看方式包含全部适用的形式。解析在调用方的计算调度器上执行。
 */
internal fun responseBodyUi(response: RawResponse): ResponseBodyUi {
    val mediaType: String? =
        response.contentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
    val isImage: Boolean = mediaType?.startsWith("image/") == true
    val parsed: RawJsonResult? = if (isImage) null else parseRawJson(response.body)
    val jsonRoot: MaiJsonNode? = (parsed as? RawJsonResult.Parsed)?.root
    val jsonError: JsonParseError? =
        when (parsed) {
            null, is RawJsonResult.Parsed -> null
            is RawJsonResult.Invalid -> JsonParseError(offset = parsed.offset, path = parsed.path, message = parsed.message)
        }
    val availableViews: List<ResponseView> =
        when {
            isImage -> listOf(ResponseView.Image, ResponseView.Hex)
            jsonRoot != null -> listOf(ResponseView.Json, ResponseView.Text, ResponseView.Hex)
            else -> listOf(ResponseView.Text, ResponseView.Hex)
        }
    val defaultView: ResponseView =
        when {
            isImage -> ResponseView.Image
            jsonRoot != null -> ResponseView.Json
            mediaType?.startsWith("text/") == true || jsonError != null -> ResponseView.Text
            else -> ResponseView.Hex
        }
    return ResponseBodyUi(
        status = response.status,
        headers = response.headers.map { (name, value) -> ResponseHeader(name = name, value = value) },
        contentType = response.contentType,
        bytes = response.body,
        truncated = response.truncated,
        elapsed = response.elapsed,
        availableViews = availableViews,
        defaultView = defaultView,
        jsonRoot = jsonRoot,
        jsonError = jsonError,
    )
}
