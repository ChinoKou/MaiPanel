import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.tool")
}

dependencies {
    implementation(libs.dom4j)
}

/** 图标源目录与生成物路径；生成任务与校验测试共用。 */
val iconSourceDirectory: Directory = rootProject.layout.projectDirectory.dir("core/designsystem/src/main/icons")
val generatedIconFile: RegularFile =
    rootProject.layout.projectDirectory.file(
        "core/designsystem/src/main/kotlin/io/github/chinokou/maipanel/core/designsystem/icon/generated/MaiIconsGenerated.kt",
    )

/** 生成任务：读取图标源文件，写出生成物。 */
val generateIcons =
    tasks.register<JavaExec>("generateIcons") {
        group = "build"
        description = "读取 core:designsystem 的图标源文件，生成 MaiIconsGenerated.kt"

        inputs.dir(iconSourceDirectory).withPropertyName("iconSources").withPathSensitivity(PathSensitivity.RELATIVE)
        outputs.file(generatedIconFile).withPropertyName("generatedIcons")

        val iconSourcePath: String = iconSourceDirectory.asFile.absolutePath
        val generatedIconPath: String = generatedIconFile.asFile.absolutePath
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("io.github.chinokou.maipanel.tools.genicons.MainKt")
        argumentProviders.add(CommandLineArgumentProvider { listOf(iconSourcePath, generatedIconPath) })
    }

tasks.withType<Test>().configureEach {
    // 校验测试在运行时读取图标源文件与生成物（docs/ARCHITECTURE.md R12），两者都声明为输入，
    // 增量构建下手改生成物会重新执行测试。同一次构建里请求生成与校验时先生成再校验，
    // 两条任务之间的先后因此显式声明。
    inputs
        .dir(iconSourceDirectory)
        .withPropertyName("iconSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .file(generatedIconFile)
        .withPropertyName("generatedIcons")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    mustRunAfter(generateIcons)
    systemProperty("maipanel.rootDir", rootProject.layout.projectDirectory.asFile.absolutePath)
}
