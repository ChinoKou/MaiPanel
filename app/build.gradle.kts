import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Attribute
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
import java.security.MessageDigest
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("maipanel.android.application")
    id("maipanel.android.compose")
    // 外壳测试的目的地需要 @Serializable（NavKey 由 rememberNavBackStack 保存）。
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 生成运行时依赖清单（docs/ARCHITECTURE.md §11.5）。
 *
 * 清单每行一个构件，只写 `group:name`、不写版本号；输出目录接入 AGP 的 generated assets，页面从合并后
 * 的 assets 读取，许可映射在 `feature:settings` 的 `LicenseCatalog`。
 */
abstract class GenerateRuntimeLibraries : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val classpath: ConfigurableFileCollection

    @get:Input
    abstract val libraries: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDir.get().asFile.resolve("licenses")
        directory.mkdirs()
        directory.resolve("runtime-libraries.txt").writeText(
            libraries.get().joinToString(separator = "\n", postfix = "\n"),
        )
    }
}

/**
 * 发布配置校验：R8 包范围、语言过滤、share 与 diagnostic 变体、混淆规则与测量依赖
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

    /** share 构建变体是否存在。 */
    @get:Input
    abstract val shareVariantPresent: Property<Boolean>

    /** share 构建类型的变体回退列表。 */
    @get:Input
    abstract val shareMatchingFallbacks: ListProperty<String>

    /** share 变体的旧式 dex 打包开关。 */
    @get:Input
    abstract val shareLegacyDexPackaging: Property<Boolean>

    /** release 变体实际生效的混淆规则文件。 */
    @get:Input
    abstract val releaseProguardFiles: ListProperty<String>

    /** share 变体实际生效的混淆规则文件。 */
    @get:Input
    abstract val shareProguardFiles: ListProperty<String>

    @get:Input
    abstract val diagnosticVariantPresent: Property<Boolean>

    @get:Input
    abstract val diagnosticDebuggable: Property<Boolean>

    @get:Input
    abstract val diagnosticOptimization: Property<Boolean>

    @get:Input
    abstract val diagnosticMatchingFallbacks: ListProperty<String>

    @get:Input
    abstract val diagnosticSigningConfig: Property<String>

    @get:Input
    abstract val diagnosticProguardFiles: ListProperty<String>

    @get:Input
    abstract val diagnosticLibraries: ListProperty<String>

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
        if (shareVariantPresent.getOrElse(false).not()) {
            problems += "share 构建变体不存在"
        }
        val actualFallbacks: List<String> = shareMatchingFallbacks.getOrElse(emptyList())
        if ("release" !in actualFallbacks) {
            problems += "share 的 matchingFallbacks 应包含 release，实际是 $actualFallbacks"
        }
        val actualLegacyDex: Boolean = shareLegacyDexPackaging.getOrElse(false)
        if (actualLegacyDex.not()) {
            problems += "share 变体的 useLegacyPackaging 应为 true，实际是 $actualLegacyDex"
        }
        val rulesFile: File = File(projectRulesFile.get())
        val actualReleaseRules: List<String> = releaseProguardFiles.getOrElse(emptyList())
        if (actualReleaseRules.none { path -> File(path) == rulesFile }) {
            problems += "release 变体的 proguardFiles 应包含 $rulesFile，实际是 $actualReleaseRules"
        }
        val actualShareRules: List<String> = shareProguardFiles.getOrElse(emptyList())
        if (actualShareRules.none { path -> File(path) == rulesFile }) {
            problems += "share 变体的 proguardFiles 应包含 $rulesFile，实际是 $actualShareRules"
        }
        if (!diagnosticVariantPresent.getOrElse(false)) {
            problems += "diagnostic 构建变体不存在"
        }
        if (diagnosticDebuggable.getOrElse(true)) {
            problems += "diagnostic 必须是非调试构建"
        }
        if (!diagnosticOptimization.getOrElse(false)) {
            problems += "diagnostic 必须开启 R8"
        }
        if ("release" !in diagnosticMatchingFallbacks.getOrElse(emptyList())) {
            problems += "diagnostic 的 matchingFallbacks 必须包含 release"
        }
        if (diagnosticSigningConfig.getOrElse("") != "debug") {
            problems += "diagnostic 必须使用 debug 签名"
        }
        val actualDiagnosticRules: List<String> = diagnosticProguardFiles.getOrElse(emptyList())
        if (actualDiagnosticRules.none { path -> File(path) == rulesFile }) {
            problems += "diagnostic 的 proguardFiles 应包含 $rulesFile，实际是 $actualDiagnosticRules"
        }
        val forbiddenLibraries: List<String> =
            diagnosticLibraries.getOrElse(emptyList()).filter { library ->
                library.startsWith("junit:") ||
                    library.startsWith("org.junit") ||
                    library.startsWith("org.robolectric:") ||
                    library.startsWith("androidx.test:") ||
                    library.startsWith("androidx.test.") ||
                    library.contains("mockwebserver") ||
                    library.contains("kotlinx-coroutines-test")
            }
        if (forbiddenLibraries.isNotEmpty()) {
            problems += "diagnostic 包含测试运行库：$forbiddenLibraries"
        }
        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseConfig 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }
        logger.lifecycle(
            "verifyReleaseConfig 通过：packageScope=$actualPackageScope，" +
                "localeFilters=$actualLocaleFilters，share 变体存在，matchingFallbacks=$actualFallbacks，" +
                "useLegacyPackaging=$actualLegacyDex，release 混淆规则=$actualReleaseRules，share 混淆规则=$actualShareRules，" +
                "diagnostic 非调试、R8、回退、签名、混淆规则与依赖检查通过",
        )
    }
}

