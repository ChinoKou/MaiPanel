import io.github.chinokou.maipanel.convention.localPropertyValue
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.testing.Test
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // SessionState 含 CoreVersion 与 CoreSupport，SessionController 的方法返回 ApiResult、接收 BackendProfile。
    api(project(":core:common"))
    api(project(":core:contract"))
    api(project(":core:data"))
    api(project(":core:network"))
    // TokenVault 与 Secret 只在实现内部使用，调用方经 core:network 已能取得 Secret。
    implementation(project(":core:security"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}

// liveTest：连接真实实例的实机测试，不属于质量门（docs/ARCHITECTURE.md §13 第 3 条）。
// 编译类路径为 main 的输出加 testRuntimeClasspath，测试代码因此可以使用 core:testing 的设施。
val liveTestSourceSet = sourceSets.create("liveTest")
configurations[liveTestSourceSet.compileClasspathConfigurationName].extendsFrom(
    configurations.testRuntimeClasspath.get(),
)
configurations[liveTestSourceSet.runtimeClasspathConfigurationName].extendsFrom(
    configurations.testRuntimeClasspath.get(),
)
dependencies.add(liveTestSourceSet.implementationConfigurationName, sourceSets.main.get().output)

tasks.register<Test>("liveTest") {
    group = "verification"
    description = "连接真实 MaiBot 实例的只读实机测试"
    testClassesDirs = liveTestSourceSet.output.classesDirs
    classpath = liveTestSourceSet.runtimeClasspath

    // 实例由 :core:liveinstance 的任务启动与停止；实例不可用时整个套件跳过。
    dependsOn(":core:liveinstance:startLiveInstance")
    finalizedBy(":core:liveinstance:stopLiveInstance")

    // 实例目录来自仓库根 local.properties 的同一个键；任务在执行期读取，不写进配置缓存的输入记录。
    val instanceSetting: Provider<String> = project.localPropertyValue("maipanel.liveTest.instance")
    val repositoryRootPath: String = rootProject.layout.projectDirectory.asFile.absolutePath

    onlyIf {
        val configured: Boolean = instanceSetting.get().isNotBlank()
        if (!configured) {
            logger.lifecycle("liveTest 跳过：local.properties 缺少键 maipanel.liveTest.instance")
        }
        configured
    }

    // 测试进程与实例使用同一份本机配置：系统属性在执行期由 local.properties 解析为绝对路径。
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val instanceDirectory: File = File(repositoryRootPath, instanceSetting.get())
            listOf("-Dmaipanel.liveTest.instance=${instanceDirectory.absolutePath}")
        },
    )
}
