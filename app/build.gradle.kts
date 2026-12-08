import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.FilterConfiguration
import io.github.chinokou.maipanel.convention.MAIPANEL_TARGET_ABIS
import io.github.chinokou.maipanel.convention.computeAppVersionCode
import io.github.chinokou.maipanel.convention.resolveAppVersionName
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.util.Properties
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("maipanel.android.application")
    id("maipanel.android.compose")
    alias(libs.plugins.aboutlibraries.android)
}

/**
 * 发布配置校验：R8 包范围、语言过滤、dex 与 jniLibs 压缩开关及混淆规则
 * （docs/ARCHITECTURE.md §13 的发布质量检查行）。
 *
 * 全部取值在配置阶段从构建 DSL 与变体读取后经 Property 传入：配置缓存开启时任务动作里读不到 DSL。
 * 校验失败时输出实际值，便于区分是配置被改回还是取值不符。
 */
abstract class VerifyReleaseConfig : DefaultTask() {
    /** release 的 R8 包范围；默认值 `**` 表示全量 R8。 */
    @get:Input
    abstract val packageScope: SetProperty<String>

    /** 资源语言过滤。 */
    @get:Input
    abstract val localeFilters: SetProperty<String>

    /** release 变体的旧式 dex 打包压缩开关。 */
    @get:Input
    abstract val releaseLegacyDexPackaging: Property<Boolean>

    /** release 变体的旧式 jniLibs 打包压缩开关。 */
    @get:Input
    abstract val releaseLegacyJniLibsPackaging: Property<Boolean>

    /** release 变体实际生效的混淆规则文件。 */
    @get:Input
    abstract val releaseProguardFiles: ListProperty<String>

    /** 项目自己的混淆规则文件的绝对路径。 */
    @get:Input
    abstract val projectRulesFile: Property<String>

    @TaskAction
    fun verify() {
        val problems: MutableList<String> = mutableListOf()
        // R8 包范围的默认值是 `**`，即全部包；设置成包名前缀列表会让其余代码不过 R8。
        val fullPackageScope: List<String> = listOf("**")
        val actualPackageScope: List<String> = packageScope.orNull.orEmpty().sorted()
        if (actualPackageScope != fullPackageScope) {
            problems += "optimization.packageScope 应为默认全量 $fullPackageScope，实际是 $actualPackageScope"
        }
        val actualLocaleFilters: List<String> = localeFilters.orNull.orEmpty().sorted()
        val requiredLocaleFilters: List<String> = listOf("en", "zh")
        val missingLocaleFilters: List<String> = requiredLocaleFilters.filterNot { filter -> filter in actualLocaleFilters }
        if (missingLocaleFilters.isNotEmpty()) {
            problems += "localeFilters 应包含 zh、en，缺少 $missingLocaleFilters，实际是 $actualLocaleFilters"
        }
        val foreignLocaleFilters: List<String> =
            actualLocaleFilters.filterNot { filter -> filter.substringBefore("-") in requiredLocaleFilters }
        if (foreignLocaleFilters.isNotEmpty()) {
            problems += "localeFilters 只允许中文与英文（含地区变体），实际多出 $foreignLocaleFilters"
        }
        val actualLegacyDex: Boolean = releaseLegacyDexPackaging.getOrElse(false)
        if (actualLegacyDex.not()) {
            problems += "release 变体的 dex.useLegacyPackaging 应为 true，实际是 $actualLegacyDex"
        }
        val actualLegacyJniLibs: Boolean = releaseLegacyJniLibsPackaging.getOrElse(false)
        if (actualLegacyJniLibs.not()) {
            problems += "release 变体的 jniLibs.useLegacyPackaging 应为 true，实际是 $actualLegacyJniLibs"
        }
        val rulesFile: File = File(projectRulesFile.get())
        val actualReleaseRules: List<String> = releaseProguardFiles.getOrElse(emptyList())
        if (actualReleaseRules.none { path -> File(path) == rulesFile }) {
            problems += "release 变体的 proguardFiles 应包含 $rulesFile，实际是 $actualReleaseRules"
        }
        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseConfig 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }
        logger.lifecycle(
            "verifyReleaseConfig 通过：packageScope=$actualPackageScope，" +
                "localeFilters=$actualLocaleFilters，dexLegacy=$actualLegacyDex，" +
                "jniLibsLegacy=$actualLegacyJniLibs，release 混淆规则=$actualReleaseRules",
        )
    }
}

