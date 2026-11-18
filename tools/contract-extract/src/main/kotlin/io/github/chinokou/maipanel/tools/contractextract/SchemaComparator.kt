package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * 静态声明事实与本机实例 schema 的结构比对。
 *
 * 比对范围：分区集合、字段集合、字段类型与数组元素类型、标题、控件提示与嵌套关系。
 * 双方不一致时按原因分类：上游按可见性集合过滤造成的缺项记为「预期更新」，其余记为「缺陷」。
 */
internal class SchemaComparator(
    private val staticClasses: Map<String, StaticClass>,
) {
    private val diffs: MutableList<Diff> = mutableListOf()

    fun compare(instanceRoot: JsonObject): List<Diff> {
        val root: StaticClass = staticClasses[ROOT_CLASS] ?: error("静态事实缺少根配置类 $ROOT_CLASS")
        compareClass(root, parseInstance(instanceRoot), "")
        return diffs
    }

    private fun compareClass(
        staticClass: StaticClass,
        instance: InstanceNode,
        pathPrefix: String,
    ) {
        val expectedFields: Map<String, StaticField> = resolveFields(staticClass, mutableSetOf())
        for ((name, field) in expectedFields) {
            val path: String = pathPrefix + name
            val instanceField: InstanceField? = instance.fields[name]
            if (instanceField == null) {
                reportMissing("字段", path)
                continue
            }
            if (field.type != instanceField.type) {
                defect("字段类型", path, "静态 ${field.type}，实例 ${instanceField.type}")
            }
            if (field.type == "array" && field.itemsType != instanceField.itemsType) {
                defect("数组元素类型", path, "静态 ${field.itemsType ?: "无"}，实例 ${instanceField.itemsType ?: "无"}")
            }
            val expectedLabel: Map<String, String> = field.label.ifEmpty { mapOf("zh_CN" to field.name) }
            if (expectedLabel.entries.any { (language, text) -> instanceField.label[language] != text } ||
                instanceField.label.keys.any { language -> language !in expectedLabel }
            ) {
                defect("标题", path, "静态 ${renderLabel(expectedLabel)}，实例 ${renderLabel(instanceField.label)}")
            }
            if (field.widget != instanceField.widget) {
                defect("控件提示", path, "静态 ${field.widget ?: "无"}，实例 ${instanceField.widget ?: "无"}")
            }
        }
        for (name in instance.fields.keys) {
            if (name !in expectedFields && name !in SKIP_FIELDS) {
                defect("多出字段", pathPrefix + name, "实例存在静态事实没有的字段")
            }
        }
        val expectedNested: Map<String, String> =
            expectedFields
                .mapNotNull { (name, field) -> nestedClassName(field)?.let { className -> name to className } }
                .toMap()
        for ((name, className) in expectedNested) {
            val path: String = pathPrefix + name
            val childInstance: InstanceNode? = instance.nested[name]
            if (childInstance == null) {
                reportMissing("嵌套分区", path)
                continue
            }
            val childStatic: StaticClass? = staticClasses[className]
            if (childStatic == null) {
                defect("缺失静态类", path, "静态事实缺少嵌套类 $className")
                continue
            }
            compareClass(childStatic, childInstance, "$path.")
        }
        for (name in instance.nested.keys) {
            if (name !in expectedNested) {
                defect("多出嵌套分区", pathPrefix + name, "实例存在静态事实没有的嵌套分区")
            }
        }
    }

    private fun resolveFields(
        staticClass: StaticClass,
        visited: MutableSet<String>,
    ): Map<String, StaticField> {
        if (!visited.add(staticClass.name)) return emptyMap()
        val result: MutableMap<String, StaticField> = linkedMapOf()
        for (parentName in staticClass.parents) {
            val parent: StaticClass? = staticClasses[parentName]
            if (parent == null) {
                defect("缺失父类", staticClass.name, "静态事实缺少父类 $parentName")
                continue
            }
            result.putAll(resolveFields(parent, visited))
        }
        for (field in staticClass.fields) {
            if (field.name !in SKIP_FIELDS) result[field.name] = field
        }
        return result
    }

    private fun nestedClassName(field: StaticField): String? {
        // 注解可能写成前向引用的字符串形式（list["ExtraPromptItem"]），去掉引号再判断。
        val annotation: String =
            field.annotation
                .replace(" ", "")
                .replace("\"", "")
                .replace("'", "")
        val simpleName: String =
            when {
                field.type == "object" && !annotation.lowercase().startsWith("dict") -> {
                    annotation.substringAfterLast('.')
                }

                field.type == "array" && field.itemsType == "object" -> {
                    annotation.substringAfter('[', "").substringBeforeLast(']').substringAfterLast('.')
                }

                else -> {
                    return null
                }
            }
        return simpleName.ifEmpty { null }?.takeIf { name -> staticClasses.containsKey(name) }
    }

    private fun reportMissing(
        kind: String,
        path: String,
    ) {
        if (path == A_MEMORIX_ROOT || path.startsWith("$A_MEMORIX_ROOT.")) {
            diffs +=
                Diff(
                    category = Category.EXPECTED,
                    kind = kind,
                    path = path,
                    detail = "上游按 a_memorix 可见性集合过滤，客户端按实例下发的可见字段施工",
                )
        } else {
            defect(kind, path, "实例 schema 没有静态事实中的该项")
        }
    }

    private fun defect(
        kind: String,
        path: String,
        detail: String,
    ) {
        diffs += Diff(category = Category.DEFECT, kind = kind, path = path, detail = detail)
    }

    private fun renderLabel(label: Map<String, String>): String =
        if (label.isEmpty()) "无" else label.entries.joinToString(separator = "，") { (language, text) -> "$language=$text" }

    private fun parseInstance(schema: JsonObject): InstanceNode {
        val fields: Map<String, InstanceField> =
            (schema["fields"]?.jsonArray ?: JsonArray(emptyList()))
                .map { element ->
                    val obj: JsonObject = element.jsonObject
                    val name: String = obj.stringOrNull("name") ?: error("实例 schema 字段缺少 name")
                    InstanceField(
                        name = name,
                        type = obj.stringOrNull("type").orEmpty(),
                        itemsType = obj["items"]?.jsonObject?.stringOrNull("type"),
                        label = parseLabel(obj["label"]),
                        widget = obj.stringOrNull("x-widget"),
                    )
                }.associateBy { field -> field.name }
        val nested: Map<String, InstanceNode> =
            (schema["nested"]?.jsonObject ?: JsonObject(emptyMap())).mapValues { (_, value) ->
                parseInstance(value.jsonObject)
            }
        return InstanceNode(fields = fields, nested = nested)
    }

    private fun parseLabel(element: kotlinx.serialization.json.JsonElement?): Map<String, String> =
        when (element) {
            is JsonObject -> {
                element.entries
                    .mapNotNull { (language, value) ->
                        val text: String =
                            (value as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
                                ?: return@mapNotNull null
                        language to text
                    }.toMap()
            }

            is JsonPrimitive -> {
                if (element.isString) mapOf("zh_CN" to element.content) else emptyMap()
            }

            else -> {
                emptyMap()
            }
        }

    private data class InstanceNode(
        val fields: Map<String, InstanceField>,
        val nested: Map<String, InstanceNode>,
    )

    private data class InstanceField(
        val name: String,
        val type: String,
        val itemsType: String?,
        val label: Map<String, String>,
        val widget: String?,
    )

    private companion object {
        private const val ROOT_CLASS: String = "Config"
        private const val A_MEMORIX_ROOT: String = "a_memorix"
        private val SKIP_FIELDS: Set<String> = setOf("field_docs", "_validate_any", "suppress_any_warning")
    }
}
