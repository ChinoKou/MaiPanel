package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.FileTree
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

/**
 * `:app` 的约定插件：SDK 级别、Java 版本、应用版本、依赖注入与架构测试的源码输入
 * （docs/ARCHITECTURE.md §5.3、§13、R9）。
 *
 * Hilt Gradle 插件只由 `:app` 应用：库模块只应用 KSP 与 Hilt 处理器，聚合与字节码转换由应用插件完成
 * （§5.3）。KSP 与 Hilt 插件都在这里按 id 应用，与根 `plugins` 的声明处在同一个 class loader 范围。
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")
            val javaVersion: JavaVersion = JavaVersion.toVersion(catalogVersion("javaVersion"))
            val resolvedVersionName: String = resolveAppVersionName()
            val baseVersionCode: Int = computeAppVersionCode(versionName = resolvedVersionName, abi = null)
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    configureCompileSdk(this)
                }
                defaultConfig {
                    minSdk = catalogVersion("minSdk").toInt()
                    targetSdk = catalogVersion("targetSdk").toInt()
                    versionCode = baseVersionCode
                    versionName = resolvedVersionName
                }
                compileOptions {
                    sourceCompatibility = javaVersion
                    targetCompatibility = javaVersion
                }
            }
            extensions.configure<KotlinAndroidProjectExtension> {
                val options: KotlinJvmCompilerOptions = compilerOptions
                configureKotlinJvmTarget(options)
            }
            // Hilt 插件要求模块声明运行时与处理器依赖（§5.3）。
            dependencies {
                add("implementation", library("hilt-android"))
                add("ksp", library("hilt-compiler"))
            }
            registerArchitectureTestSources()
            registerAndroidPureJvmTest()
        }
    }
}

/**
 * 架构测试的源码输入：各模块的 Kotlin 源码不在 `:app` 的编译输入中，登记后任何模块的源码变化
 * 都让架构测试重新执行（docs/ARCHITECTURE.md §13）。
 */
private fun Project.registerArchitectureTestSources() {
    val architectureSources: FileTree =
        fileTree(rootDir) {
            include("**/src/**/*.kt")
            exclude("**/build/**", "build-logic/**", ".gradle/**", ".kotlin/**", ".idea/**", "docs/**", ".local/**")
        }
    tasks.withType(Test::class.java).configureEach {
        inputs
            .files(architectureSources)
            .withPropertyName("architectureSources")
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }
}
