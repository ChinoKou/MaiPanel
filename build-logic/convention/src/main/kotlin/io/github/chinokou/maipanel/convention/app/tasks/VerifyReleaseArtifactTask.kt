package io.github.chinokou.maipanel.convention.app.tasks

import com.android.build.api.variant.BuiltArtifact
import com.android.build.api.variant.BuiltArtifacts
import com.android.build.api.variant.BuiltArtifactsLoader
import io.github.chinokou.maipanel.convention.computeAppVersionCode
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 发布产物校验：release 多 ABI 与 universal APK 的元数据、版本码、体积、内嵌原生库与语言配置
 * （docs/ARCHITECTURE.md §13 的发布构建检查行）。
 */
public abstract class VerifyReleaseArtifactTask : DefaultTask() {
    /** release 的 APK 输出目录，来自 `SingleArtifact.APK`。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val releaseApkDir: DirectoryProperty

    /** AGP 提供的产物元数据加载器，用于按标准元数据识别各 ABI 与 universal APK。 */
    @get:Internal
    public abstract val builtArtifactsLoader: Property<BuiltArtifactsLoader>

    /** release 生成的语言配置目录。 */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val releaseLocaleConfigDir: DirectoryProperty

    /** 单 ABI release 包体积上限，单位字节。 */
    @get:Input
    public abstract val releaseAbiSizeLimitBytes: Property<Long>

    /** universal release 包体积上限，单位字节。 */
    @get:Input
    public abstract val releaseUniversalSizeLimitBytes: Property<Long>

    /** 期望校验的目标 ABI 列表。 */
    @get:Input
    public abstract val targetAbis: ListProperty<String>

    /** 允许保留的资源语言主标签集合（例如 `["en", "zh"]`）。 */
    @get:Input
    public abstract val allowedLocaleLanguages: SetProperty<String>

    /** 当前构建版本名，用于核对每个分包 APK 写入的 `versionCode`。 */
    @get:Input
    public abstract val appVersionName: Property<String>

    /** 当前构建 Nightly 序号，用于核对每个分包 APK 写入的 `versionCode`。 */
    @get:Input
    public abstract val nightlySequence: Property<Int>

    /** SDK 的 aapt2 可执行文件，用于读取 APK 资源表的语言配置。 */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val aapt2: RegularFileProperty

