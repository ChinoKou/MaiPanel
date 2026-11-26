package io.github.chinokou.maipanel.convention

import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register

internal fun Project.registerAndroidPureJvmTest() {
    tasks.register<Test>("pureJvmTest") {
        group = "verification"
        description = "运行 debug 纯 JVM 测试"
        val debug = tasks.named<Test>("testDebugUnitTest").get()
        testClassesDirs = debug.testClassesDirs
        classpath = debug.classpath
        useJUnit()
    }
}
