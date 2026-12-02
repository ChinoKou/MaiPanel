package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EndpointDispositions
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningSchemaConstants
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

internal fun contractSnapshot(
    registry: JsonObject,
    schemas: JsonObject,
): JsonObject {
    val endpoints = sortedMapOf<String, JsonElement>()
    val documents = sortedMapOf<String, JsonElement>()
    for (entry in registry.getValue("routes").jsonArray) {
        val route = entry.jsonObject
        val method = route.text("method")
        val path = route.text("path")
        val module = route.text("module")
        require(method in ENDPOINT_METHOD_ORDER && path.startsWith('/')) { "无法登记 $method $path" }
        val domain = endpointDomain(module)
        check(endpoints.put("$method $path", JsonPrimitive(domain)) == null) { "实例重复注册 $method $path" }
    }
    require(endpoints.isNotEmpty()) { "实例路由为空" }
    for (entry in registry.getValue("documents").jsonArray) {
        val document = entry.jsonObject
        val schema = document.getValue("schema").jsonObject
        val key = document.text("prefix") + "/" + schema.getValue("info").jsonObject.text("title")
        check(
            documents.put(
                key,
                buildJsonObject {
                    put("paths", schema.getValue("paths"))
                    schema["components"]?.let { put("components", it) }
                },
            ) == null,
        ) { "重复的 OpenAPI 文档 $key" }
    }
    return buildJsonObject {
        put("endpoints", JsonObject(endpoints))
        put("openapi", JsonObject(documents))
        put("configSchemas", schemas)
        registry["protocolFacts"]?.let { put("protocolFacts", it) }
    }
}

internal fun endpointRows(snapshot: JsonObject): List<IndexRow> =
    snapshot
        .getValue("endpoints")
        .jsonObject
        .map { (key, value) ->
            val method = key.substringBefore(' ')
            val path = key.substringAfter(' ')
            val domain = value.jsonPrimitive.content
            require(method in ENDPOINT_METHOD_ORDER && path.startsWith('/') && domain.matches(Regex("[a-z][a-z0-9-]*"))) { "端点声明无效 $key" }
            IndexRow(method, path, domain)
        }.filter { it.domain != "unclassified" }
        .sortedWith(compareBy({ it.path }, { ENDPOINT_METHOD_ORDER.indexOf(it.method) }))

internal fun missingTyped(snapshot: JsonObject): List<String> {
    val endpoints = snapshot.getValue("endpoints").jsonObject
    return EndpointDispositions.entries
        .filter { it.disposition == EndpointDisposition.Typed }
        .map { "${it.method.name} ${it.pathTemplate}" }
        .filterNot(endpoints::containsKey)
        .sorted()
}

/**
 * 校验运行时观察器导出的非 OpenAPI 协议事实与客户端契约常量的一致性。
 *
 * 返回所有不匹配项的中文说明；空列表表示全部一致。
 */
internal fun checkProtocolFacts(snapshot: JsonObject): List<String> {
    val facts = snapshot["protocolFacts"] as? JsonObject ?: return listOf("缺少 protocolFacts 自省节点")
    val issues = mutableListOf<String>()

    val reasoning = facts["reasoning"] as? JsonObject
    val itemSchemaVersion = (reasoning?.get("contextItemSchemaVersion") as? JsonPrimitive)?.intOrNull
    if (itemSchemaVersion != ReasoningSchemaConstants.ITEM_SCHEMA_VERSION) {
        issues += "推理 ContextItem schema 版本不一致：服务端=$itemSchemaVersion，客户端=${ReasoningSchemaConstants.ITEM_SCHEMA_VERSION}"
    }

    val websocket = facts["websocket"] as? JsonObject
    val serverDomains =
        (websocket?.get("subscriptionDomains") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.toSet()
            .orEmpty()
    val missingDomains = RealtimeDomainNames.subscriptionDomains - serverDomains
    if (missingDomains.isNotEmpty()) {
        issues += "WebSocket 订阅域缺失：${missingDomains.sorted().joinToString(", ")}"
    }

    val plannerDelta = websocket?.get("plannerDelta") as? JsonObject
    val serverMaxBases = (plannerDelta?.get("maxPlannerBases") as? JsonPrimitive)?.intOrNull
    if (serverMaxBases != ContractRealtimeDomains.MAX_PLANNER_BASES) {
        issues += "PlannerDelta 缓存上限不一致：服务端=$serverMaxBases，客户端=${ContractRealtimeDomains.MAX_PLANNER_BASES}"
    }

    return issues
}

internal fun differences(
    previous: JsonElement,
    current: JsonElement,
    path: String = "",
): List<String> {
    if (previous == current) return emptyList()
    if (previous is JsonObject && current is JsonObject) {
        return (previous.keys + current.keys).sorted().flatMap { key ->
            val location = "$path/${key.replace("~", "~0").replace("/", "~1")}"
            when {
                key !in previous -> listOf("新增 $location")
                key !in current -> listOf("删除 $location")
                else -> differences(previous.getValue(key), current.getValue(key), location)
            }
        }
    }
    if (previous is JsonArray && current is JsonArray && (previous + current).all { it is JsonObject && "name" in it }) {
        fun named(array: JsonArray) = JsonObject(array.associateBy { it.jsonObject.text("name") })
        val old = named(previous)
        val new = named(current)
        if (old.size == previous.size && new.size == current.size && old != new) return differences(old, new, path)
    }
    if (previous is JsonPrimitive && current is JsonPrimitive &&
        path.substringAfterLast('/') in setOf("type", "required", "nullable", "in")
    ) {
        return listOf("变化 $path · ${previous.content} → ${current.content}")
    }
    return listOf("变化 $path")
}

internal enum class Verdict { PASSED, INCOMPATIBLE, UNVERIFIED }

internal fun supportedRange(results: Map<CoreVersion, Verdict>): List<CoreVersion> {
    val ordered = results.entries.sortedBy { it.key }
    val throughLastPass = ordered.take(ordered.indexOfLast { it.value == Verdict.PASSED } + 1)
    return throughLastPass.takeLastWhile { it.value == Verdict.PASSED }.map { it.key }
}
