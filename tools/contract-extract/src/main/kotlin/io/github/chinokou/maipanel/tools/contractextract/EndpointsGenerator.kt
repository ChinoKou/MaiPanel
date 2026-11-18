package io.github.chinokou.maipanel.tools.contractextract

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asClassName
import java.security.MessageDigest

/** 端点方法的固定顺序；`EndpointMethod` 的条目与生成摘要都按这个顺序排列。 */
internal val ENDPOINT_METHOD_ORDER: List<String> = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE", "WEBSOCKET")

internal data class IndexRow(
    val method: String,
    val path: String,
    val domain: String,
)

private const val GENERATED_PACKAGE: String = "io.github.chinokou.maipanel.core.contract.generated"

private const val GENERATED_FILE_COMMENT: String =
    "由契约快照的端点索引生成，禁止手改；重新生成的方法见 docs/ARCHITECTURE.md §2"

/**
 * 用 KotlinPoet 生成 `Endpoints.kt` 的源码文本（docs/ARCHITECTURE.md §2）。
 *
 * 长 `listOf(...)` 保持单行，格式化交给质量门的 `spotlessApply`；生成器不控制换行。
 */
internal fun generateEndpoints(rows: List<IndexRow>): String {
    val methodType: ClassName = ClassName(GENERATED_PACKAGE, "EndpointMethod")
    val domainType: ClassName = ClassName(GENERATED_PACKAGE, "EndpointDomain")
    val endpointType: ClassName = ClassName(GENERATED_PACKAGE, "Endpoint")
    val domainNames: Map<String, String> =
        rows
            .map { row -> row.domain }
            .distinct()
            .sorted()
            .associateWith(::pascalCase)

    val methodEnum: TypeSpec =
        TypeSpec
            .enumBuilder("EndpointMethod")
            .apply {
                ENDPOINT_METHOD_ORDER
                    .filter { method -> rows.any { row -> row.method == method } }
                    .forEach { method -> addEnumConstant(method) }
            }.build()

    val domainEnum: TypeSpec =
        TypeSpec
            .enumBuilder("EndpointDomain")
            .apply { domainNames.forEach { (_, name) -> addEnumConstant(name) } }
            .build()

    val endpointClass: TypeSpec =
        TypeSpec
            .classBuilder("Endpoint")
            .addModifiers(KModifier.DATA)
            .primaryConstructor(
                FunSpec
                    .constructorBuilder()
                    .addParameter("method", methodType)
                    .addParameter("pathTemplate", String::class)
                    .addParameter("domain", domainType)
                    .build(),
            ).addProperty(PropertySpec.builder("method", methodType).initializer("method").build())
            .addProperty(PropertySpec.builder("pathTemplate", String::class).initializer("pathTemplate").build())
            .addProperty(PropertySpec.builder("domain", domainType).initializer("domain").build())
            .addKdoc("一个端点：方法、路径模板与所属领域。")
            .build()

    val endpointsInitializer: CodeBlock.Builder = CodeBlock.builder().add("listOf(")
    rows.forEachIndexed { index, row ->
        if (index > 0) {
            endpointsInitializer.add(", ")
        }
        endpointsInitializer.add(
            "%T(%T.%L, %S, %T.%L)",
            endpointType,
            methodType,
            row.method,
            row.path,
            domainType,
            domainNames.getValue(row.domain),
        )
    }
    endpointsInitializer.add(")")

    val allProperty: PropertySpec =
        PropertySpec
            .builder("all", List::class.asClassName().parameterizedBy(endpointType))
            .initializer(endpointsInitializer.build())
            .addKdoc("全部端点，顺序与端点索引一致。")
            .build()

    val checksumProperty: PropertySpec =
        PropertySpec
            .builder("CHECKSUM", String::class)
            .addModifiers(KModifier.CONST)
            .initializer("%S", checksum(rows, domainNames))
            .addKdoc(
                "端点数据校验值（docs/ARCHITECTURE.md R12）：每个端点写成 `方法名\\t路径模板\\t领域名`，" +
                    "按 [all] 的顺序以换行连接，对 UTF-8 字节取 SHA-256，写成小写十六进制。",
            ).build()

    val endpointsObject: TypeSpec =
        TypeSpec
            .objectBuilder("Endpoints")
            .addProperty(allProperty)
            .addProperty(checksumProperty)
            .build()

    return FileSpec
        .builder(GENERATED_PACKAGE, "Endpoints")
        .indent("    ")
        .addFileComment(GENERATED_FILE_COMMENT)
        .addType(methodEnum)
        .addType(domainEnum)
        .addType(endpointClass)
        .addType(endpointsObject)
        .build()
        .toString()
}

/**
 * 按端点索引的顺序，把每个端点写成 `方法名\t路径模板\t领域名` 并以换行连接，
 * 对 UTF-8 字节计算 SHA-256（docs/ARCHITECTURE.md R12）。
 */
private fun checksum(
    rows: List<IndexRow>,
    domainNames: Map<String, String>,
): String {
    val payload: String =
        rows.joinToString(separator = "\n") { row ->
            "${row.method}\t${row.path}\t${domainNames.getValue(row.domain)}"
        }
    val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
}

/** 连字符形式转为大驼峰形式，例如 `assets-statistics-page` 转为 `AssetsStatisticsPage`。 */
private fun pascalCase(stem: String): String =
    stem
        .split('-')
        .joinToString(separator = "") { part -> part.replaceFirstChar { character -> character.uppercase() } }