    @TaskAction
    public fun verify() {
        val problems: MutableList<String> = mutableListOf()
        val abis: List<String> = targetAbis.get()
        val requiredLanguages: List<String> = allowedLocaleLanguages.get().sorted()
        val allowedResourceLanguages: Set<String> = (requiredLanguages + "default").toSet()
        val loaded: BuiltArtifacts =
            builtArtifactsLoader.get().load(releaseApkDir.get())
                ?: throw GradleException("无法从 ${releaseApkDir.get().asFile.absolutePath} 加载 release APK 元数据")

        verifyLocaleConfigXml(
            localeConfigDir = releaseLocaleConfigDir.get().asFile,
            requiredLanguages = requiredLanguages,
            problems = problems,
        )

        val expectedTargets: List<String> = abis + UNIVERSAL_ABI_KEY
        val artifactsByTarget: MutableMap<String, BuiltArtifact> = linkedMapOf()
        loaded.elements.forEach { artifact ->
            val target: String? = artifact.resolveAbiTarget()
            if (target == null) {
                problems += "无法从元数据识别 APK 架构类型：${artifact.outputFile}"
            } else if (target in artifactsByTarget) {
                problems += "发现重复的 $target 架构 APK：${artifact.outputFile}"
            } else {
                artifactsByTarget[target] = artifact
            }
        }

        val missingTargets: List<String> = expectedTargets.filterNot { target -> target in artifactsByTarget }
        val extraTargets: List<String> = artifactsByTarget.keys.filterNot { target -> target in expectedTargets }
        if (missingTargets.isNotEmpty() || extraTargets.isNotEmpty()) {
            problems += "release 变体产物架构集合不符，缺少 $missingTargets，多出 $extraTargets"
        }

        expectedTargets.forEach { target ->
            val artifact: BuiltArtifact = artifactsByTarget[target] ?: return@forEach
            val isUniversal: Boolean = target == UNIVERSAL_ABI_KEY
            val expectedVersionCode: Int =
                computeAppVersionCode(
                    versionName = appVersionName.get(),
                    abi = if (isUniversal) null else target,
                    nightlySequence = nightlySequence.get(),
                )
            verifySingleApk(
                artifact = artifact,
                expectedAbis = if (isUniversal) abis.toSet() else setOf(target),
                expectedVersionCode = expectedVersionCode,
                sizeLimitBytes =
                    if (isUniversal) {
                        releaseUniversalSizeLimitBytes.get()
                    } else {
                        releaseAbiSizeLimitBytes.get()
                    },
                allowedLanguages = allowedResourceLanguages,
                problems = problems,
            )
        }

        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseArtifact 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }
        logger.lifecycle("verifyReleaseArtifact 通过：release 全部 ABI 与 universal APK 的版本码、体积、原生库与语言配置符合目标")
    }

    private fun verifyLocaleConfigXml(
        localeConfigDir: File,
        requiredLanguages: List<String>,
        problems: MutableList<String>,
    ) {
        val declaredLocales: List<String> = declaredLocales(localeConfigDir)
        logger.lifecycle("release 的生成语言配置：$declaredLocales")
        val missingLanguages: List<String> =
            requiredLanguages.filterNot { language ->
                declaredLocales.any { locale -> locale == language || locale.startsWith("$language-") }
            }
        if (missingLanguages.isNotEmpty()) {
            problems += "release 的生成语言配置缺少 $missingLanguages，实际是 $declaredLocales"
        }
    }

    private fun verifySingleApk(
        artifact: BuiltArtifact,
        expectedAbis: Set<String>,
        expectedVersionCode: Int,
        sizeLimitBytes: Long,
        allowedLanguages: Set<String>,
        problems: MutableList<String>,
    ) {
        val apk = File(artifact.outputFile)
        if (!apk.isFile) {
            problems += "元数据指向的 APK 不存在：${apk.absolutePath}"
            return
        }
        val actualVersionCode: Int? = artifact.versionCode
        if (actualVersionCode != expectedVersionCode) {
            problems += "${apk.name} 的 versionCode 应为 $expectedVersionCode，实际是 $actualVersionCode"
        }
        val sizeBytes: Long = apk.length()
        val sizeMiB: Double = sizeBytes / BYTES_PER_MIB
        val limitMiB: Double = sizeLimitBytes / BYTES_PER_MIB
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
        if (!hasAboutLibrariesResource(apk)) {
            problems += "${apk.name} 缺少 raw/aboutlibraries 开源许可清单资源（可能被资源裁剪移除）"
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
                .filter { name -> name.startsWith("lib/") && name.endsWith("/${StageEasytierJniLibsTask.SO_NAME}") }
                .map { name -> name.removePrefix("lib/").substringBefore('/') }
                .toSet()
        }

    /** 用 SDK 的 aapt2 检查 APK 资源表中是否保留了 AboutLibraries 清单（`raw/aboutlibraries`）。 */
    private fun hasAboutLibrariesResource(apk: File): Boolean {
        val process: Process =
            ProcessBuilder(aapt2.get().asFile.absolutePath, "dump", "resources", apk.absolutePath)
                .redirectErrorStream(true)
                .start()
        val output: String = process.inputStream.bufferedReader().use { reader -> reader.readText() }
        val exitCode: Int = process.waitFor()
        if (exitCode != 0) {
            throw GradleException("aapt2 读取 ${apk.name} 资源表失败（退出码 $exitCode）：\n$output")
        }
        return output.lineSequence().any { line -> line.contains("raw/aboutlibraries") }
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
        val localesLine: String =
            output.lineSequence().firstOrNull { line -> line.startsWith("locales:") }
                ?: throw GradleException("${apk.name} 的 badging 输出没有 locales 行：\n$output")
        return localesLine
            .removePrefix("locales:")
            .trim()
            .split(" ")
            .map { locale -> locale.trim('\'') }
            .filter(String::isNotEmpty)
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

    private companion object {
        private const val BYTES_PER_MIB: Double = 1024.0 * 1024.0
    }
}
