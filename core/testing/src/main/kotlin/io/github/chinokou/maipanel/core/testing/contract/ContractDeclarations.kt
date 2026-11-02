package io.github.chinokou.maipanel.core.testing.contract

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EndpointDeclaration
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.classgraph.ClassGraph
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.HTTP
import retrofit2.http.OPTIONS
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import kotlin.coroutines.Continuation

/** 契约声明的公共部分：方法、路径模板与来源（docs/ARCHITECTURE.md §2 第 3 条）。 */
public sealed interface ContractDeclaration {
    /** HTTP 方法名或 `WEBSOCKET`；注解中的方法可能不在 `EndpointMethod` 中，因此用字符串保存。 */
    public val method: String

    /** 端点索引中的路径模板。 */
    public val pathTemplate: String

    /** 声明来源：`类名#方法名` 或类名。 */
    public val source: String

    /** Api 方法声明：接口中带 Retrofit HTTP 注解的方法。 */
    public data class ApiMethod(
        override val method: String,
        override val pathTemplate: String,
        override val source: String,
        val returnsApiResult: Boolean,
        val envelope: EnvelopeKind?,
    ) : ContractDeclaration

    /** 实现 [EndpointDeclaration] 的 Kotlin `object`。 */
    public data class EndpointObject(
        override val method: String,
        override val pathTemplate: String,
        override val source: String,
    ) : ContractDeclaration
}

/** 契约声明扫描结果：声明与扫描问题。 */
public data class ContractScan(
    val declarations: List<ContractDeclaration>,
    val problems: List<String>,
)

/**
 * 扫描 [rootPackage] 下的契约声明（docs/ARCHITECTURE.md §2 第 3 条）。
 *
 * ClassGraph 只列出类名；方法、注解与字段都经 Java 反射读取，类的静态初始化只在读取
 * Kotlin `object` 的单例字段时发生。[rejectedPackages] 中的类被排除。
 *
 * [classpathRoots] 为空时扫描线程上下文类加载器的类路径；非空时只扫描这些类路径根，
 * 用于把扫描限定在产品代码的输出上，测试源码中的类因此不进入结果。
 */
public fun scanContract(
    rootPackage: String,
    rejectedPackages: List<String> = emptyList(),
    classpathRoots: List<File> = emptyList(),
): ContractScan {
    val loader: ClassLoader =
        Thread.currentThread().contextClassLoader
            ?: throw IllegalStateException("线程上下文类加载器缺失，无法扫描契约声明")
    val classNames: List<String> = listClassNames(rootPackage, rejectedPackages, classpathRoots, loader)
    val declarations: MutableList<ContractDeclaration> = mutableListOf()
    val problems: MutableList<String> = mutableListOf()
    for (name in classNames) {
        val scannedClass: Class<*> = Class.forName(name, false, loader)
        if (scannedClass.isInterface) {
            scannedClass.declaredMethods.forEach { method ->
                readApiMethod(scannedClass, method, declarations, problems)
            }
        } else if (!Modifier.isAbstract(scannedClass.modifiers) &&
            EndpointDeclaration::class.java.isAssignableFrom(scannedClass)
        ) {
            readEndpointObject(scannedClass, declarations, problems)
        }
    }
    return ContractScan(declarations = declarations, problems = problems)
}

private fun listClassNames(
    rootPackage: String,
    rejectedPackages: List<String>,
    classpathRoots: List<File>,
    loader: ClassLoader,
): List<String> {
    val graph: ClassGraph =
        ClassGraph()
            .enableClassInfo()
            .ignoreClassVisibility()
            .acceptPackages(rootPackage)
    if (classpathRoots.isEmpty()) {
        graph.enableClassLoaders(loader)
    } else {
        graph.enableClasspathEntries(classpathRoots)
    }
    if (rejectedPackages.isNotEmpty()) {
        graph.rejectPackages(*rejectedPackages.toTypedArray())
    }
    return graph.scan().use { scanResult -> scanResult.allClasses.map { classInfo -> classInfo.name } }
}

