package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 已判定端点的处置（docs/ARCHITECTURE.md §2 第 2 条）。 */
public sealed interface EndpointDisposition {
    /** 由 `core:contract` 中的一个类型化声明实现，业务代码经该声明调用。 */
    public data object Typed : EndpointDisposition

    /** 不建类型化声明，只经专家模式的原始请求访问。 */
    public data object Raw : EndpointDisposition

    /** 旧路径别名，指向一个 `Typed` 主端点；客户端统一调用主端点。 */
    public data class Alias(
        val primaryMethod: EndpointMethod,
        val primaryPathTemplate: String,
    ) : EndpointDisposition
}

/** 一个端点的处置登记。 */
public data class DispositionEntry(
    val method: EndpointMethod,
    val pathTemplate: String,
    val disposition: EndpointDisposition,
)

/**
 * 已判定端点的处置登记表（docs/ARCHITECTURE.md §2 第 2 条）。
 *
 * 每个领域一段私有列表，段名与 `EndpointDomain` 对应；施工某个领域的能力时只修改该段。
 * 重复登记由契约覆盖测试报告，这里不去重。
 */
public object EndpointDispositions {
    private val assetsStatisticsPage: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/maibot_statistics.html",
                disposition = EndpointDisposition.Raw,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/robots.txt",
                disposition = EndpointDisposition.Raw,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/{full_path:path}",
                disposition = EndpointDisposition.Raw,
            ),
        )

    private val auth: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/auth/check",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/auth/logout",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/auth/regenerate",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/auth/update",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/auth/verify",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/health",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/setup/reset",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/setup/complete",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/setup/status",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/version-compatibility",
                disposition = EndpointDisposition.Typed,
            ),
        )

    private val config: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/config/bot",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/config/bot/section/{section_name}",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/config/model",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/config/model",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/config/schema/bot",
                disposition = EndpointDisposition.Typed,
            ),
        )

    private val models: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/models/list-by-url",
                disposition = EndpointDisposition.Typed,
            ),
        )

    private val statistics: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/statistics/dashboard",
                disposition = EndpointDisposition.Typed,
            ),
        )

    private val system: List<DispositionEntry> =
        listOf(
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/news",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/system/local-cache",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/system/status",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.GET,
                pathTemplate = "/api/webui/system/update-notice",
                disposition = EndpointDisposition.Typed,
            ),
            DispositionEntry(
                method = EndpointMethod.POST,
                pathTemplate = "/api/webui/system/update-notice/ack",
                disposition = EndpointDisposition.Typed,
            ),
        )

    /** 全部领域登记的依次连接结果。 */
    public val entries: List<DispositionEntry> = assetsStatisticsPage + auth + config + models + statistics + system
}