/**
 * 按需将外部目录中的 `libeasytier_android_jni.so` 整理至构建目录作为变体 `jniLibs` 输入，
 * 避免在源码树提交或复制原生二进制，同时过滤构建产物目录内的多余中间库。
 */
abstract class StageEasytierJniLibs : DefaultTask() {
    /** 参与增量检查的原生库输入文件集合（仅含各目标 ABI 下的 `libeasytier_android_jni.so`）。 */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputNativeLibraries: ConfigurableFileCollection

    /** 期望支持的全部目标 ABI 列表。 */
    @get:Input
    abstract val targetAbis: ListProperty<String>

    /** 是否强制要求全部目标 ABI 均齐备（发布构建开启）。 */
    @get:Input
    abstract val requireAllAbis: Property<Boolean>

    /** 配置的外部原生库根目录描述，仅用于诊断提示。 */
    @get:Input
    abstract val configuredRootHint: Property<String>

    /** 整理后的变体 `jniLibs` 输出目录。 */
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun stage() {
        val outRoot: File = outputDir.get().asFile
        if (outRoot.exists()) {
            outRoot.deleteRecursively()
        }
        outRoot.mkdirs()

        val abis: List<String> = targetAbis.get()
        val foundByAbi: MutableMap<String, File> = linkedMapOf()
        inputNativeLibraries.files
            .filter { file -> file.isFile && file.name == SO_NAME }
            .forEach { file ->
                val abi: String? = file.parentFile?.name
                if (abi != null && abi in abis) {
                    foundByAbi[abi] = file
                }
            }

        val missingAbis: List<String> = abis.filterNot { abi -> abi in foundByAbi }
        if (requireAllAbis.getOrElse(false) && missingAbis.isNotEmpty()) {
            throw GradleException(
                "缺少 EasyTier JNI 原生库，缺失 ABI：$missingAbis；" +
                    "当前配置目录：${configuredRootHint.get().ifBlank { "未配置" }}。" +
                    "请通过 -Pmaipanel.easytierJniLibsDir、环境变量 MAIPANEL_EASYTIER_JNILIBS_DIR " +
                    "或 local.properties 的 maipanel.easytierJniLibsDir 提供全部目标 ABI 的 $SO_NAME。",
            )
        }

        foundByAbi.forEach { (abi, sourceFile) ->
            val abiDir = File(outRoot, abi)
            abiDir.mkdirs()
            sourceFile.copyTo(File(abiDir, SO_NAME), overwrite = true)
        }

        if (foundByAbi.isEmpty()) {
            logger.lifecycle("未注入 EasyTier JNI 原生库（当前目录：${configuredRootHint.get().ifBlank { "未配置" }}），仅影响远程隧道运行期能力。")
        } else {
            logger.lifecycle("已注入 EasyTier JNI 原生库 ABI：${foundByAbi.keys.sorted()}（缺失：$missingAbis）")
        }
    }

    companion object {
        const val SO_NAME: String = "libeasytier_android_jni.so"
    }
}

/**
 * 发布产物校验：release 多 ABI 与 universal APK 的体积、原生库匹配、资源表语言配置与生成的语言配置
 * （docs/ARCHITECTURE.md §13 的发布质量检查行）。
 */
abstract class VerifyReleaseArtifact : DefaultTask() {
    /** release 的 APK 目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val releaseApkDir: DirectoryProperty

    /** release 生成的语言配置目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val releaseLocaleConfigDir: DirectoryProperty

    /** 单 ABI release 包体积上限，单位字节。 */
    @get:Input
    abstract val releaseAbiSizeLimitBytes: Property<Long>

    /** universal release 包体积上限，单位字节。 */
    @get:Input
    abstract val releaseUniversalSizeLimitBytes: Property<Long>

    /** 期望校验的目标 ABI 列表。 */
    @get:Input
    abstract val targetAbis: ListProperty<String>

    /** SDK 的 aapt2 可执行文件，取自 AGP 的 SDK 组件；读取资源表的语言配置。 */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val aapt2: RegularFileProperty

