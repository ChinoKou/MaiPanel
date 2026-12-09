package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.ApplicationExtension
import io.github.chinokou.maipanel.convention.app.MaiPanelAppExtension
import io.github.chinokou.maipanel.convention.app.configureAppVariantsAndDistribution
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.FileTree
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

/**
 * `:app` 的约定插件：SDK 级别、Java 版本、应用版本与多 ABI 分包、依赖注入、打包校验、发布分发与架构测试源码输入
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
            val versionSpec: AppVersionSpec = resolveAppVersionSpec()
            val appExt: MaiPanelAppExtension =
                extensions.create<MaiPanelAppExtension>("maipanelApp").apply {
                    commonProguardFile.convention(layout.projectDirectory.file("proguard-rules.pro"))
                    extraProguardFilesByBuildType.convention(mapOf("debug" to listOf("proguard-debug.pro")))
                    expectedVariants.convention(setOf("debug", "release"))
                    allowedLocaleLanguages.convention(setOf("zh", "en"))
                    releaseAbiSizeLimitMiB.convention(16.0)
                    releaseUniversalSizeLimitMiB.convention(52.0)
                    releaseDistDir.convention(rootProject.layout.projectDirectory.dir("release-dist"))
                }

            extensions.configure<ApplicationExtension> {
                compileSdk {
                    configureCompileSdk(this)
                }
                defaultConfig {
                    minSdk = catalogVersion("minSdk").toInt()
                    targetSdk = catalogVersion("targetSdk").toInt()
                    versionCode = versionSpec.baseVersionCode
                    versionName = versionSpec.versionName
                }
                splits {
                    abi {
                        isEnable = true
                        reset()
                        include(*MAIPANEL_TARGET_ABIS.toTypedArray())
                        isUniversalApk = true
                    }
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
            configureAppVariantsAndDistribution(
                appExt = appExt,
                versionSpec = versionSpec,
            )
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