/**
 * 发布产物校验：release 与 share 的 APK 体积、资源表语言配置与生成的语言配置
 * （docs/ARCHITECTURE.md §13 的发布质量检查行）。
 *
 * 体积目标只用于发现整体回退，语言过滤的正确性由资源表检查保证。
 */
abstract class VerifyReleaseArtifact : DefaultTask() {
    /** release 的 APK 目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val releaseApkDir: DirectoryProperty

    /** share 的 APK 目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val shareApkDir: DirectoryProperty

    /** release 生成的语言配置目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val releaseLocaleConfigDir: DirectoryProperty

    /** share 生成的语言配置目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val shareLocaleConfigDir: DirectoryProperty

    /** release 的体积上限，单位字节。 */
    @get:Input
    abstract val releaseSizeLimitBytes: Property<Long>

    /** share 的体积上限，单位字节。 */
    @get:Input
    abstract val shareSizeLimitBytes: Property<Long>

    /** SDK 的 aapt2 可执行文件，取自 AGP 的 SDK 组件；读取资源表的语言配置。 */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val aapt2: RegularFileProperty

    @TaskAction
    fun verify() {
        val problems: MutableList<String> = mutableListOf()
        val releaseApk: File = singleApk(releaseApkDir.get().asFile, "release")
        val shareApk: File = singleApk(shareApkDir.get().asFile, "share")
        val allowedLanguages: Set<String> = setOf("default", "en", "zh")
        verifyApk(releaseApk, releaseSizeLimitBytes.get(), releaseLocaleConfigDir.get().asFile, allowedLanguages, problems)
        verifyApk(shareApk, shareSizeLimitBytes.get(), shareLocaleConfigDir.get().asFile, allowedLanguages, problems)
        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseArtifact 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }
        logger.lifecycle("verifyReleaseArtifact 通过：两个变体的体积与语言配置符合目标")
    }

    private fun verifyApk(
        apk: File,
        sizeLimitBytes: Long,
        localeConfigDir: File,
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
        val languages: List<String> = resourceLanguages(apk).sorted()
        logger.lifecycle("${apk.name} 的资源表语言配置：$languages")
        val unexpected: List<String> = languages.filterNot { language -> language in allowedLanguages }
        if (unexpected.isNotEmpty()) {
            problems += "${apk.name} 的资源表出现预期之外的语言 $unexpected，实际是 $languages"
        }
        val declaredLocales: List<String> = declaredLocales(localeConfigDir)
        logger.lifecycle("${apk.name} 的生成语言配置：$declaredLocales")
        val missingLanguages: List<String> =
            listOf("zh", "en").filterNot { language ->
                declaredLocales.any { locale -> locale == language || locale.startsWith("$language-") }
            }
        if (missingLanguages.isNotEmpty()) {
            problems += "${apk.name} 的生成语言配置缺少 $missingLanguages，实际是 $declaredLocales"
        }
    }

    private fun singleApk(
        apkDir: File,
        variantName: String,
    ): File {
        val candidates: List<File> = apkDir.listFiles().orEmpty().filter { file -> file.isFile && file.extension == "apk" }
        if (candidates.size != 1) {
            throw GradleException("$variantName 变体应恰好有一个 APK，实际是 $candidates")
        }
        return candidates.single()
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

val configuredDiagnosticLibraries: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())

