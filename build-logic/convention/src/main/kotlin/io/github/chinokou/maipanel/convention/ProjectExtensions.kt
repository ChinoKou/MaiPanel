package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.file.Directory
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import java.io.StringReader
import java.util.Properties

/** 版本目录（docs/ARCHITECTURE.md R9）；约定插件源码没有构建脚本的生成访问器。 */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** 读取 `versions.<alias>`；缺失时抛出带别名的异常。 */
internal fun Project.catalogVersion(alias: String): String =
    libs
        .findVersion(alias)
        .orElseThrow { IllegalStateException("版本目录缺少 versions.$alias") }
        .requiredVersion

/** 读取 `libraries.<alias>`；缺失时抛出带别名的异常。 */
internal fun Project.library(alias: String): Provider<MinimalExternalModuleDependency> =
    libs
        .findLibrary(alias)
        .orElseThrow { IllegalStateException("版本目录缺少 libraries.$alias") }

/** 读取版本目录的 `compileSdk` 与 `compileSdkMinor`，统一设置 Android 编译 SDK 级别（docs/ARCHITECTURE.md §5.3）。 */
internal fun Project.configureCompileSdk(spec: CompileSdkSpec) {
    val major: Int = catalogVersion("compileSdk").toInt()
    val minor: Int = catalogVersion("compileSdkMinor").toInt()
    spec.version =
        spec.release(major) {
            minorApiLevel = minor
        }
}

/** Kotlin 字节码目标与 Java 编译目标取同一个值，并将无用表达式（如 `else -> { Unit }`）提升为编译错误（docs/ARCHITECTURE.md §5.3 第 1 条）。 */
internal fun Project.configureKotlinJvmTarget(options: KotlinJvmCompilerOptions) {
    options.jvmTarget.set(JvmTarget.fromTarget(catalogVersion("javaVersion")))
    options.freeCompilerArgs.add("-Xwarning-level=UNUSED_EXPRESSION:error")
}

/**
 * JVM 模块的共用设置：`maipanel.jvm.library` 与 `maipanel.jvm.tool` 都调用它。
 *
 * `com.android.lint` 在 Java 基础插件出现后才注册任务，因此排在 Kotlin JVM 插件之后。
 * 单元测试运行在执行 Gradle 的 JDK 上，编译仍由工具链限制在 `javaVersion` 的 API 范围内。
 */
internal fun Project.configureJvmModule() {
    pluginManager.apply("org.jetbrains.kotlin.jvm")
    pluginManager.apply("com.android.lint")

    val javaLanguageVersion: JavaLanguageVersion =
        JavaLanguageVersion.of(catalogVersion("javaVersion").toInt())
    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(javaLanguageVersion)
        }
    }
    extensions.configure<KotlinJvmProjectExtension> {
        val options: KotlinJvmCompilerOptions = compilerOptions
        configureKotlinJvmTarget(options)
    }

    dependencies.add("testImplementation", library("kotlin-test"))
    dependencies.add("testImplementation", library("junit"))

    val testLauncher: Provider<JavaLauncher> =
        extensions.getByType<JavaToolchainService>().launcherFor {
            languageVersion.set(JavaLanguageVersion.current())
        }
    tasks.withType(Test::class.java).configureEach {
        useJUnit()
        javaLauncher.set(testLauncher)
    }

    // 质量门按 Android 变体任务名书写，JVM 模块注册同名任务后三条命令覆盖全部模块（docs/ARCHITECTURE.md §13 第 1 条）。
    tasks.register("lintDebug") {
        group = "verification"
        dependsOn("lint")
    }
    tasks.register("testDebugUnitTest") {
        group = "verification"
        dependsOn("test")
    }
    tasks.register("pureJvmTest") {
        group = "verification"
        dependsOn("test")
    }
}

/**
 * 读取仓库根 `local.properties` 的键，文件或键缺失时得到空串。
 *
 * 本机路径只在任务执行时求值，因此不会进入配置缓存的输入记录；任务用 `onlyIf` 判断键是否存在，
 * 再用同一个 Provider 通过命令行参数提供器取得路径。
 */
public fun Project.localPropertyValue(key: String): Provider<String> {
    val rootDirectory: Directory = rootProject.layout.projectDirectory
    return providers
        .fileContents(rootDirectory.file(LOCAL_PROPERTIES_FILE))
        .asText
        .orElse("")
        .map { text: String ->
            if (text.isBlank()) {
                ""
            } else {
                Properties().apply { load(StringReader(text)) }.getProperty(key).orEmpty()
            }
        }
}

/**
 * 按 Gradle 属性、环境变量与 `local.properties` 的先后顺序解析外部配置，均缺失或为空白时无值。
 *
 * 全部来源均通过 Gradle Provider 读取，避免在配置阶段执行同步文件 IO 并保持配置缓存兼容。
 */
public fun Project.externalSetting(
    propertyKey: String,
    envKey: String,
): Provider<String> {
    fun Provider<String>.nonBlankOrNull(): Provider<String> =
        flatMap { raw: String ->
            val trimmed: String = raw.trim()
            providers.provider { trimmed.takeIf(String::isNotEmpty) }
        }

    return providers
        .gradleProperty(propertyKey)
        .nonBlankOrNull()
        .orElse(providers.environmentVariable(envKey).nonBlankOrNull())
        .orElse(localPropertyValue(propertyKey).nonBlankOrNull())
}

/** 读取布尔型 Gradle 属性，仅取值忽略大小写等于 `true` 时为真。 */
public fun Project.booleanGradleProperty(propertyKey: String): Provider<Boolean> =
    providers
        .gradleProperty(propertyKey)
        .map { value: String -> value.trim().equals("true", ignoreCase = true) }
        .orElse(false)

/** 将外部路径字符串按绝对路径或仓库根相对路径解析为标准文件位置。 */
public fun Project.resolvePathFromRoot(rawPath: String): java.io.File {
    val candidate = java.io.File(rawPath)
    return if (candidate.isAbsolute) candidate else rootProject.file(rawPath)
}

private const val LOCAL_PROPERTIES_FILE: String = "local.properties"