    @TaskAction
    fun verify() {
        val problems: MutableList<String> = mutableListOf()
        val allowedLanguages: Set<String> = setOf("default", "en", "zh")
        val abis: List<String> = targetAbis.get()

        verifyVariantApks(
            apkDir = releaseApkDir.get().asFile,
            variantName = "release",
            abis = abis,
            abiSizeLimitBytes = releaseAbiSizeLimitBytes.get(),
            universalSizeLimitBytes = releaseUniversalSizeLimitBytes.get(),
            localeConfigDir = releaseLocaleConfigDir.get().asFile,
            allowedLanguages = allowedLanguages,
            problems = problems,
        )
        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseArtifact 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }
        logger.lifecycle("verifyReleaseArtifact 通过：release 全部 ABI 与 universal APK 的体积、原生库与语言配置符合目标")
    }

    private fun verifyVariantApks(
        apkDir: File,
        variantName: String,
        abis: List<String>,
        abiSizeLimitBytes: Long,
        universalSizeLimitBytes: Long,
        localeConfigDir: File,
        allowedLanguages: Set<String>,
        problems: MutableList<String>,
    ) {
        val candidates: List<File> =
            apkDir
                .listFiles()
                .orEmpty()
                .filter { file -> file.isFile && file.extension == "apk" }
                .sortedBy { file -> file.name }
        val expectedCount: Int = abis.size + 1
        if (candidates.size != expectedCount) {
            problems += "$variantName 变体应产出 $expectedCount 个 APK（${abis.size} 个 ABI + 1 个 universal），实际是 ${candidates.map(File::getName)}"
            return
        }
        val declaredLocales: List<String> = declaredLocales(localeConfigDir)
        logger.lifecycle("$variantName 的生成语言配置：$declaredLocales")
        val missingLanguages: List<String> =
            listOf("zh", "en").filterNot { language ->
                declaredLocales.any { locale -> locale == language || locale.startsWith("$language-") }
            }
        if (missingLanguages.isNotEmpty()) {
            problems += "$variantName 的生成语言配置缺少 $missingLanguages，实际是 $declaredLocales"
        }

        candidates.forEach { apk ->
            val matchedAbi: String? =
                abis.firstOrNull { abi ->
                    apk.name.contains("-$abi-") || apk.name.contains("-$abi.")
                }
            val isUniversal: Boolean = matchedAbi == null && apk.name.contains("-universal-")
            val limitBytes: Long = if (isUniversal) universalSizeLimitBytes else abiSizeLimitBytes
            verifySingleApk(
                apk = apk,
                expectedAbis = if (isUniversal) abis.toSet() else setOfNotNull(matchedAbi),
                sizeLimitBytes = limitBytes,
                allowedLanguages = allowedLanguages,
                problems = problems,
            )
        }
    }

    private fun verifySingleApk(
        apk: File,
        expectedAbis: Set<String>,
        sizeLimitBytes: Long,
        allowedLanguages: Set<String>,
        problems: MutableList<String>,
    ) {
        val sizeBytes: Long = apk.length()
        val sizeMiB: Double = sizeBytes / (1024.0 * 1024.0)
        val limitMiB: Double = sizeLimitBytes / (1024.0 * 1024.0)
        logger.lifecycle(
            "${apk.name}：$sizeBytes 字节（%.2f MiB），目标不高于 %.2f MiB".format(sizeMiB, limitMiB),
        )
        if (sizeBytes > sizeLimitBytes) {
            problems += "${apk.name} 体积 %.2f MiB 超过目标 %.2f MiB".format(sizeMiB, limitMiB)
        }
        val packagedAbis: Set<String> = packagedEasytierAbis(apk)
        if (packagedAbis != expectedAbis) {
            problems += "${apk.name} 内嵌 EasyTier 原生库 ABI 应为 ${expectedAbis.sorted()}，实际是 ${packagedAbis.sorted()}"
        }
        val languages: List<String> = resourceLanguages(apk).sorted()
        logger.lifecycle("${apk.name} 的资源表语言配置：$languages")
        val unexpected: List<String> = languages.filterNot { language -> language in allowedLanguages }
        if (unexpected.isNotEmpty()) {
            problems += "${apk.name} 的资源表出现预期之外的语言 $unexpected，实际是 $languages"
        }
    }

    private fun packagedEasytierAbis(apk: File): Set<String> =
        ZipFile(apk).use { zip ->
            zip
                .entries()
                .asSequence()
                .map { entry -> entry.name }
                .filter { name -> name.startsWith("lib/") && name.endsWith("/${StageEasytierJniLibs.SO_NAME}") }
                .map { name -> name.removePrefix("lib/").substringBefore('/') }
                .toSet()
        }

    /**
     * 用 SDK 的 aapt2 读取 APK 资源表的语言配置。
     *
     * `aapt2 dump badging` 的 `locales:` 行给出资源表里出现的 locale 列表，`--_--` 是默认配置；
     * 语言取每个 locale 的第一个分段，因此 `zh-CN`、`zh-TW` 都归到 `zh`。
     */
    private fun resourceLanguages(apk: File): Set<String> {
        val process: Process =
            ProcessBuilder(aapt2.get().asFile.absolutePath, "dump", "badging", apk.absolutePath)
                .redirectErrorStream(true)
                .start()
        val output: String = process.inputStream.bufferedReader().use { reader -> reader.readText() }
        val exitCode: Int = process.waitFor()
        if (exitCode != 0) {
            throw GradleException("aapt2 读取 ${apk.name} 失败（退出码 $exitCode）：\n$output")
        }
        val localesLine: String? = output.lineSequence().firstOrNull { line -> line.startsWith("locales:") }
        if (localesLine == null) {
            throw GradleException("${apk.name} 的 badging 输出没有 locales 行：\n$output")
        }
        return localesLine
            .removePrefix("locales:")
            .trim()
            .split(" ")
            .map { locale -> locale.trim('\'') }
            .filter { locale -> locale.isNotEmpty() }
            .map { locale -> if (locale == "--_--") "default" else locale.substringBefore("-") }
            .toSet()
    }

    /** 读取生成的语言配置；同名资源有多个版本目录时取并集。 */
    private fun declaredLocales(localeConfigDir: File): List<String> {
        val files: List<File> =
            localeConfigDir
                .walkTopDown()
                .filter { file -> file.isFile && file.extension == "xml" }
                .toList()
        if (files.isEmpty()) {
            throw GradleException("没有找到生成的语言配置：$localeConfigDir")
        }
        val factory: DocumentBuilderFactory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        val androidNamespace = "http://schemas.android.com/apk/res/android"
        return files
            .flatMap { file ->
                val document = factory.newDocumentBuilder().parse(file)
                val nodes = document.getElementsByTagName("locale")
                (0 until nodes.length).mapNotNull { index ->
                    nodes
                        .item(index)
                        .attributes
                        ?.getNamedItemNS(androidNamespace, "name")
                        ?.nodeValue
                }
            }.distinct()
            .sorted()
    }
}

