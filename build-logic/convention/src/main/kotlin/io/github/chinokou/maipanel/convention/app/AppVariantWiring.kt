package io.github.chinokou.maipanel.convention.app

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.FilterConfiguration
import io.github.chinokou.maipanel.convention.AppVersionSpec
import io.github.chinokou.maipanel.convention.MAIPANEL_TARGET_ABIS
import io.github.chinokou.maipanel.convention.app.tasks.AssembleReleaseDistTask
import io.github.chinokou.maipanel.convention.app.tasks.StageEasytierJniLibsTask
import io.github.chinokou.maipanel.convention.app.tasks.StageReleaseDistTask
import io.github.chinokou.maipanel.convention.app.tasks.VariantConfigSnapshot
import io.github.chinokou.maipanel.convention.app.tasks.VerifyAppBuildConfigTask
import io.github.chinokou.maipanel.convention.app.tasks.VerifyReleaseArtifactTask
import io.github.chinokou.maipanel.convention.booleanGradleProperty
import io.github.chinokou.maipanel.convention.externalSetting
import io.github.chinokou.maipanel.convention.resolvePathFromRoot
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider
import java.io.File

private const val RELEASE_MANIFEST_TOOL_CONFIGURATION: String = "releaseManifestTool"
private const val BYTES_PER_MIB: Double = 1024.0 * 1024.0

/**
 * 统一接线 `:app` 的变体打包属性、原生库整理、配置校验、发布产物校验与发布分发流水线。
 *
 * 所有变体共用的能力（压缩打包、JNI 整理、多 ABI `versionCode`、配置快照登记）在单一 `onVariants` 公共路径中完成；
 * 仅针对 release 产物的校验与分发归集经 `selector().withBuildType("release")` 单独绑定。
 */
