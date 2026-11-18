package io.github.chinokou.maipanel.convention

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

/** JDK 17 及以上运行 Robolectric 需要的 `--add-opens` 参数；库模块与应用模块的单元测试共用。 */
internal val robolectricJvmArgs: List<String> =
    listOf(
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
        "--add-opens=java.base/java.net=ALL-UNNAMED",
        "--add-opens=java.base/java.security=ALL-UNNAMED",
        "--add-opens=java.base/java.text=ALL-UNNAMED",
        "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
        "--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
    )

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

/** Kotlin 字节码目标与 Java 编译目标取同一个值（docs/ARCHITECTURE.md §5.3 第 1 条）。 */
internal fun Project.configureKotlinJvmTarget(options: KotlinJvmCompilerOptions) {
    options.jvmTarget.set(JvmTarget.fromTarget(catalogVersion("javaVersion")))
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

private const val LOCAL_PROPERTIES_FILE: String = "local.properties"
