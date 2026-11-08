package io.github.chinokou.maipanel.convention

import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.HasHostTests
import com.android.build.api.variant.HostTestBuilder
import com.android.build.api.variant.Variant
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

/**
 * 生成单元测试的 `robolectric.properties`：沙箱 SDK 与图形模式取构建输入
 * （docs/ARCHITECTURE.md §5.3 第 7 条）。
 *
 * 这两项之外没有系统属性可设置，`robolectric.properties` 是同时固定两项的入口；模块脚本不再手写该文件，
 * 单个测试类可以用 `@Config` 覆盖 SDK。
 */
abstract class GenerateRobolectricProperties : DefaultTask() {
    /** 生成目录，由 AGP 登记为宿主单元测试的 Java 资源目录。 */
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    /** Robolectric 沙箱 SDK，取值来自版本目录。 */
    @get:Input
    abstract val sdk: Property<String>

    /** Robolectric 图形模式；读取像素的界面测试需要 `NATIVE`。 */
    @get:Input
    abstract val graphicsMode: Property<String>

    /** 每次执行重写完整内容，避免上一次生成的内容残留。 */
    @TaskAction
    fun generate() {
        val propertyFile = outputDir.get().asFile.resolve("robolectric.properties")
        propertyFile.parentFile.mkdirs()
        propertyFile.writeText("sdk=${sdk.get()}\ngraphicsMode=${graphicsMode.get()}\n")
    }
}

/**
 * 为每个 Android 变体的宿主单元测试登记一个生成 `robolectric.properties` 的任务。
 *
 * 任务按变体区分：`addGeneratedSourceDirectory` 会为每次登记设置任务的输出目录，同一个任务登记到两个变体时
 * 后一次会覆盖前一次，两个变体的测试因此共用同一个目录。
 *
 * @param androidComponents 库或应用插件注册的 components 扩展，变体类型由它决定。
 */
internal fun <VariantT : Variant> Project.configureRobolectricEnvironment(androidComponents: AndroidComponentsExtension<*, *, VariantT>) {
    val robolectricSdk: String = catalogVersion("robolectricSdk")
    androidComponents.onVariants { variant ->
        val hostTest =
            (variant as? HasHostTests)
                ?.hostTests
                ?.get(HostTestBuilder.UNIT_TEST_TYPE)
                ?: return@onVariants
        val variantName: String = variant.name.replaceFirstChar { character -> character.uppercase() }
        val generateTask =
            tasks.register<GenerateRobolectricProperties>("generate${variantName}RobolectricProperties") {
                group = "android"
                description = "生成 ${variant.name} 变体宿主单元测试的 robolectric.properties"
                sdk.set(robolectricSdk)
                graphicsMode.set("NATIVE")
            }
        hostTest.sources.resources?.addGeneratedSourceDirectory(
            taskProvider = generateTask,
            wiredWith = GenerateRobolectricProperties::outputDir,
        )
    }
}