internal fun Project.configureAppVariantsAndDistribution(
    appExt: MaiPanelAppExtension,
    versionSpec: AppVersionSpec,
) {
    val androidComponents: ApplicationAndroidComponentsExtension =
        extensions.getByType<ApplicationAndroidComponentsExtension>()
    val androidExtension: ApplicationExtension = extensions.getByType<ApplicationExtension>()

    androidComponents.finalizeDsl { extension ->
        configureReleaseSigning(extension)
    }

    val easytierDirSetting: Provider<String> =
        externalSetting(
            propertyKey = "maipanel.easytierJniLibsDir",
            envKey = "MAIPANEL_EASYTIER_JNILIBS_DIR",
        )
    val requireAllAbisFlag: Provider<Boolean> = booleanGradleProperty("maipanel.requireAllAbis")

    val variantSnapshots: MapProperty<String, VariantConfigSnapshot> =
        objects.mapProperty(String::class.java, VariantConfigSnapshot::class.java)

    val aapt2Executable: Provider<RegularFile> =
        androidComponents.sdkComponents.aapt2.flatMap { aapt2 -> aapt2.executable }

    val verifyReleaseConfig: TaskProvider<VerifyAppBuildConfigTask> =
        registerVerifyConfigTask(
            appExt = appExt,
            variantSnapshots = variantSnapshots,
        )
    val verifyReleaseArtifact: TaskProvider<VerifyReleaseArtifactTask> =
        registerVerifyArtifactTask(
            appExt = appExt,
            versionSpec = versionSpec,
            aapt2Executable = aapt2Executable,
        )
    val stageReleaseDist: TaskProvider<StageReleaseDistTask> =
        registerStageReleaseDistTask(
            versionSpec = versionSpec,
            verifyReleaseConfig = verifyReleaseConfig,
            verifyReleaseArtifact = verifyReleaseArtifact,
        )
    registerAssembleReleaseDistTask(
        appExt = appExt,
        versionSpec = versionSpec,
        stageReleaseDist = stageReleaseDist,
    )

    // 公共变体路径：全部变体一致执行压缩打包、JNI 整理、分包 versionCode 计算与配置快照登记。
    androidComponents.onVariants { variant ->
        variant.packaging.dex.useLegacyPackaging
            .set(true)
        variant.packaging.jniLibs.useLegacyPackaging
            .set(true)

        val buildTypeName: String = checkNotNull(variant.buildType) { "变体 ${variant.name} 缺少 buildType" }
        val isNonDebugBuildType: Boolean = buildTypeName != "debug"
        val variantNameCap: String = variant.name.capitalizeFirst()
        val stageJniTask: TaskProvider<StageEasytierJniLibsTask> =
            tasks.register<StageEasytierJniLibsTask>("stageEasytierJniLibs$variantNameCap") {
                group = "build"
                description = "整理 ${variant.name} 变体的 EasyTier JNI 原生库"
                targetAbis.set(MAIPANEL_TARGET_ABIS)
                requireAllAbis.set(requireAllAbisFlag.map { required -> required && isNonDebugBuildType })
                configuredRootHint.set(easytierDirSetting.orElse(""))
                val configuredDirPath: String? = easytierDirSetting.orNull
                if (configuredDirPath != null) {
                    val rootDir: File = resolvePathFromRoot(configuredDirPath)
                    inputNativeLibraries.from(
                        fileTree(rootDir) {
                            include("*/${StageEasytierJniLibsTask.SO_NAME}")
                        },
                    )
                }
                outputDir.set(layout.buildDirectory.dir("generated/easytierJniLibs/${variant.name}"))
            }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            stageJniTask,
            StageEasytierJniLibsTask::outputDir,
        )

        variant.outputs.forEach { output ->
            val abiFilter: String? =
                output.filters
                    .firstOrNull { filter -> filter.filterType == FilterConfiguration.FilterType.ABI }
                    ?.identifier
            output.versionCode.set(versionSpec.versionCodeFor(abiFilter))
        }

        val buildTypeDsl = androidExtension.buildTypes.getByName(buildTypeName)
        val optimizationEnabled: Boolean = buildTypeDsl.optimization.enable
        val packageScopeProvider: Provider<Set<String>> =
            buildTypeDsl.optimization.packageScope.orElse(emptySet<String>())
        val minifyEnabled: Boolean = variant.isMinifyEnabled
        val generateLocaleConfig: Boolean = variant.androidResources.generateLocaleConfig
        val localeFiltersProvider: Provider<Set<String>> = variant.androidResources.localeFilters
        val legacyDexProvider: Provider<Boolean> = variant.packaging.dex.useLegacyPackaging
        val legacyJniLibsProvider: Provider<Boolean> = variant.packaging.jniLibs.useLegacyPackaging
        val proguardFilesProvider: Provider<List<String>> =
            variant.proguardFiles.map { files -> files.map { file -> file.asFile.absolutePath } }

        variantSnapshots.put(
            variant.name,
            providers.provider {
                VariantConfigSnapshot(
                    buildType = buildTypeName,
                    optimizationEnabled = optimizationEnabled,
                    minifyEnabled = minifyEnabled,
                    packageScope = packageScopeProvider.get().sorted(),
                    generateLocaleConfig = generateLocaleConfig,
                    localeFilters = localeFiltersProvider.get().sorted(),
                    legacyDexPackaging = legacyDexProvider.getOrElse(false),
                    legacyJniLibsPackaging = legacyJniLibsProvider.getOrElse(false),
                    proguardFiles = proguardFilesProvider.getOrElse(emptyList()),
                )
            },
        )
    }

    // release 专用路径：将 release 变体产物接入发布产物校验与分发归集任务。
    androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
        val variantNameCap: String = variant.name.capitalizeFirst()
        val releaseApkDir = variant.artifacts.get(SingleArtifact.APK)
        val builtArtifactsLoader = variant.artifacts.getBuiltArtifactsLoader()
        val releaseStageJniTask: TaskProvider<StageEasytierJniLibsTask> =
            tasks.named<StageEasytierJniLibsTask>("stageEasytierJniLibs$variantNameCap")

        verifyReleaseArtifact.configure {
            this.releaseApkDir.set(releaseApkDir)
            this.builtArtifactsLoader.set(builtArtifactsLoader)
            releaseLocaleConfigDir.set(layout.buildDirectory.dir("generated/res/localeConfig/${variant.name}"))
            dependsOn("generate${variantNameCap}LocaleConfig")
        }
        stageReleaseDist.configure {
            this.releaseApkDir.set(releaseApkDir)
            this.builtArtifactsLoader.set(builtArtifactsLoader)
            stagedEasytierDir.set(releaseStageJniTask.flatMap { task -> task.outputDir })
        }
    }

    tasks.named("check") {
        dependsOn(verifyReleaseConfig)
    }
}

private fun Project.registerVerifyConfigTask(
    appExt: MaiPanelAppExtension,
    variantSnapshots: MapProperty<String, VariantConfigSnapshot>,
): TaskProvider<VerifyAppBuildConfigTask> {
    val projectDirFile: File = layout.projectDirectory.asFile
    return tasks.register<VerifyAppBuildConfigTask>("verifyReleaseConfig") {
        group = "verification"
        description = "校验全部构建变体的全量 R8、语言配置、压缩打包与混淆规则"
        this.variantSnapshots.set(variantSnapshots)
        expectedVariants.set(appExt.expectedVariants)
        allowedLocaleLanguages.set(appExt.allowedLocaleLanguages)
        requiredProguardFiles.set(
            appExt.commonProguardFile.map { file -> listOf(file.asFile.absolutePath) },
        )
        extraProguardFilesByBuildType.set(
            appExt.extraProguardFilesByBuildType.map { mapping ->
                mapping.mapValues { (_, relativePaths) ->
                    relativePaths.map { path ->
                        val file = File(path)
                        if (file.isAbsolute) {
                            file.absolutePath
                        } else {
                            File(projectDirFile, path).absolutePath
                        }
                    }
                }
            },
        )
    }
}

