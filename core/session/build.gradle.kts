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

    // 只在执行阶段判断环境变量是否存在，不读取其中的值：Token 不进入配置缓存的输入记录（R5）。
    // onlyIf 每次执行都会重新求值，变量出现或消失不需要让配置缓存失效。
    onlyIf { task ->
        val missingVariables: List<String> =
            listOf("MAIPANEL_LIVE_ENDPOINT", "MAIPANEL_LIVE_TOKEN")
                .filter { name -> System.getenv(name).isNullOrEmpty() }
        if (missingVariables.isNotEmpty()) {
            task.logger.lifecycle("liveTest 跳过：缺少环境变量 ${missingVariables.joinToString(separator = "、")}")
        }
        missingVariables.isEmpty()
    }
}
