import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    id("maipanel.android.application")
    id("maipanel.android.compose")
    // 外壳测试的目的地需要 @Serializable（NavKey 由 rememberNavBackStack 保存）。
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 生成运行时依赖清单（docs/ARCHITECTURE.md §11.5）。
 *
 * 清单每行一个构件，只写 `group:name`、不写版本号；输出目录接入 AGP 的 generated assets，页面从合并后
 * 的 assets 读取，许可映射在 `feature:settings` 的 `LicenseCatalog`。
 */
abstract class GenerateRuntimeLibraries : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val classpath: ConfigurableFileCollection

    @get:Input
    abstract val libraries: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDir.get().asFile.resolve("licenses")
        directory.mkdirs()
        directory.resolve("runtime-libraries.txt").writeText(
            libraries.get().joinToString(separator = "\n", postfix = "\n"),
        )
    }
}

// 运行时类路径的构件清单任务（docs/ARCHITECTURE.md §11.5）：
// 清单只列外部构件，项目模块不进入；每个变体生成到构建目录，经 AGP 的 generated assets 进入打包，
// 源码树保持干净。
androidComponents {
    onVariants { variant ->
        val runtimeConfiguration = configurations.getByName("${variant.name}RuntimeClasspath")
        val classesView =
            runtimeConfiguration.incoming.artifactView {
                attributes {
                    attribute(Attribute.of("artifactType", String::class.java), "android-classes-jar")
                }
            }
        val libraryModules =
            classesView.artifacts.resolvedArtifacts.map { artifacts ->
                artifacts
                    .mapNotNull { artifact ->
                        (artifact.id.componentIdentifier as? ModuleComponentIdentifier)?.let { id ->
                            "${id.group}:${id.module}"
                        }
                    }.distinct()
                    .sorted()
            }
        val variantName: String = variant.name.replaceFirstChar { character -> character.uppercase() }
        val generateRuntimeLibraries =
            tasks.register<GenerateRuntimeLibraries>("generateRuntimeLibraries$variantName") {
                group = "build"
                description = "生成 ${variant.name} 的运行时依赖清单并作为 assets 打包"
                classpath.from(classesView.artifacts.artifactFiles)
                libraries.set(libraryModules)
                outputDir.set(layout.buildDirectory.dir("generated/runtimeLibraries/${variant.name}/assets"))
            }
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateRuntimeLibraries,
            GenerateRuntimeLibraries::outputDir,
        )
    }
}

tasks.withType<Test>().configureEach {
    // 许可测试读取 debug 生成任务的输出：清单变化时重新执行测试（docs/ARCHITECTURE.md §11.5）。
    val runtimeLibraries =
        layout.buildDirectory.file("generated/runtimeLibraries/debug/assets/licenses/runtime-libraries.txt")
    inputs.file(runtimeLibraries).withPropertyName("runtimeLibraries")
    systemProperty("maipanel.runtimeLibraries", runtimeLibraries.get().asFile.absolutePath)
    systemProperty("maipanel.rootDir", rootProject.layout.projectDirectory.asFile.absolutePath)
    dependsOn("generateRuntimeLibrariesDebug")
}

android {
    namespace = "io.github.chinokou.maipanel"

    defaultConfig {
        applicationId = "io.github.chinokou.maipanel"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    buildFeatures {
        // AppVersion 读取 BuildConfig.VERSION_NAME 与 VERSION_CODE（docs/ARCHITECTURE.md §5.1）。
        buildConfig = true
    }
    androidResources {
        // 语言列表由 values-* 目录生成；清单不手写 android:localeConfig（docs/ARCHITECTURE.md §12 第 2 条）。
        generateLocaleConfig = true
    }
}

dependencies {
    // :app 依赖 :core:testing 以外的全部 core 模块与全部 feature 模块（docs/ARCHITECTURE.md §5.2）。
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:security"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:session"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:form"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:connection"))
    implementation(project(":feature:expert"))
    implementation(project(":feature:home"))
    implementation(project(":feature:settings"))

    // 平台与界面能力；Compose 基础依赖由 maipanel.android.compose 提供。
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.datastore.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(project(":core:testing"))
    testImplementation(libs.hilt.android.testing)
    // Hilt 的测试处理器生成 TestComponentDataSupplier（单元测试在 Robolectric 下运行）。
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.lifecycle.runtime.testing)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