private fun Project.registerVerifyArtifactTask(
    appExt: MaiPanelAppExtension,
    versionSpec: AppVersionSpec,
    aapt2Executable: Provider<RegularFile>,
): TaskProvider<VerifyReleaseArtifactTask> =
    tasks.register<VerifyReleaseArtifactTask>("verifyReleaseArtifact") {
        group = "verification"
        description = "校验 release 多 ABI 及 universal APK 的版本码、体积、原生库与语言配置"
        releaseAbiSizeLimitBytes.set(appExt.releaseAbiSizeLimitMiB.map { mib -> (mib * BYTES_PER_MIB).toLong() })
        releaseUniversalSizeLimitBytes.set(
            appExt.releaseUniversalSizeLimitMiB.map { mib -> (mib * BYTES_PER_MIB).toLong() },
        )
        targetAbis.set(MAIPANEL_TARGET_ABIS)
        allowedLocaleLanguages.set(appExt.allowedLocaleLanguages)
        appVersionName.set(versionSpec.versionName)
        nightlySequence.set(versionSpec.nightlySequence)
        aapt2.set(aapt2Executable)
    }

private fun Project.registerStageReleaseDistTask(
    versionSpec: AppVersionSpec,
    verifyReleaseConfig: TaskProvider<VerifyAppBuildConfigTask>,
    verifyReleaseArtifact: TaskProvider<VerifyReleaseArtifactTask>,
): TaskProvider<StageReleaseDistTask> {
    val releaseChannel: Provider<String> =
        providers
            .gradleProperty("maipanel.releaseChannel")
            .map(String::trim)
            .orElse("stable")
    val releaseTagName: Provider<String> =
        providers
            .gradleProperty("maipanel.releaseTagName")
            .map(String::trim)
            .orElse("v${versionSpec.versionName}")

    return tasks.register<StageReleaseDistTask>("stageReleaseDist") {
        group = "distribution"
        description = "在校验通过后归集 release APK 与原生库校验和至构建中间目录"
        dependsOn(verifyReleaseConfig, verifyReleaseArtifact)
        targetAbis.set(MAIPANEL_TARGET_ABIS)
        apkFilePrefix.set(
            releaseChannel.zip(releaseTagName) { channel, tag ->
                if (channel.equals("nightly", ignoreCase = true)) {
                    "MaiPanel-${versionSpec.versionName}"
                } else {
                    "MaiPanel-$tag"
                }
            },
        )
        outputDir.set(layout.buildDirectory.dir("intermediates/release-dist-staged"))
    }
}

private fun Project.registerAssembleReleaseDistTask(
    appExt: MaiPanelAppExtension,
    versionSpec: AppVersionSpec,
    stageReleaseDist: TaskProvider<StageReleaseDistTask>,
): TaskProvider<AssembleReleaseDistTask> {
    val releaseManifestTool: Configuration =
        configurations.maybeCreate(RELEASE_MANIFEST_TOOL_CONFIGURATION).apply {
            isCanBeConsumed = false
            isCanBeResolved = true
        }
    return tasks.register<AssembleReleaseDistTask>("assembleReleaseDist") {
        group = "distribution"
        description = "校验发布配置与产物、归集 APK 与校验和，并生成 release-manifest.json"
        stagedDistDir.set(stageReleaseDist.flatMap { task -> task.outputDir })
        manifestToolClasspath.from(releaseManifestTool)
        releaseChannel.set(
            providers
                .gradleProperty("maipanel.releaseChannel")
                .map(String::trim)
                .orElse("stable"),
        )
        appVersionName.set(versionSpec.versionName)
        baseVersionCode.set(versionSpec.baseVersionCode)
        releaseTagName.set(
            providers
                .gradleProperty("maipanel.releaseTagName")
                .map(String::trim)
                .orElse("v${versionSpec.versionName}"),
        )
        releaseRepository.set(
            providers
                .gradleProperty("maipanel.releaseRepository")
                .map(String::trim)
                .orElse("ChinoKou/MaiPanel"),
        )
        releaseCommitSha.set(
            providers
                .gradleProperty("maipanel.releaseCommitSha")
                .map(String::trim)
                .orElse(""),
        )
        outputDir.set(appExt.releaseDistDir)
    }
}

/**
 * 将 AboutLibraries 导出文件与仓库根目录以配置缓存安全的方式注入 `:app` 的单元测试 JVM 参数。
 */
public fun Project.wireAboutLibrariesForTests(
    aboutLibrariesExportFile: Provider<RegularFile>,
    exportTaskName: String = "exportLibraryDefinitionsDebug",
) {
    val rootDirPath: String = rootProject.layout.projectDirectory.asFile.absolutePath
    tasks.withType(Test::class.java).configureEach {
        dependsOn(exportTaskName)
        jvmArgumentProviders.add(
            AboutLibrariesTestArgumentProvider(
                aboutLibrariesJsonFile = aboutLibrariesExportFile,
                rootDirPath = rootDirPath,
            ),
        )
    }
}

private class AboutLibrariesTestArgumentProvider(
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val aboutLibrariesJsonFile: Provider<RegularFile>,
    private val rootDirPath: String,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        listOf(
            "-Dmaipanel.aboutLibrariesJson=${aboutLibrariesJsonFile.get().asFile.absolutePath}",
            "-Dmaipanel.rootDir=$rootDirPath",
        )
}

private fun String.capitalizeFirst(): String = replaceFirstChar { character -> character.uppercase() }
