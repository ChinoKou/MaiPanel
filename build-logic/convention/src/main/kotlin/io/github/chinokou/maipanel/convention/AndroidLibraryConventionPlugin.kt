package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

/**
 * Android 库模块的约定插件：SDK 级别、Java 版本、由模块路径推出的 namespace 与单元测试环境
 * （docs/ARCHITECTURE.md §5.3、R13）。
 *
 * Android 库模块的 lint 由 AGP 自带，不应用 `com.android.lint`：同时应用时 AGP 已注册
 * `lintDebug` 等变体任务，重复注册会失败。
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            val javaVersion: JavaVersion = JavaVersion.toVersion(catalogVersion("javaVersion"))
            extensions.configure<LibraryExtension> {
                namespace = moduleNamespace()
                compileSdk {
                    version = release(catalogVersion("compileSdk").toInt())
                }
                defaultConfig {
                    minSdk = catalogVersion("minSdk").toInt()
                }
                compileOptions {
                    sourceCompatibility = javaVersion
                    targetCompatibility = javaVersion
                }
                // 纯 Android 库的资源处理默认开启，写明以免被误关（docs/ARCHITECTURE.md §11.9 的字符串资源需要它）。
                androidResources {
                    enable = true
                }
                // Robolectric 通过 AGP 生成的 test_config 读取合并后的资源与清单。
                testOptions {
                    unitTests {
                        isIncludeAndroidResources = true
                    }
                }
            }
            extensions.configure<KotlinAndroidProjectExtension> {
                val options: KotlinJvmCompilerOptions = compilerOptions
                configureKotlinJvmTarget(options)
                // core 模块开启 explicit API 模式（docs/ARCHITECTURE.md R13）。
                if (path.startsWith(":core:")) {
                    explicitApi()
                }
            }
            tasks.withType(Test::class.java).configureEach {
                jvmArgs(*robolectricJvmArgs.toTypedArray())
            }
            configureRobolectricEnvironment(extensions.getByType<LibraryAndroidComponentsExtension>())
        }
    }
}

/**
 * namespace 由模块路径推出：去掉前导冒号，按冒号分段，每段去掉连字符后以小写拼接
 * （docs/ARCHITECTURE.md §4）。
 */
private fun Project.moduleNamespace(): String {
    val segments: List<String> = path.trimStart(':').split(':').map { it.replace("-", "").lowercase() }
    return "io.github.chinokou.maipanel." + segments.joinToString(".")
}

/** JDK 17 及以上运行 Robolectric 需要的 `--add-opens` 参数。 */
private val robolectricJvmArgs: List<String> =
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
