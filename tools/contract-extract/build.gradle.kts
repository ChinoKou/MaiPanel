import org.gradle.api.tasks.WriteProperties
import org.gradle.api.tasks.testing.Test
import org.gradle.process.CommandLineArgumentProvider

plugins {
    id("maipanel.jvm.tool")
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:network"))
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

val replaySuites: List<Pair<String, String>> =
    listOf(
        ":core:contract" to "core.contract.auth.CapturedAuthTest",
        ":core:contract" to "core.contract.config.CapturedConfigTest",
        ":core:contract" to "core.contract.models.CapturedModelsTest",
        ":core:contract" to "core.contract.system.CapturedSystemTest",
        ":core:contract" to "core.contract.statistics.CapturedStatisticsTest",
        ":core:contract" to "core.contract.realtime.CapturedRealtimeTest",
        ":core:contract" to "core.contract.chat.CapturedChatTest",
        ":core:contract" to "core.contract.avatarEmoji.CapturedAvatarEmojiTest",
        ":core:contract" to "core.contract.corpus.CapturedCorpusTest",
        ":core:contract" to "core.contract.memory.CapturedMemoryTest",
        ":core:contract" to "core.contract.files.CapturedFilesTest",
        ":core:contract" to "core.contract.reasoning.CapturedReasoningTest",
        ":core:network" to "core.network.realtime.RealtimeDomainDecodersTest",
        ":core:form" to "core.form.schema.SchemaGapTest",
        ":feature:panel:connection" to "feature.panel.connection.domain.ConnectionTesterTest",
        ":feature:panel:home" to "feature.panel.home.domain.HomeRuntimeRepositoryTest",
        ":feature:panel:home" to "feature.panel.home.domain.statistics.StatisticsRepositoryTest",
        ":feature:panel:home" to "feature.panel.home.domain.storage.SystemStorageRepositoryTest",
        ":feature:panel:home" to "feature.panel.home.ui.home.HomeViewModelTest",
        ":feature:apps:bot-settings" to "feature.apps.botsettings.domain.ConfigRepositoryTest",
        ":feature:apps:model-manager" to "feature.apps.modelmanager.domain.ModelConfigRepositoryTest",
        ":feature:apps:logs" to "feature.apps.logs.domain.LogsCollectorTest",
        ":feature:apps:reasoning" to "feature.apps.reasoning.domain.ReasoningSchemaParserTest",
        ":feature:apps:reasoning" to "feature.apps.reasoning.ui.ReasoningViewModelTest",
        ":feature:apps:chat" to "feature.apps.chat.domain.ChatCollectorTest",
        ":feature:apps:chat" to "feature.apps.chat.domain.ChatObserveCollectorTest",
        ":feature:apps:chat" to "feature.apps.chat.ui.ChatRepositoryAndViewModelTest",
        ":feature:apps:learning" to "feature.apps.learning.domain.ExpressionRepositoryTest",
        ":feature:apps:learning" to "feature.apps.learning.domain.JargonRepositoryTest",
        ":feature:apps:learning" to "feature.apps.learning.domain.EmojiRepositoryTest",
        ":feature:apps:memory" to "feature.apps.memory.domain.MemoryRecordsRepositoryTest",
        ":feature:apps:memory" to "feature.apps.memory.domain.MemoryProfilesRepositoryTest",
        ":feature:apps:memory" to "feature.apps.memory.domain.MemoryExploreRepositoryTest",
        ":feature:apps:memory" to "feature.apps.memory.domain.MemoryRuntimeRepositoryTest",
    )

val replayClasspath =
    tasks.register<WriteProperties>("prepareCoreReplay") {
        notCompatibleWithConfigurationCache("按跨模块测试运行时类路径动态生成回放清单")
        destinationFile.set(layout.buildDirectory.file("replay/classpaths.properties"))
    }
for ((module, suite) in replaySuites) {
    val tested = evaluationDependsOn(module)
    val tests = (tested.tasks.findByName("pureJvmTest") as? Test) ?: tested.tasks.named<Test>("test").get()
    replayClasspath.configure {
        val runtime = tests.classpath + tests.testClassesDirs + sourceSets.test.get().output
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