private fun readApiMethod(
    declaringClass: Class<*>,
    method: Method,
    declarations: MutableList<ContractDeclaration>,
    problems: MutableList<String>,
) {
    val calls: List<HttpCall> = method.annotations.mapNotNull { annotation -> readHttpCall(annotation) }
    if (calls.isEmpty()) {
        return
    }
    val source: String = "${declaringClass.name}#${method.name}"
    if (calls.size > 1) {
        problems += "方法带有多个 HTTP 注解：$source"
        return
    }
    val call: HttpCall = calls.single()
    declarations +=
        ContractDeclaration.ApiMethod(
            method = call.method,
            pathTemplate = call.path,
            source = source,
            returnsApiResult = returnsApiResult(method),
            envelope = readEnvelope(method),
        )
}

private fun readEndpointObject(
    scannedClass: Class<*>,
    declarations: MutableList<ContractDeclaration>,
    problems: MutableList<String>,
) {
    val instanceField: Field =
        try {
            scannedClass.getDeclaredField("INSTANCE")
        } catch (_: NoSuchFieldException) {
            problems += "实现 EndpointDeclaration 的类不是 Kotlin object：${scannedClass.name}"
            return
        }
    if (!instanceField.trySetAccessible()) {
        problems += "无法读取 INSTANCE 字段：${scannedClass.name}"
        return
    }
    val instance: EndpointDeclaration? = instanceField.get(null) as? EndpointDeclaration
    if (instance == null) {
        problems += "INSTANCE 字段不是 EndpointDeclaration：${scannedClass.name}"
        return
    }
    declarations +=
        ContractDeclaration.EndpointObject(
            method = instance.method.name,
            pathTemplate = instance.pathTemplate,
            source = scannedClass.name,
        )
}

private fun readHttpCall(annotation: Annotation): HttpCall? =
    when (annotation) {
        is GET -> HttpCall(method = "GET", path = annotation.value)
        is HEAD -> HttpCall(method = "HEAD", path = annotation.value)
        is POST -> HttpCall(method = "POST", path = annotation.value)
        is PUT -> HttpCall(method = "PUT", path = annotation.value)
        is PATCH -> HttpCall(method = "PATCH", path = annotation.value)
        is DELETE -> HttpCall(method = "DELETE", path = annotation.value)
        is OPTIONS -> HttpCall(method = "OPTIONS", path = annotation.value)
        is HTTP -> HttpCall(method = annotation.method, path = annotation.path)
        else -> null
    }

private fun readEnvelope(method: Method): EnvelopeKind? {
    val annotation: ResponseEnvelope? = method.getAnnotation(ResponseEnvelope::class.java)
    return annotation?.kind
}

/** 挂起方法的返回类型取 Continuation 类型参数的下界，普通方法取泛型返回类型（Retrofit 的处理方式相同）。 */
private fun returnsApiResult(method: Method): Boolean = rawClassOf(returnedType(method)) == ApiResult::class.java

private fun returnedType(method: Method): Type {
    val parameterTypes: Array<Class<*>> = method.parameterTypes
    if (parameterTypes.isEmpty() || parameterTypes.last() != Continuation::class.java) {
        return method.genericReturnType
    }
    val continuationType: Type = method.genericParameterTypes.last()
    if (continuationType !is ParameterizedType) {
        return Any::class.java
    }
    val argument: Type = continuationType.actualTypeArguments.firstOrNull() ?: return Any::class.java
    return if (argument is WildcardType) argument.lowerBounds.firstOrNull() ?: Any::class.java else argument
}

private fun rawClassOf(type: Type): Class<*>? =
    when (type) {
        is Class<*> -> type
        is ParameterizedType -> type.rawType as? Class<*>
        else -> null
    }

private data class HttpCall(
    val method: String,
    val path: String,
)
