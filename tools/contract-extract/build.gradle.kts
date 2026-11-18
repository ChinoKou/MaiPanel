import org.gradle.api.tasks.JavaExec
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.tool")
}

dependencies {
    // 实例访问接口与静态提取后的比对共用 :core:liveinstance。
    implementation(project(":core:liveinstance"))
    // 工具不使用序列化插件，JSON 用运行时库手搭（docs/ARCHITECTURE.md §2）。
    implementation(libs.kotlinx.serialization.json)
}

// 两个任务都直接调命令行进程；仓库根由 Gradle 在配置期给出，其余配置由进程在执行期从
// local.properties 读取（AGENTS.md §2.5）。
tasks.register<JavaExec>("extractContract") {
    group = "build"
    description = "从锚定 commit 的 MaiBot 源码静态导出契约事实与端点索引"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.chinokou.maipanel.tools.contractextract.ExtractCliKt")
    val repositoryRootPath: String = rootProject.layout.projectDirectory.asFile.absolutePath
    argumentProviders.add(CommandLineArgumentProvider { listOf("extract", repositoryRootPath) })
}

tasks.register<JavaExec>("compareContract") {
    group = "build"
    description = "与本机 MaiBot 实例比对静态事实并捕获配置 schema"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.chinokou.maipanel.tools.contractextract.ExtractCliKt")
    val repositoryRootPath: String = rootProject.layout.projectDirectory.asFile.absolutePath
    argumentProviders.add(CommandLineArgumentProvider { listOf("compare", repositoryRootPath) })
    // 比对需要实例运行：与 liveTest 相同，由 startLiveInstance 拉起、stopLiveInstance 收尾。
    dependsOn(":core:liveinstance:startLiveInstance")
    finalizedBy(":core:liveinstance:stopLiveInstance")
}
