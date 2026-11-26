package io.github.chinokou.maipanel.core.contract.coverage

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.testing.contract.ContractDeclaration
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import java.security.MessageDigest

/**
 * 契约覆盖检查（docs/ARCHITECTURE.md §2 第 3 条）。
 *
 * 每条违规写明端点与对应规则；扫描本身的问题各记一条违规。
 */
internal fun checkCoverage(
    endpoints: List<Endpoint>,
    entries: List<DispositionEntry>,
    scan: ContractScan,
): List<String> {
    val violations: MutableList<String> = mutableListOf()
    val endpointKeys: Set<Pair<EndpointMethod, String>> =
        endpoints.map { endpoint -> endpoint.method to endpoint.pathTemplate }.toSet()

    entries.forEach { entry ->
        if ((entry.method to entry.pathTemplate) !in endpointKeys) {
            violations += "登记条目不在端点索引中：${entry.method.name} ${entry.pathTemplate}"
        }
    }
    entries
        .groupingBy { entry -> entry.method to entry.pathTemplate }
        .eachCount()
        .forEach { (key, count) ->
            if (count > 1) {
                violations += "端点重复登记：${key.first.name} ${key.second}（$count 次）"
            }
        }

    val typedKeys: List<Pair<EndpointMethod, String>> =
        entries
            .filter { entry -> entry.disposition is EndpointDisposition.Typed }
            .map { entry -> entry.method to entry.pathTemplate }
            .distinct()
    typedKeys.forEach { key ->
        val declarationCount: Int = scan.declarations.count { declaration -> declaration.matches(key) }
        when {
            declarationCount == 0 -> {
                violations += "Typed 端点没有类型化声明：${key.first.name} ${key.second}"
            }

            declarationCount > 1 -> {
                violations +=
                    "Typed 端点有多个类型化声明：${key.first.name} ${key.second}（$declarationCount 个）"
            }
        }
    }

    scan.declarations.forEach { declaration ->
        violations += declarationViolations(declaration, endpoints, entries)
    }

    entries.forEach { entry ->
        val alias: EndpointDisposition.Alias =
            entry.disposition as? EndpointDisposition.Alias ?: return@forEach
        val primaryInIndex: Boolean =
            endpoints.any { endpoint ->
                endpoint.method == alias.primaryMethod && endpoint.pathTemplate == alias.primaryPathTemplate
            }
        if (!primaryInIndex) {
            violations +=
                "Alias 的主端点不在端点索引中：" +
                "${alias.primaryMethod.name} ${alias.primaryPathTemplate}" +
                "（${entry.method.name} ${entry.pathTemplate}）"
            return@forEach
        }
        val primaryTyped: Boolean =
            entries.any { candidate ->
                candidate.method == alias.primaryMethod &&
                    candidate.pathTemplate == alias.primaryPathTemplate &&
                    candidate.disposition is EndpointDisposition.Typed
            }
        if (!primaryTyped) {
            violations +=
                "Alias 的主端点未登记为 Typed：" +
                "${alias.primaryMethod.name} ${alias.primaryPathTemplate}" +
                "（${entry.method.name} ${entry.pathTemplate}）"
        }
    }

    scan.declarations.filterIsInstance<ContractDeclaration.ApiMethod>().forEach { declaration ->
        if (!declaration.returnsApiResult) {
            violations += "Api 方法没有返回 ApiResult 家族：${declaration.source}"
        }
        if (declaration.envelope == null) {
            violations += "Api 方法缺少响应信封注解：${declaration.source}"
        }
    }

    violations += scan.problems
    return violations
}

/** 规则 3：类型化声明对应的端点登记为 `Typed`。 */
private fun declarationViolations(
    declaration: ContractDeclaration,
    endpoints: List<Endpoint>,
    entries: List<DispositionEntry>,
): List<String> {
    val endpoint: Endpoint? =
        endpoints.firstOrNull { candidate ->
            candidate.method.name == declaration.method && candidate.pathTemplate == declaration.pathTemplate
        }
    if (endpoint == null) {
        return listOf("类型化声明不在端点索引中：${declaration.method} ${declaration.pathTemplate}（${declaration.source}）")
    }
    val entry: DispositionEntry? =
        entries.firstOrNull { candidate ->
            candidate.method == endpoint.method && candidate.pathTemplate == endpoint.pathTemplate
        }
    return when (entry?.disposition) {
        null -> {
            listOf(
                "类型化声明对应的端点未登记：${declaration.method} ${declaration.pathTemplate}（${declaration.source}）",
            )
        }

        EndpointDisposition.Typed -> {
            emptyList()
        }

        EndpointDisposition.Ignored -> {
            listOf(
                "类型化声明对应的端点登记为 Ignored：${declaration.method} ${declaration.pathTemplate}（${declaration.source}）",
            )
        }

        is EndpointDisposition.Alias -> {
            listOf(
                "类型化声明对应的端点登记为 Alias：${declaration.method} ${declaration.pathTemplate}（${declaration.source}）",
            )
        }
    }
}

/** 按 [EndpointDomain] 的顺序分组列出没有登记的端点；没有未登记端点的领域不出现在结果中。 */
internal fun pendingByDomain(
    endpoints: List<Endpoint>,
    entries: List<DispositionEntry>,
): Map<EndpointDomain, List<Endpoint>> {
    val registered: Set<Pair<EndpointMethod, String>> =
        entries.map { entry -> entry.method to entry.pathTemplate }.toSet()
    val pending: MutableMap<EndpointDomain, List<Endpoint>> = mutableMapOf()
    EndpointDomain.entries.forEach { domain ->
        val pendingInDomain: List<Endpoint> =
            endpoints.filter { endpoint ->
                endpoint.domain == domain && (endpoint.method to endpoint.pathTemplate) !in registered
            }
        if (pendingInDomain.isNotEmpty()) {
            pending[domain] = pendingInDomain
        }
    }
    return pending
}

/** 按 `CHECKSUM` 的 KDoc 计算端点数据校验值（docs/ARCHITECTURE.md R12）。 */
internal fun endpointsChecksum(endpoints: List<Endpoint>): String {
    val payload: String =
        endpoints.joinToString(separator = "\n") { endpoint ->
            "${endpoint.method.name}\t${endpoint.pathTemplate}\t${endpoint.domain.name}"
        }
    val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
}

private fun ContractDeclaration.matches(key: Pair<EndpointMethod, String>): Boolean = method == key.first.name && pathTemplate == key.second