val aboutLibrariesExportFile: Provider<RegularFile> =
    layout.buildDirectory.file("generated/aboutlibraries/export/aboutlibraries.json")

aboutLibraries {
    collect {
        configPath = file("config/aboutlibraries")
        includePlatform = false
    }
    export {
        outputFile = aboutLibrariesExportFile
    }
}

tasks.withType<Test>().configureEach {
    inputs.file(aboutLibrariesExportFile).withPropertyName("aboutLibrariesJson")
    systemProperty("maipanel.aboutLibrariesJson", aboutLibrariesExportFile.get().asFile.absolutePath)
    systemProperty("maipanel.rootDir", rootProject.layout.projectDirectory.asFile.absolutePath)
    dependsOn("exportLibraryDefinitionsDebug")
}

val localProperties = Properties()
val localPropertiesFile: File =
    rootProject.layout.projectDirectory
        .file("local.properties")
        .asFile
if (localPropertiesFile.isFile) {
    localPropertiesFile.inputStream().use(localProperties::load)
}

fun resolveExternalSetting(
    propertyKey: String,
    envKey: String,
): String? =
    providers
        .gradleProperty(propertyKey)
        .orNull
        ?.trim()
        ?.takeIf { value -> value.isNotEmpty() }
        ?: providers
            .environmentVariable(envKey)
            .orNull
            ?.trim()
            ?.takeIf { value -> value.isNotEmpty() }
        ?: localProperties
            .getProperty(propertyKey)
            ?.trim()
            ?.takeIf { value -> value.isNotEmpty() }

val easytierJniLibsDirPath: String? =
    resolveExternalSetting(
        propertyKey = "maipanel.easytierJniLibsDir",
        envKey = "MAIPANEL_EASYTIER_JNILIBS_DIR",
    )
val easytierJniLibsRoot: File? =
    easytierJniLibsDirPath?.let { raw ->
        val candidate = File(raw)
        if (candidate.isAbsolute) candidate else rootProject.file(raw)
    }
