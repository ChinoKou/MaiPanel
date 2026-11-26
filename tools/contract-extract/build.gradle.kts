import org.gradle.api.tasks.WriteProperties
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.tool")
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:liveinstance"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinpoet)
}

for (command in listOf("verifyCore", "replayCore", "acceptContract", "generateEndpoints")) {
    tasks.register<JavaExec>(command) {
        group = if (command in setOf("verifyCore", "replayCore")) "verification" else "build"
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("io.github.chinokou.maipanel.tools.contractextract.WorkflowKt")
        val root = rootProject.layout.projectDirectory.asFile.absolutePath
        val targets = providers.gradleProperty("coreVersions").orElse("")
        argumentProviders.add(CommandLineArgumentProvider { listOf(command, root, targets.get()) })
    }
}

val replayClasspath =
    tasks.register<WriteProperties>("prepareCoreReplay") {
        destinationFile.set(layout.buildDirectory.file("replay/classpaths.properties"))
    }
for ((module, suite) in mapOf(
    ":core:form" to "core.form.schema.SchemaGapTest",
    ":core:contract" to "core.contract.config.CapturedConfigTest",
    ":feature:apps:bot-settings" to "feature.apps.botsettings.domain.ConfigRepositoryTest",
    ":feature:apps:model-manager" to "feature.apps.modelmanager.domain.ModelConfigRepositoryTest",
)) {
    val tested = evaluationDependsOn(module)
    val tests = tested.tasks.named<Test>(if (module == ":core:contract") "test" else "pureJvmTest")
    replayClasspath.configure {
        val runtime = tests.get().classpath + tests.get().testClassesDirs + sourceSets.test.get().output
        dependsOn(runtime)
        property(
            "io.github.chinokou.maipanel.$suite",
            runtime.elements.map { entries ->
                entries.joinToString(File.pathSeparator) { it.asFile.absolutePath }
            },
        )
    }
}
for (command in listOf("verifyCore", "replayCore")) tasks.named(command) { dependsOn(replayClasspath) }
