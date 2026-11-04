package io.github.chinokou.maipanel.core.network.endpoint

import java.util.Locale

/** 服务端端点的协议。 */
public enum class Scheme {
    /** 明文 HTTP；对应的实例档案必须记录用户确认（docs/ARCHITECTURE.md §6.7 第 2 条）。 */
    Http,

    /** HTTPS。 */
    Https,
}

/** 协议在 URL 中的写法。 */
internal val Scheme.wireName: String
    get() =
        when (this) {
            Scheme.Http -> "http"
            Scheme.Https -> "https"
        }

/**
 * 一个实例端点的全部连接信息（docs/ARCHITECTURE.md §6.1）。
 *
 * [host] 只接受 ASCII，构造时归一为小写；国际化域名由实例编辑页在写入前转换为 ASCII 形式。
 * [basePath] 只有三种允许的输入形态：空串、`/`（归一为空串）与以 `/` 开头且不以 `/` 结尾的路径。
 * 构造时校验并归一，之后保持不变；相等性按四个字段的内容判定。
 */
public class ServerEndpoint(
    public val scheme: Scheme,
    host: String,
    public val port: Int,
    basePath: String,
) {
    /** 归一后的 host：ASCII 小写。 */
    public val host: String = normalizeHost(host)

    /** 归一后的 basePath：`/` 变成空串。 */
    public val basePath: String = if (basePath == "/") "" else basePath

    init {
        require(this.host.isNotEmpty()) { "端点 host 不能为空串" }
        require(
            this.host.none { character ->
                character == '/' ||
                    character == ':' ||
                    character == '?' ||
                    character == '#' ||
                    character.isWhitespace()
            },
        ) { "端点 host 不能包含路径、端口、查询、片段或空白：$host" }
        require(port in 1..65535) { "端点 port 必须在 1 到 65535 之间：$port" }
        require(!basePath.contains('?') && !basePath.contains('#')) { "端点 basePath 不能包含查询或片段：$basePath" }
        require(this.basePath.isEmpty() || (this.basePath.startsWith("/") && !this.basePath.endsWith("/"))) {
            "端点 basePath 只能为空串或以 / 开头且不以 / 结尾：$basePath"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is ServerEndpoint &&
            scheme == other.scheme &&
            host == other.host &&
            port == other.port &&
            basePath == other.basePath

    override fun hashCode(): Int {
        var result: Int = scheme.hashCode()
        result = 31 * result + host.hashCode()
        result = 31 * result + port
        result = 31 * result + basePath.hashCode()
        return result
    }

    override fun toString(): String = "ServerEndpoint(scheme=$scheme, host=$host, port=$port, basePath=$basePath)"
}

private const val ASCII_MAX_CODE: Int = 0x7F

/** 只接受 ASCII 并归一为小写；`HttpUrl` 的 host 是小写 ASCII，端点与它保持一致才能做同源比较。 */
private fun normalizeHost(host: String): String {
    require(host.all { character -> character.code <= ASCII_MAX_CODE }) {
        "端点 host 目前只支持 ASCII，国际化域名由实例编辑页在写入前转换：$host"
    }
    return host.lowercase(Locale.ROOT)
}
