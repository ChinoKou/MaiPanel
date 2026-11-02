import org.gradle.api.GradleException
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.CommandLineArgumentProvider
import java.io.StringReader
import java.util.Properties

plugins {
    id("maipanel.jvm.tool")
}

dependencies {
    implementation(libs.commonmark)
    implementation(libs.commonmark.ext.gfm.tables)
    implementation(libs.kotlinpoet)
}

tasks.register<JavaExec>("generateEndpoints") {
    group = "build"
    description = "读取契约快照的端点索引，生成 core:contract 的 Endpoints.kt"

    val repositoryRoot: Directory = rootProject.layout.projectDirectory
    val localPropertiesFile: RegularFile = repositoryRoot.file("local.properties")

    // 快照位置只在任务执行时取值：没有该键的机器上，其他构建照常进行。
    // 文件缺失时 fileContents 没有值，用空文字兜底，再由解析步骤给出带键名与文件路径的错误信息。
    val snapshotRelativePath: Provider<String> =
        providers
            .fileContents(localPropertiesFile)
            .asText
            .orElse(providers.provider<String> { "" })
            .map { text: String ->
                if (!localPropertiesFile.asFile.isFile) {
                    throw GradleException(
                        "找不到 ${localPropertiesFile.asFile}，无法读取键 maipanel.contractSnapshot",
                    )
                }
                val properties: Properties = Properties()
                properties.load(StringReader(text))
                properties.getProperty("maipanel.contractSnapshot")
                    ?: throw GradleException(
                        "local.properties 缺少键 maipanel.contractSnapshot，文件位置：${localPropertiesFile.asFile}",
                    )
            }
    val snapshotDirectory: Provider<Directory> =
        snapshotRelativePath.map { relativePath: String -> repositoryRoot.dir(relativePath) }
    val generatedEndpointsFile: RegularFile =
        repositoryRoot.file(
            "core/contract/src/main/kotlin/io/github/chinokou/maipanel/core/contract/generated/Endpoints.kt",
        )

    inputs.dir(snapshotDirectory).withPropertyName("contractSnapshot").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(generatedEndpointsFile).withPropertyName("generatedEndpoints")

    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.chinokou.maipanel.tools.genendpoints.MainKt")
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                snapshotDirectory.get().asFile.absolutePath,
                generatedEndpointsFile.asFile.absolutePath,
            )
        },
    )
}
