package io.github.chinokou.maipanel.convention

import io.github.classgraph.AnnotationClassRef
import io.github.classgraph.ClassGraph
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
        doFirst {
            val roots = testClassesDirs.files.filter { directory -> directory.exists() }
            if (roots.isNotEmpty()) {
                val graph =
                    ClassGraph()
                        .enableClasspathEntries(roots)
                        .enableClassInfo()
                        .enableAnnotationInfo()
                        .ignoreClassVisibility()
                graph.scan().use { scan ->
                    val annotation = "org.junit.runner.RunWith"
                    scan.getClassesWithAnnotation(annotation).forEach { type ->
                        val declared = type.directAnnotationInfo.get(annotation) ?: return@forEach
                        val runner = declared.declaredParameterValues.getValue("value") as AnnotationClassRef
                        if (runner.name == "androidx.test.ext.junit.runners.AndroidJUnit4" || runner.name.startsWith("org.robolectric.")) {
                            filter.excludeTestsMatching(type.name)
                            type.allSubclasses.forEach { child -> filter.excludeTestsMatching(child.name) }
                        }
                    }
                }
            }
        }
    }
}
