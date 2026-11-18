package io.github.chinokou.maipanel.tools.contractextract

/** 提取结果的一行路由；[fullPath] 为 null 表示没有从根路由到达（例如已停用的模块级路由）。 */
internal data class ExtractedRoute(
    val file: String,
    val line: Int,
    val module: String,
    val routerName: String,
    val method: String,
    val path: String,
    val prefixChain: String?,
    val fullPath: String?,
    val requiresAuth: Boolean,
    val reachable: Boolean,
    val domainDoc: String?,
    val excludedFromSnapshot: Boolean,
)

/** 一个模块级路由器声明。 */
internal data class ExtractedRouter(
    val file: String,
    val line: Int,
    val module: String,
    val name: String,
    val prefix: String,
    val requiresAuth: Boolean,
)

/** 一次 `include_router` 关系。 */
internal data class ExtractedInclude(
    val file: String,
    val line: Int,
    val parentModule: String,
    val parentName: String,
    val childModule: String,
    val childName: String,
    val prefix: String,
)

/** 解析不了的形式：文件、行号、原因。 */
internal data class UnresolvedEntry(
    val file: String,
    val line: Int,
    val reason: String,
)

/** 路由提取的完整结果。 */
internal data class RouteExtraction(
    val routes: List<ExtractedRoute>,
    val routers: List<ExtractedRouter>,
    val includes: List<ExtractedInclude>,
    val unresolved: List<UnresolvedEntry>,
)

/** 一个配置类的字段声明。 */
internal data class ExtractedConfigField(
    val name: String,
    val annotation: String,
    val type: String,
    val itemsType: String?,
    val options: List<String>?,
    val required: Boolean,
    val defaultRaw: String?,
    val jsonSchemaExtraRaw: String?,
    val docstring: String?,
)

/** 一个配置类声明；[ui] 只保存 `__ui_*__` 中出现的键。 */
internal data class ExtractedConfigClass(
    val file: String,
    val line: Int,
    val name: String,
    val parents: List<String>,
    val docstring: String?,
    val ui: Map<String, String>,
    val fields: List<ExtractedConfigField>,
)

/** 静态导出的完整事实。 */
internal data class ContractFacts(
    val repositoryUrl: String,
    val commit: String,
    val version: String,
    val routes: List<ExtractedRoute>,
    val routers: List<ExtractedRouter>,
    val includes: List<ExtractedInclude>,
    val unresolved: List<UnresolvedEntry>,
    val configClasses: List<ExtractedConfigClass>,
)