// 运行时类路径的构件清单任务（docs/ARCHITECTURE.md §11.5）：
// 清单只列外部构件，项目模块不进入；每个变体生成到构建目录，经 AGP 的 generated assets 进入打包，
// 源码树保持干净。
androidComponents {
    onVariants { variant ->
        val runtimeConfiguration = configurations.getByName("${variant.name}RuntimeClasspath")
        val classesView =
            runtimeConfiguration.incoming.artifactView {
                attributes {
                    attribute(Attribute.of("artifactType", String::class.java), "android-classes-jar")
                }
            }
        val libraryModules =
            classesView.artifacts.resolvedArtifacts.map { artifacts ->
                artifacts
                    .mapNotNull { artifact ->
                        (artifact.id.componentIdentifier as? ModuleComponentIdentifier)?.let { id ->
                            "${id.group}:${id.module}"
                        }
                    }.distinct()
                    .sorted()
            }
        val variantName: String = variant.name.replaceFirstChar { character -> character.uppercase() }
        if (variant.buildType == "diagnostic") {
            configuredDiagnosticLibraries.set(libraryModules)
        }
        val generateRuntimeLibraries =
            tasks.register<GenerateRuntimeLibraries>("generateRuntimeLibraries$variantName") {
                group = "build"
                description = "生成 ${variant.name} 的运行时依赖清单并作为 assets 打包"
                classpath.from(classesView.artifacts.artifactFiles)
                libraries.set(libraryModules)
                outputDir.set(layout.buildDirectory.dir("generated/runtimeLibraries/${variant.name}/assets"))
            }
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateRuntimeLibraries,
            GenerateRuntimeLibraries::outputDir,
        )
    }
}

tasks.withType<Test>().configureEach {
    // 许可测试读取 debug 生成任务的输出：清单变化时重新执行测试（docs/ARCHITECTURE.md §11.5）。
    val runtimeLibraries =
        layout.buildDirectory.file("generated/runtimeLibraries/debug/assets/licenses/runtime-libraries.txt")
    inputs.file(runtimeLibraries).withPropertyName("runtimeLibraries")
    systemProperty("maipanel.runtimeLibraries", runtimeLibraries.get().asFile.absolutePath)
    systemProperty("maipanel.rootDir", rootProject.layout.projectDirectory.asFile.absolutePath)
    dependsOn("generateRuntimeLibrariesDebug")
}