val requireAllAbisFlag: Boolean =
    providers
        .gradleProperty("maipanel.requireAllAbis")
        .orNull
        ?.equals("true", ignoreCase = true) == true
val resolvedAppVersionName: String = resolveAppVersionName()

android {
    namespace = "io.github.chinokou.maipanel"

    defaultConfig {
        applicationId = "io.github.chinokou.maipanel"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    splits {
        abi {
            isEnable = true
            reset()
            include(*MAIPANEL_TARGET_ABIS.toTypedArray())
            isUniversalApk = true
        }
    }

    // 签名材料优先从环境变量读取（CI 发布），其次从本机 local.properties 读取；四项齐备时 release 使用该签名。
    val releaseStoreFile: String? = resolveExternalSetting("maipanel.releaseStoreFile", "MAIPANEL_RELEASE_STORE_FILE")
    val releaseStorePassword: String? =
        resolveExternalSetting("maipanel.releaseStorePassword", "MAIPANEL_RELEASE_STORE_PASSWORD")
    val releaseKeyAlias: String? = resolveExternalSetting("maipanel.releaseKeyAlias", "MAIPANEL_RELEASE_KEY_ALIAS")
    val releaseKeyPassword: String? =
        resolveExternalSetting("maipanel.releaseKeyPassword", "MAIPANEL_RELEASE_KEY_PASSWORD")
    val missingSigningKeys: List<String> =
        buildList {
            if (releaseStoreFile == null) add("maipanel.releaseStoreFile")
            if (releaseStorePassword == null) add("maipanel.releaseStorePassword")
            if (releaseKeyAlias == null) add("maipanel.releaseKeyAlias")
            if (releaseKeyPassword == null) add("maipanel.releaseKeyPassword")
        }
    val releaseSigningComplete: Boolean = missingSigningKeys.isEmpty()
    if (releaseSigningComplete) {
        signingConfigs.create("release") {
            val rawStore = checkNotNull(releaseStoreFile)
            val resolvedStore = File(rawStore)
            storeFile = if (resolvedStore.isAbsolute) resolvedStore else rootProject.file(rawStore)
            storePassword = checkNotNull(releaseStorePassword)
            keyAlias = checkNotNull(releaseKeyAlias)
            keyPassword = checkNotNull(releaseKeyPassword)
        }
    } else {
        logger.lifecycle("release 未签名：缺少 ${missingSigningKeys.joinToString()}。")
    }

    buildTypes {
        release {
            optimization {
                // 全量 R8：不设置 packageScope，包范围限制会让应用代码与第三方库不过 R8。
                enable = true
            }
            proguardFiles("proguard-rules.pro")
            if (releaseSigningComplete) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    buildFeatures {
        // AppVersion 读取 BuildConfig.VERSION_NAME 与 VERSION_CODE（docs/ARCHITECTURE.md §5.1）。
        buildConfig = true
    }
    androidResources {
        // 语言列表由 values-* 目录生成；清单不手写 android:localeConfig（docs/ARCHITECTURE.md §12 第 2 条）。
        generateLocaleConfig = true
        // 语言过滤只保留中文与英文（docs/ARCHITECTURE.md §13）。localeFilters 按 locale 标签精确匹配，
        // `zh` 不覆盖 `zh-rCN` 等地区变体，中文的地区变体逐个列出。
        localeFilters += listOf("zh", "zh-rCN", "zh-rTW", "zh-rHK", "en")
    }
}

// 发布配置校验接入 check；产物校验要构建 APK，作为验收步骤单独执行（docs/ARCHITECTURE.md §13）。
val configuredReleaseLegacyDex: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
val configuredReleaseLegacyJniLibs: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
val configuredReleaseRules: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())
val packagedReleaseApkDir: DirectoryProperty = objects.directoryProperty()

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        // 面向 GitHub Releases 直接分发 APK：开启 dex 与 jniLibs 的 DEFLATE 压缩以显著缩小下载体积；
        // .so 自身在编译链接期仍强制保持 ELF 16KB LOAD 段对齐，确保 Android 15+ 16KB 设备正常装载。
        variant.packaging.dex.useLegacyPackaging
            .set(true)
        variant.packaging.jniLibs.useLegacyPackaging
            .set(true)
    }
    onVariants { variant ->
        val variantNameCap: String = variant.name.replaceFirstChar { character -> character.uppercase() }
        val stageJniTask =
            tasks.register<StageEasytierJniLibs>("stageEasytierJniLibs$variantNameCap") {
                group = "build"
                description = "整理 ${variant.name} 变体的 EasyTier JNI 原生库"
                targetAbis.set(MAIPANEL_TARGET_ABIS)
                requireAllAbis.set(requireAllAbisFlag && variant.buildType != "debug")
                configuredRootHint.set(easytierJniLibsDirPath.orEmpty())
                val rootDir: File? = easytierJniLibsRoot
                if (rootDir != null) {
                    MAIPANEL_TARGET_ABIS.forEach { abi ->
                        val soFile = File(File(rootDir, abi), StageEasytierJniLibs.SO_NAME)
                        if (soFile.isFile) {
                            inputNativeLibraries.from(soFile)
                        }
                    }
                }
                outputDir.set(layout.buildDirectory.dir("generated/easytierJniLibs/${variant.name}"))
            }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            stageJniTask,
            StageEasytierJniLibs::outputDir,
        )

        variant.outputs.forEach { output ->
            val abiFilter: String? =
                output.filters
                    .firstOrNull { filter -> filter.filterType == FilterConfiguration.FilterType.ABI }
                    ?.identifier
            output.versionCode.set(computeAppVersionCode(versionName = resolvedAppVersionName, abi = abiFilter))
        }

        val proguardFilePaths: Provider<List<String>> =
            variant.proguardFiles.map { files -> files.map { file -> file.asFile.absolutePath } }
        if (variant.buildType == "release") {
            configuredReleaseLegacyDex.set(variant.packaging.dex.useLegacyPackaging)
            configuredReleaseLegacyJniLibs.set(variant.packaging.jniLibs.useLegacyPackaging)
            configuredReleaseRules.set(proguardFilePaths)
            packagedReleaseApkDir.set(variant.artifacts.get(SingleArtifact.APK))
        }
    }
}

