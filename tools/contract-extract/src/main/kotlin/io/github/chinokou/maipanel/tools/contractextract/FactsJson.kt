package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** 静态事实的 JSON 表示；用运行时库手搭 `JsonObject`，工具不应用序列化插件。 */
internal object FactsJson {
    private val PRETTY_JSON: Json = Json { prettyPrint = true }

    fun encode(facts: ContractFacts): String {
        val root: JsonElement =
            buildJsonObject {
                put("formatVersion", 1)
                putJsonObject("source") {
                    put("repository", facts.repositoryUrl)
                    put("commit", facts.commit)
                    put("version", facts.version)
                    put("tool", "tools:contract-extract")
                    putJsonArray("routeScanRoots") {
                        add("src/webui")
                        add("src/files")
                    }
                    put("configScanRoot", "src")
                }
                putJsonArray("routers") {
                    facts.routers.forEach { router ->
                        addJsonObject {
                            put("file", router.file)
                            put("line", router.line)
                            put("module", router.module)
                            put("name", router.name)
                            put("prefix", router.prefix)
                            put("requiresAuth", router.requiresAuth)
                        }
                    }
                }
                putJsonArray("includes") {
                    facts.includes.forEach { include ->
                        addJsonObject {
                            put("file", include.file)
                            put("line", include.line)
                            put("parentModule", include.parentModule)
                            put("parentName", include.parentName)
                            put("childModule", include.childModule)
                            put("childName", include.childName)
                            put("prefix", include.prefix)
                        }
                    }
                }
                putJsonArray("routes") {
                    facts.routes.forEach { route ->
                        addJsonObject {
                            put("file", route.file)
                            put("line", route.line)
                            put("module", route.module)
                            put("routerName", route.routerName)
                            put("method", route.method)
                            put("path", route.path)
                            put("prefixChain", route.prefixChain)
                            put("fullPath", route.fullPath)
                            put("requiresAuth", route.requiresAuth)
                            put("reachable", route.reachable)
                            put("domainDoc", route.domainDoc)
                            put("excludedFromSnapshot", route.excludedFromSnapshot)
                        }
                    }
                }
                putJsonArray("configClasses") {
                    facts.configClasses.forEach { configClass ->
                        addJsonObject {
                            put("file", configClass.file)
                            put("line", configClass.line)
                            put("name", configClass.name)
                            putJsonArray("parents") {
                                configClass.parents.forEach { parent -> add(parent) }
                            }
                            put("docstring", configClass.docstring)
                            putJsonObject("ui") {
                                configClass.ui.forEach { (key, value) -> put(key, value) }
                            }
                            putJsonArray("fields") {
                                configClass.fields.forEach { field ->
                                    addJsonObject {
                                        put("name", field.name)
                                        put("annotation", field.annotation)
                                        put("type", field.type)
                                        put("itemsType", field.itemsType)
                                        putJsonArray("options") {
                                            field.options?.forEach { option -> add(option) }
                                        }
                                        put("required", field.required)
                                        put("default", field.defaultRaw)
                                        put("jsonSchemaExtra", field.jsonSchemaExtraRaw)
                                        put("docstring", field.docstring)
                                    }
                                }
                            }
                        }
                    }
                }
                putJsonArray("unresolved") {
                    facts.unresolved.forEach { entry ->
                        addJsonObject {
                            put("file", entry.file)
                            put("line", entry.line)
                            put("reason", entry.reason)
                        }
                    }
                }
            }
        return PRETTY_JSON.encodeToString(JsonElement.serializer(), root) + "\n"
    }
}