android {
    namespace = "io.github.chinokou.maipanel"

    defaultConfig {
        applicationId = "io.github.chinokou.maipanel"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val benchmarkCodeId: Provider<String> =
            providers
                .exec {
                    commandLine("git", "describe", "--always", "--dirty", "--exclude=*", "--abbrev=12")
                    workingDir(rootProject.layout.projectDirectory)
                }.standardOutput.asText
                .map(String::trim)
        buildConfigField("String", "BENCHMARK_CODE_ID", "\"${benchmarkCodeId.get()}\"")
        val fixtureRoot: File = rootProject.file("core/testing/fixtures/src/main/resources/fixtures")
        val fixtureDigest: MessageDigest = MessageDigest.getInstance("SHA-256")
        fileTree(fixtureRoot).files.sortedBy { file -> file.relativeTo(fixtureRoot).invariantSeparatorsPath }.forEach { file ->
            fixtureDigest.update(file.relativeTo(fixtureRoot).invariantSeparatorsPath.toByteArray(Charsets.UTF_8))
            fixtureDigest.update(0.toByte())
            fixtureDigest.update(providers.fileContents(layout.file(providers.provider { file })).asBytes.get())
            fixtureDigest.update(0.toByte())
        }
        val fixtureId: String = fixtureDigest.digest().joinToString("") { byte -> "%02x".format(byte) }
        buildConfigField("String", "BENCHMARK_FIXTURE_ID", "\"$fixtureId\"")
    }

    // 签名材料只放在本机的 local.properties，不入版本控制；四项齐备时 release 使用该签名。
    val localProperties = Properties()
    val localPropertiesFile: File =
        rootProject.layout.projectDirectory
            .file("local.properties")
            .asFile
    if (localPropertiesFile.isFile) {
        localPropertiesFile.inputStream().use(localProperties::load)
    }
    val releaseSigningKeys: List<String> =
        listOf(
            "maipanel.releaseStoreFile",
            "maipanel.releaseStorePassword",
            "maipanel.releaseKeyAlias",
            "maipanel.releaseKeyPassword",
        )
    val missingSigningKeys: List<String> =
        releaseSigningKeys.filter { key -> localProperties.getProperty(key).isNullOrBlank() }
    val releaseSigningComplete: Boolean = missingSigningKeys.isEmpty()
    if (releaseSigningComplete) {
        signingConfigs.create("release") {
            storeFile = rootProject.file(localProperties.getProperty(releaseSigningKeys[0]))
            storePassword = localProperties.getProperty(releaseSigningKeys[1])
            keyAlias = localProperties.getProperty(releaseSigningKeys[2])
            keyPassword = localProperties.getProperty(releaseSigningKeys[3])
        }
    } else {
        logger.lifecycle("release 未签名：local.properties 缺少 ${missingSigningKeys.joinToString()}；share 变体使用调试签名。")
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
        create("share") {
            initWith(getByName("release"))
            isDebuggable = false
            // 应用独有的构建类型必须声明回退：依赖模块没有 share 变体，按 release 匹配。
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
        create("diagnostic") {
            initWith(getByName("release"))
            isDebuggable = false
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
        configureEach {
            buildConfigField("boolean", "BENCHMARK_R8_ENABLED", optimization.enable.toString())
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

android {
    sourceSets {
        getByName("debug").kotlin.directories.add("src/fixedWorkload/kotlin")
        getByName("diagnostic").kotlin.directories.add("src/fixedWorkload/kotlin")
        getByName("release").kotlin.directories.add("src/liveWorkload/kotlin")
        getByName("share").kotlin.directories.add("src/liveWorkload/kotlin")
    }
}

// 发布配置校验接入 check；产物校验要构建 APK，作为验收步骤单独执行（docs/ARCHITECTURE.md §13）。
val configuredShareVariant: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
val configuredDiagnosticVariant: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
val configuredShareLegacyDex: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
val configuredReleaseRules: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())
val configuredShareRules: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())
val configuredDiagnosticRules: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())
val packagedReleaseApkDir: DirectoryProperty = objects.directoryProperty()
val packagedShareApkDir: DirectoryProperty = objects.directoryProperty()

androidComponents {
    onVariants(selector().withBuildType("share")) { variant ->
        // dex 压缩按变体开启：旧式打包让 APK 内的 dex 参与压缩，安装体积与首次启动开销随之变大，
        // 只用于对外分享的构建。
        variant.packaging.dex.useLegacyPackaging
            .set(true)
    }
    onVariants { variant ->
        val proguardFilePaths: Provider<List<String>> =
            variant.proguardFiles.map { files -> files.map { file -> file.asFile.absolutePath } }
        when (variant.buildType) {
            "release" -> {
                configuredReleaseRules.set(proguardFilePaths)
                packagedReleaseApkDir.set(variant.artifacts.get(SingleArtifact.APK))
            }

            "share" -> {
                configuredShareVariant.set(true)
                configuredShareLegacyDex.set(variant.packaging.dex.useLegacyPackaging)
                configuredShareRules.set(proguardFilePaths)
                packagedShareApkDir.set(variant.artifacts.get(SingleArtifact.APK))
            }

            "diagnostic" -> {
                configuredDiagnosticVariant.set(true)
                configuredDiagnosticRules.set(proguardFilePaths)
            }
        }
    }
}

// share 构建类型的取值用 findByName：构建类型缺失时不在配置阶段终止，由任务动作报「share 构建变体不存在」。
val shareBuildType = android.buildTypes.findByName("share")
val diagnosticBuildType = android.buildTypes.findByName("diagnostic")
val aapt2Executable: Provider<RegularFile> = androidComponents.sdkComponents.aapt2.flatMap { aapt2 -> aapt2.executable }

val verifyReleaseConfig =
    tasks.register<VerifyReleaseConfig>("verifyReleaseConfig") {
        group = "verification"
        description = "校验发布配置与 diagnostic 的 R8、回退、签名、混淆规则和测试运行库隔离"
        packageScope.set(
            android.buildTypes
                .getByName("release")
                .optimization.packageScope
                .orElse(emptySet<String>()),
        )
        localeFilters.set(android.androidResources.localeFilters)
        shareVariantPresent.set(configuredShareVariant)
        shareMatchingFallbacks.set(shareBuildType?.matchingFallbacks.orEmpty())
        shareLegacyDexPackaging.set(configuredShareLegacyDex)
        releaseProguardFiles.set(configuredReleaseRules)
        shareProguardFiles.set(configuredShareRules)
        diagnosticVariantPresent.set(configuredDiagnosticVariant)
        diagnosticDebuggable.set(diagnosticBuildType?.isDebuggable ?: true)
        diagnosticOptimization.set(diagnosticBuildType?.optimization?.enable ?: false)
        diagnosticMatchingFallbacks.set(diagnosticBuildType?.matchingFallbacks.orEmpty())
        diagnosticSigningConfig.set(diagnosticBuildType?.signingConfig?.name.orEmpty())
        diagnosticProguardFiles.set(configuredDiagnosticRules)
        diagnosticLibraries.set(configuredDiagnosticLibraries)
        projectRulesFile.set(
            layout.projectDirectory
                .file("proguard-rules.pro")
                .asFile.absolutePath,
        )
    }

tasks.register<VerifyReleaseArtifact>("verifyReleaseArtifact") {
    group = "verification"
    description = "校验 release 与 share 的 APK 体积、资源表语言配置与生成的语言配置"
    dependsOn("packageRelease", "packageShare")
    releaseApkDir.set(packagedReleaseApkDir)
    shareApkDir.set(packagedShareApkDir)
    releaseLocaleConfigDir.set(layout.buildDirectory.dir("generated/res/localeConfig/release"))
    shareLocaleConfigDir.set(layout.buildDirectory.dir("generated/res/localeConfig/share"))
    releaseSizeLimitBytes.set((5.6 * 1024 * 1024).toLong())
    shareSizeLimitBytes.set((3.5 * 1024 * 1024).toLong())
    aapt2.set(aapt2Executable)
}

tasks.named("check") {
    dependsOn(verifyReleaseConfig)
}

dependencies {
    // :app 依赖 :core:testing 以外的全部 core 模块与全部 feature 模块（docs/ARCHITECTURE.md §5.2）。
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:security"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:session"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:form"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:connection"))
    implementation(project(":feature:chat"))
    implementation(project(":feature:expert"))
    implementation(project(":feature:home"))
    implementation(project(":feature:journal"))
    implementation(project(":feature:settings"))

    "debugImplementation"(project(":core:testing:fixtures"))
    "diagnosticImplementation"(project(":core:testing:fixtures"))

    // 平台与界面能力；Compose 基础依赖由 maipanel.android.compose 提供。
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(project(":core:testing"))
    testImplementation(libs.hilt.android.testing)
    // Hilt 的测试处理器生成 TestComponentDataSupplier（单元测试在 Robolectric 下运行）。
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.lifecycle.runtime.testing)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
