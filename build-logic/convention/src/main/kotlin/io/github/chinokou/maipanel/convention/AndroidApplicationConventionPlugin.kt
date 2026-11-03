package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.FileTree
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

/**
 * `:app` 的约定插件：SDK 级别、Java 版本、应用版本与架构测试的源码输入
 * （docs/ARCHITECTURE.md §5.3、§13、R9）。
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            val javaVersion: JavaVersion = JavaVersion.toVersion(catalogVersion("javaVersion"))
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(catalogVersion("compileSdk").toInt())
                }
                defaultConfig {
                    minSdk = catalogVersion("minSdk").toInt()
                    targetSdk = catalogVersion("targetSdk").toInt()
                    versionCode = catalogVersion("appVersionCode").toInt()
                    versionName = catalogVersion("appVersionName")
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
            configureRobolectricEnvironment(extensions.getByType<ApplicationAndroidComponentsExtension>())
            registerArchitectureTestSources()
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
            exclude("**/build/**", "build-logic/**", ".gradle/**", ".kotlin/**", ".idea/**", "docs/**")
        }
    tasks.withType(Test::class.java).configureEach {
        inputs
            .files(architectureSources)
            .withPropertyName("architectureSources")
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }
}
