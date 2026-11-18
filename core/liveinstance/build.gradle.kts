import io.github.chinokou.maipanel.convention.localPropertyValue
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.TaskProvider
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // LiveMaiBot 的公开签名含 ServerEndpoint、Secret 与 BackendSession。
    api(project(":core:network"))
    api(project(":core:security"))
    api(project(":core:common"))
    // 实例生命周期按计划依赖会话模块，后续实机测试设施由这里统一装配。
    implementation(project(":core:session"))
}

// 实例生命周期只在维护者本机有实例配置时执行：键是否存在由任务在执行期判断，
// 源码根与实例目录也在执行期从 local.properties 读取（AGENTS.md §2.5、docs/ARCHITECTURE.md §13 第 3 条）。
// 本机配置以任务配置块内的局部变量交给 onlyIf 与命令行参数，避免闭包引用构建脚本对象。
val startLiveInstance: TaskProvider<JavaExec> =
    tasks.register<JavaExec>("startLiveInstance") {
        group = "verification"
        description = "启动本机 MaiBot 实例，等待健康检查通过"
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("io.github.chinokou.maipanel.core.liveinstance.cli.LiveInstanceCliKt")
        val instanceSetting: Provider<String> = project.localPropertyValue("maipanel.liveTest.instance")
        val repositoryRootPath: String = rootProject.layout.projectDirectory.asFile.absolutePath
        onlyIf {
            val configured: Boolean = instanceSetting.get().isNotBlank()
            if (!configured) {
                logger.lifecycle("startLiveInstance 跳过：local.properties 缺少键 maipanel.liveTest.instance")
            }
            configured
        }
        argumentProviders.add(
            CommandLineArgumentProvider { listOf("start", repositoryRootPath) },
        )
    }

val stopLiveInstance: TaskProvider<JavaExec> =
    tasks.register<JavaExec>("stopLiveInstance") {
        group = "verification"
        description = "按 PID 文件终止本机 MaiBot 实例进程树"
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("io.github.chinokou.maipanel.core.liveinstance.cli.LiveInstanceCliKt")
        val instanceSetting: Provider<String> = project.localPropertyValue("maipanel.liveTest.instance")
        val repositoryRootPath: String = rootProject.layout.projectDirectory.asFile.absolutePath
        onlyIf {
            val configured: Boolean = instanceSetting.get().isNotBlank()
            if (!configured) {
                logger.lifecycle("stopLiveInstance 跳过：local.properties 缺少键 maipanel.liveTest.instance")
            }
            configured
        }
        argumentProviders.add(
            CommandLineArgumentProvider { listOf("stop", repositoryRootPath) },
        )
    }

// 启动失败也要执行清理：finalizedBy 在 startLiveInstance 失败后仍然运行 stopLiveInstance。
startLiveInstance.configure { finalizedBy(stopLiveInstance) }