val aapt2Executable: Provider<RegularFile> = androidComponents.sdkComponents.aapt2.flatMap { aapt2 -> aapt2.executable }

val verifyReleaseConfig =
    tasks.register<VerifyReleaseConfig>("verifyReleaseConfig") {
        group = "verification"
        description = "校验 release 变体的全量 R8、语言过滤、压缩打包与混淆规则"
        packageScope.set(
            android.buildTypes
                .getByName("release")
                .optimization.packageScope
                .orElse(emptySet<String>()),
        )
        localeFilters.set(android.androidResources.localeFilters)
        releaseLegacyDexPackaging.set(configuredReleaseLegacyDex)
        releaseLegacyJniLibsPackaging.set(configuredReleaseLegacyJniLibs)
        releaseProguardFiles.set(configuredReleaseRules)
        projectRulesFile.set(
            layout.projectDirectory
                .file("proguard-rules.pro")
                .asFile.absolutePath,
        )
    }

tasks.register<VerifyReleaseArtifact>("verifyReleaseArtifact") {
    group = "verification"
    description = "校验 release 多 ABI 及 universal APK 体积、原生库与语言配置"
    dependsOn("packageRelease")
    releaseApkDir.set(packagedReleaseApkDir)
    releaseLocaleConfigDir.set(layout.buildDirectory.dir("generated/res/localeConfig/release"))
    releaseAbiSizeLimitBytes.set((16.0 * 1024 * 1024).toLong())
    releaseUniversalSizeLimitBytes.set((52.0 * 1024 * 1024).toLong())
    targetAbis.set(MAIPANEL_TARGET_ABIS)
    aapt2.set(aapt2Executable)
}

tasks.named("check") {
    dependsOn(verifyReleaseConfig)
}

dependencies {
    // :app 依赖 :core:testing 以外的全部 core 模块与全部 feature 模块（docs/ARCHITECTURE.md §5.2）。
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:session"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:form"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:apps:bot-settings"))
    implementation(project(":feature:apps:chat"))
    implementation(project(":feature:apps:learning"))
    implementation(project(":feature:apps:logs"))
    implementation(project(":feature:apps:memory"))
    implementation(project(":feature:apps:model-manager"))
    implementation(project(":feature:apps:reasoning"))
    implementation(project(":feature:panel:connection"))
    implementation(project(":feature:panel:home"))
    implementation(project(":feature:panel:settings"))

    // 平台与界面能力；Compose 基础依赖由 maipanel.android.compose 提供。
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.okhttp)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
}
