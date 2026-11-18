package io.github.chinokou.maipanel.tools.contractextract

/**
 * 从去字符串的 Python 源码里提取路由器声明、`include_router` 关系与装饰器路由。
 *
 * 根路由器表固定为本机契约快照承认的注册入口：WebUI 应用的四个入口、文件通道与 WebUI 静态回退。
 * 其余路由器只能经 `include_router` 图从这些入口到达；到达不了的路由保留为事实并标注 `reachable=false`。
 */
internal class RouteExtractor(
    private val sources: List<PythonSource>,
) {
    private val unresolved: MutableList<UnresolvedEntry> = mutableListOf()
    private val rawRoutes: MutableList<RawRoute> = mutableListOf()
    private val routers: MutableList<ExtractedRouter> = mutableListOf()
    private val includes: MutableList<ExtractedInclude> = mutableListOf()
    private val importedNames: MutableMap<PythonSource, Map<String, ImportedName>> = mutableMapOf()
    private val localRouters: MutableMap<PythonSource, MutableMap<String, ExtractedRouter>> = mutableMapOf()
    private var sourcesByModule: Map<String, PythonSource> = emptyMap()

    fun extract(): RouteExtraction {
        sourcesByModule = sources.associateBy { source -> source.moduleName }
        sources.forEach { source -> importedNames[source] = parseImports(source) }
        sources.forEach { source ->
            localRouters[source] = parseRouters(source)
            parseIncludes(source)
            parseRoutes(source)
        }
        val routes: List<ExtractedRoute> = mergeGraph()
        return RouteExtraction(
            routes = routes,
            routers = routers,
            includes = includes,
            unresolved = unresolved.sortedWith(compareBy({ it.file }, { it.line })),
        )
    }

    private fun parseImports(source: PythonSource): Map<String, ImportedName> {
        val result: MutableMap<String, ImportedName> = mutableMapOf()
        for (index in 0 until source.lineCount) {
            val line: String = source.sanitizedLine(index)
            if (!line.startsWith("from ")) continue
            val statement: String = importStatement(source, index)
            val match: MatchResult = FROM_IMPORT.find(statement) ?: continue
            val moduleText: String = resolveModuleName(source, match.groupValues[1])
            val rest: String = statement.substring(match.range.last + 1).trim()
            val namesText: String =
                if (rest.startsWith("(")) {
                    val close: Int = rest.lastIndexOf(')')
                    if (close < 0) rest.substring(1) else rest.substring(1, close)
                } else {
                    rest
                }
            for (namePart in splitTopLevelCommas(namesText)) {
                val nameMatch: MatchResult = NAME_WITH_ALIAS.find(namePart.trim()) ?: continue
                val originalName: String = nameMatch.groupValues[1]
                val alias: String = nameMatch.groupValues[2].ifEmpty { originalName }
                result[alias] = ImportedName(module = moduleText, name = originalName)
            }
        }
        return result
    }

    private fun importStatement(
        source: PythonSource,
        index: Int,
    ): String {
        val lineStart: Int = source.lineStart(index)
        val lineEnd: Int = source.lineEnd(index)
        val sanitizedLine: String = source.sanitized.substring(lineStart, lineEnd)
        val open: Int = sanitizedLine.indexOf('(')
        return if (open < 0) {
            sanitizedLine
        } else {
            val close: Int = source.findClosing(lineStart + open)
            if (close < 0) sanitizedLine else source.sanitized.substring(lineStart, close + 1)
        }
    }

    private fun parseRouters(source: PythonSource): MutableMap<String, ExtractedRouter> {
        val result: MutableMap<String, ExtractedRouter> = mutableMapOf()
        for (index in 0 until source.lineCount) {
            val trimmed: String = source.sanitizedLine(index).trimStart()
            val match: MatchResult = ROUTER_ASSIGNMENT.find(trimmed) ?: continue
            val name: String = match.groupValues[1]
            val lineStart: Int = source.lineStart(index)
            val open: Int = source.sanitized.indexOf('(', lineStart)
            val close: Int = if (open < 0) -1 else source.findClosing(open)
            if (open < 0 || close < 0) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "APIRouter 调用的括号不配对")
                continue
            }
            val arguments: CallArguments = source.callArguments(open)
            val prefix: String =
                arguments.keywords["prefix"]?.let { range ->
                    PythonText.parseStringLiteral(source.original(range))
                } ?: ""
            val router: ExtractedRouter =
                ExtractedRouter(
                    file = source.relativePath,
                    line = index + 1,
                    module = source.moduleName,
                    name = name,
                    prefix = prefix,
                    requiresAuth = source.text.substring(open, close + 1).contains("require_auth"),
                )
            routers += router
            result[name] = router
        }
        return result
    }

    private fun parseIncludes(source: PythonSource) {
        for (index in 0 until source.lineCount) {
            val trimmed: String = source.sanitizedLine(index).trimStart()
            val match: MatchResult = INCLUDE_CALL.find(trimmed) ?: continue
            val receiver: String = match.groupValues[1]
            if (receiver == "app" || receiver.endsWith(".app")) continue
            val lineStart: Int = source.lineStart(index)
            val open: Int = source.sanitized.indexOf('(', lineStart)
            if (open < 0) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "include_router 调用没有左括号")
                continue
            }
            val parent: Pair<String, String>? = resolveReceiver(source, receiver)
            if (parent == null) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "include_router 的父路由器无法解析：$receiver")
                continue
            }
            val arguments: CallArguments = source.callArguments(open)
            val childRange: IntRange? = arguments.positional.firstOrNull()
            if (childRange == null) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "include_router 缺少位置参数")
                continue
            }
            val childText: String = source.original(childRange)
            if (!IDENTIFIER.matches(childText)) {
                unresolved +=
                    UnresolvedEntry(
                        source.relativePath,
                        index + 1,
                        "include_router 的参数不是路由器标识符：$childText",
                    )
                continue
            }
            val child: Pair<String, String>? = resolveName(source, childText)
            if (child == null) {
                unresolved +=
                    UnresolvedEntry(
                        source.relativePath,
                        index + 1,
                        "include_router 的子路由器无法解析：$childText",
                    )
                continue
            }
            val prefix: String =
                arguments.keywords["prefix"]?.let { range -> PythonText.parseStringLiteral(source.original(range)) } ?: ""
            includes +=
                ExtractedInclude(
                    file = source.relativePath,
                    line = index + 1,
                    parentModule = parent.first,
                    parentName = parent.second,
                    childModule = child.first,
                    childName = child.second,
                    prefix = prefix,
                )
        }
    }

    private fun parseRoutes(source: PythonSource) {
        for (index in 0 until source.lineCount) {
            val trimmed: String = source.sanitizedLine(index).trimStart()
            val match: MatchResult = ROUTE_DECORATOR.find(trimmed) ?: continue
            val receiver: String = match.groupValues[1]
            val token: String = match.groupValues[2]
            val lineStart: Int = source.lineStart(index)
            val open: Int = source.sanitized.indexOf('(', lineStart)
            if (open < 0) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "路由装饰器没有左括号")
                continue
            }
            val close: Int = source.findClosing(open)
            if (close < 0) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "路由装饰器的括号不配对")
                continue
            }
            val router: Pair<String, String>? =
                if (receiver == "app") {
                    source.moduleName to "app"
                } else {
                    resolveReceiver(source, receiver)
                }
            if (router == null) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "路由装饰器的路由器无法解析：$receiver")
                continue
            }
            val arguments: CallArguments = source.callArguments(open)
            val pathRange: IntRange? = arguments.positional.firstOrNull()
            val path: String? = pathRange?.let { range -> PythonText.parseStringLiteral(source.original(range)) }
            if (path == null) {
                unresolved += UnresolvedEntry(source.relativePath, index + 1, "路由路径不是单个字符串字面量")
                continue
            }
            val methods: List<String> =
                if (token == "api_route") {
                    parseMethods(source, arguments) ?: continue
                } else {
                    listOf(token.uppercase())
                }
            val decoratorText: String = source.text.substring(open, close + 1)
            for (method in methods) {
                rawRoutes +=
                    RawRoute(
                        file = source.relativePath,
                        line = index + 1,
                        module = router.first,
                        routerName = router.second,
                        method = method,
                        path = path,
                        requiresAuth = decoratorText.contains("require_auth"),
                    )
            }
        }
    }

    private fun parseMethods(
        source: PythonSource,
        arguments: CallArguments,
    ): List<String>? {
        val range: IntRange = arguments.keywords["methods"] ?: return null
        val bracket: Int = source.sanitized.indexOf('[', range.first)
        if (bracket < 0 || bracket > range.last) {
            unresolved +=
                UnresolvedEntry(source.relativePath, source.lineOf(bracket.coerceAtLeast(range.first)) + 1, "api_route 的 methods 不是字面量列表")
            return null
        }
        val methods: List<String> =
            source.listElements(bracket).mapNotNull { element ->
                PythonText.parseStringLiteral(source.original(element))?.uppercase()
            }
        if (methods.isEmpty()) {
            unresolved += UnresolvedEntry(source.relativePath, source.lineOf(bracket) + 1, "api_route 的 methods 列表为空或含非字面量")
            return null
        }
        return methods
    }

    private fun resolveReceiver(
        source: PythonSource,
        receiver: String,
    ): Pair<String, String>? {
        if (IDENTIFIER.matches(receiver)) {
            localRouters[source]?.get(receiver)?.let { return it.module to it.name }
            importedNames[source]?.get(receiver)?.let { return it.module to it.name }
            return null
        }
        return null
    }

    private fun resolveName(
        source: PythonSource,
        name: String,
    ): Pair<String, String>? {
        localRouters[source]?.get(name)?.let { return it.module to it.name }
        importedNames[source]?.get(name)?.let { return it.module to it.name }
        return null
    }

    private fun mergeGraph(): List<ExtractedRoute> {
        val routersByKey: Map<Pair<String, String>, ExtractedRouter> =
            routers.associateBy { router -> router.module to router.name }
        val routesByKey: Map<Pair<String, String>, List<RawRoute>> =
            rawRoutes.groupBy { route -> route.module to route.routerName }
        val includesByKey: Map<Pair<String, String>, List<ExtractedInclude>> =
            includes.groupBy { include -> include.parentModule to include.parentName }
        val visited: MutableSet<Pair<String, String>> = mutableSetOf()
        val merged: MutableList<ExtractedRoute> = mutableListOf()
        val resolvedKeys: MutableMap<Pair<String, String>, Pair<String, String>?> = mutableMapOf()

        fun resolveKey(
            module: String,
            name: String,
        ): Pair<String, String>? {
            val requested: Pair<String, String> = module to name
            if (resolvedKeys.containsKey(requested)) return resolvedKeys[requested]
            val visitedModules: MutableSet<String> = mutableSetOf()
            var currentModule: String = module
            var currentName: String = name
            var result: Pair<String, String>? = null
            while (visitedModules.add(currentModule)) {
                val key: Pair<String, String> = currentModule to currentName
                if (routersByKey.containsKey(key) || routesByKey.containsKey(key)) {
                    result = key
                    break
                }
                val imported: ImportedName? =
                    sourcesByModule[currentModule]?.let { source ->
                        importedNames[source]?.get(currentName)
                    }
                if (imported == null) break
                currentModule = imported.module
                currentName = imported.name
            }
            resolvedKeys[requested] = result
            return result
        }

        fun visit(
            module: String,
            name: String,
            prefixBefore: String,
            inheritedAuth: Boolean,
        ) {
            val resolved: Pair<String, String> =
                resolveKey(module, name) ?: run {
                    unresolved +=
                        UnresolvedEntry(
                            sourcesByModule[module]?.relativePath ?: module,
                            0,
                            "路由器无法解析到声明：$module.$name",
                        )
                    return
                }
            if (!visited.add(resolved)) return
            val router: ExtractedRouter? = routersByKey[resolved]
            val prefix: String = prefixBefore + (router?.prefix ?: "")
            val auth: Boolean = inheritedAuth || router?.requiresAuth == true
            for (route in routesByKey[resolved].orEmpty()) {
                val domain: DomainTable.Domain? = DomainTable.lookup(route.module)
                if (domain == null) {
                    unresolved += UnresolvedEntry(route.file, route.line, "领域对照表缺少模块：${route.module}")
                    continue
                }
                merged +=
                    ExtractedRoute(
                        file = route.file,
                        line = route.line,
                        module = resolved.first,
                        routerName = resolved.second,
                        method = route.method,
                        path = route.path,
                        prefixChain = prefix,
                        fullPath = joinPath(prefix, route.path),
                        requiresAuth = auth || route.requiresAuth,
                        reachable = true,
                        domainDoc = domain.doc,
                        excludedFromSnapshot = domain.doc == null,
                    )
            }
            for (include in includesByKey[resolved].orEmpty()) {
                val child: Pair<String, String>? = resolveKey(include.childModule, include.childName)
                if (child == null) {
                    unresolved +=
                        UnresolvedEntry(
                            include.file,
                            include.line,
                            "include_router 的子路由器无法解析到声明：${include.childModule}.${include.childName}",
                        )
                    continue
                }
                visit(child.first, child.second, prefix + include.prefix, auth)
            }
        }

        ROOTS.forEach { root -> visit(root.module, root.name, "", false) }

        val visitedKeys: Set<Pair<String, String>> = visited
        for (route in rawRoutes) {
            val key: Pair<String, String> = resolveKey(route.module, route.routerName) ?: (route.module to route.routerName)
            if (key in visitedKeys) continue
            merged +=
                ExtractedRoute(
                    file = route.file,
                    line = route.line,
                    module = route.module,
                    routerName = route.routerName,
                    method = route.method,
                    path = route.path,
                    prefixChain = null,
                    fullPath = null,
                    requiresAuth = route.requiresAuth,
                    reachable = false,
                    domainDoc = null,
                    excludedFromSnapshot = true,
                )
        }
        return merged.sortedWith(compareBy({ it.file }, { it.line }, { it.method }))
    }

    private fun joinPath(
        prefix: String,
        path: String,
    ): String =
        when {
            path.isEmpty() -> prefix
            prefix.isEmpty() -> path
            else -> prefix + path
        }

    private fun resolveModuleName(
        source: PythonSource,
        moduleText: String,
    ): String {
        val dots: Int = moduleText.takeWhile { character -> character == '.' }.length
        if (dots == 0) return moduleText
        val rest: String = moduleText.drop(dots)
        val packageName: String =
            if (source.relativePath.endsWith("__init__.py")) {
                source.moduleName
            } else {
                source.moduleName.substringBeforeLast('.', missingDelimiterValue = "")
            }
        var base: String = packageName
        repeat(dots - 1) { base = base.substringBeforeLast('.', missingDelimiterValue = "") }
        return if (rest.isEmpty()) {
            base
        } else if (base.isEmpty()) {
            rest
        } else {
            "$base.$rest"
        }
    }

    private fun splitTopLevelCommas(text: String): List<String> {
        val parts: MutableList<String> = mutableListOf()
        var depth = 0
        var start = 0
        text.forEachIndexed { index, character ->
            when (character) {
                '(', '[', '{' -> {
                    depth++
                }

                ')', ']', '}' -> {
                    depth--
                }

                ',' -> {
                    if (depth == 0) {
                        parts += text.substring(start, index)
                        start = index + 1
                    }
                }
            }
        }
        parts += text.substring(start)
        return parts
    }

    private data class ImportedName(
        val module: String,
        val name: String,
    )

    private data class RawRoute(
        val file: String,
        val line: Int,
        val module: String,
        val routerName: String,
        val method: String,
        val path: String,
        val requiresAuth: Boolean,
    )

    private data class Root(
        val module: String,
        val name: String,
    )

    private companion object {
        private val FROM_IMPORT: Regex = Regex("^from\\s+([\\w.]+)\\s+import\\s+")
        private val NAME_WITH_ALIAS: Regex = Regex("^(\\w+)(?:\\s+as\\s+(\\w+))?$")
        private val ROUTER_ASSIGNMENT: Regex = Regex("^(\\w+)\\s*=\\s*APIRouter\\s*\\(")
        private val INCLUDE_CALL: Regex = Regex("^([\\w.]+)\\.include_router\\s*\\(")
        private val ROUTE_DECORATOR: Regex =
            Regex("^@([\\w.]+)\\.(get|head|post|put|patch|delete|websocket|api_route)\\s*\\(")
        private val IDENTIFIER: Regex = Regex("^[A-Za-z_]\\w*$")

        /** 快照承认的注册入口（`get_all_routers()` 返回的四个入口加文件通道与静态回退）。 */
        private val ROOTS: List<Root> =
            listOf(
                Root("src.webui.routes", "router"),
                Root("src.webui.routers.config", "compat_router"),
                Root("src.webui.routers.memory", "compat_router"),
                Root("src.webui.routers.chat", "router"),
                Root("src.files.http", "router"),
                Root("src.webui.app", "app"),
            )
    }
}
