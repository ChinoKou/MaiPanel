package io.github.chinokou.maipanel.core.network.raw

import java.time.Duration

/**
 * 一个原始响应（docs/ARCHITECTURE.md §6.6 第 7 条）。
 *
 * HTTP 状态与响应头原样返回，调用方自己解释内容。[elapsed] 从发出请求到读完响应体。
 *
 * @param status HTTP 状态码。
 * @param headers 全部响应头，保持服务端给出的顺序。
 * @param contentType 响应的内容类型；没有时为 null。
 * @param body 响应体字节，最多 8 MiB。
 * @param truncated 响应体超过上限被截断时为 true。
 * @param elapsed 从发出请求到读完响应体的耗时。
 */
public data class RawResponse(
    public val status: Int,
    public val headers: List<Pair<String, String>>,
    public val contentType: String?,
    public val body: ByteArray,
    public val truncated: Boolean,
    public val elapsed: Duration,
)
