package io.github.chinokou.maipanel.convention.app.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.io.Serializable

/**
 * 单个构建变体在配置阶段采集到的实际优化与打包配置快照。
 *
 * 作为 [VerifyAppBuildConfigTask] 的统一输入载体，使全部变体经由同一套循环逻辑接受校验，
 * 避免按具体变体名称复制字段与分支。
 */
public data class VariantConfigSnapshot(
    public val buildType: String,
    public val optimizationEnabled: Boolean,
    public val minifyEnabled: Boolean,
    public val packageScope: List<String>,
    public val generateLocaleConfig: Boolean,
    public val localeFilters: List<String>,
    public val legacyDexPackaging: Boolean,
    public val legacyJniLibsPackaging: Boolean,
    public val proguardFiles: List<String>,
) : Serializable {
    public companion object {
        private const val serialVersionUID: Long = 1L
    }
}

/**
 * 构建配置校验（docs/ARCHITECTURE.md §13 的发布构建检查行）。
 *
 * 统一校验全部变体的公共不变量（全量 R8 开启与包范围、语言配置自动生成与语言过滤、
 * dex 与 jniLibs 压缩打包、公共混淆规则），再按 buildType 校验附加混淆规则。
 */
public abstract class VerifyAppBuildConfigTask : DefaultTask() {
    /** 全部变体实际生效的配置快照，按变体名索引。 */
    @get:Input
    public abstract val variantSnapshots: MapProperty<String, VariantConfigSnapshot>

    /** 期望必须存在的变体名集合。 */
    @get:Input
    public abstract val expectedVariants: SetProperty<String>

    /** 允许保留的语言主标签集合（例如 `["en", "zh"]`）。 */
    @get:Input
    public abstract val allowedLocaleLanguages: SetProperty<String>

    /** 全部变体共同必须包含的混淆规则文件绝对路径列表。 */
    @get:Input
    public abstract val requiredProguardFiles: ListProperty<String>

    /** 按 buildType 附加要求的混淆规则文件绝对路径映射。 */
    @get:Input
    public abstract val extraProguardFilesByBuildType: MapProperty<String, List<String>>

    @TaskAction
    public fun verify() {
        val problems: MutableList<String> = mutableListOf()
        val snapshots: Map<String, VariantConfigSnapshot> = variantSnapshots.get()
        val expectedNames: Set<String> = expectedVariants.get()
        val missingVariants: List<String> = expectedNames.filterNot { name -> name in snapshots }.sorted()
        if (missingVariants.isNotEmpty()) {
            problems += "缺少预期构建变体配置：$missingVariants，实际仅有 ${snapshots.keys.sorted()}"
        }

        val requiredLanguages: List<String> = allowedLocaleLanguages.get().sorted()
        val commonRules: List<File> = requiredProguardFiles.get().map(::File)
        val extraRulesMap: Map<String, List<File>> =
            extraProguardFilesByBuildType.get().mapValues { (_, paths) -> paths.map(::File) }
        val fullPackageScope: List<String> = listOf("**")

        snapshots.toSortedMap().forEach { (variantName, snapshot) ->
            verifyVariant(
                variantName = variantName,
                snapshot = snapshot,
                fullPackageScope = fullPackageScope,
                requiredLanguages = requiredLanguages,
                commonRules = commonRules,
                extraRules = extraRulesMap[snapshot.buildType].orEmpty(),
                problems = problems,
            )
        }

        if (problems.isNotEmpty()) {
            throw GradleException("verifyReleaseConfig 未通过：\n" + problems.joinToString("\n") { problem -> "- $problem" })
        }

        val summary: String =
            snapshots.toSortedMap().entries.joinToString("；") { (name, snapshot) ->
                "$name(r8=${snapshot.optimizationEnabled}/${snapshot.minifyEnabled}, scope=${snapshot.packageScope}, " +
                    "legacy=(${snapshot.legacyDexPackaging},${snapshot.legacyJniLibsPackaging}), " +
                    "locales=${snapshot.localeFilters})"
            }
        logger.lifecycle("verifyReleaseConfig 通过：$summary")
    }

    private fun verifyVariant(
        variantName: String,
        snapshot: VariantConfigSnapshot,
        fullPackageScope: List<String>,
        requiredLanguages: List<String>,
        commonRules: List<File>,
        extraRules: List<File>,
        problems: MutableList<String>,
    ) {
        if (!snapshot.optimizationEnabled) {
            problems += "$variantName 的 optimization.enable 应为 true，实际是 false"
        }
        if (!snapshot.minifyEnabled) {
            problems += "$variantName 的 isMinifyEnabled 应为 true，实际是 false"
        }
        val actualScope: List<String> = snapshot.packageScope.sorted()
        if (actualScope != fullPackageScope) {
            problems += "$variantName 的 optimization.packageScope 应为默认全量 $fullPackageScope，实际是 $actualScope"
        }
        if (!snapshot.generateLocaleConfig) {
            problems += "$variantName 的 androidResources.generateLocaleConfig 应为 true，实际是 false"
        }
        val actualLocales: List<String> = snapshot.localeFilters.sorted()
        val missingLanguages: List<String> =
            requiredLanguages.filterNot { language -> language in actualLocales }
        if (missingLanguages.isNotEmpty()) {
            problems += "$variantName 的 localeFilters 应包含 $requiredLanguages，缺少 $missingLanguages，实际是 $actualLocales"
        }
        val foreignLocales: List<String> =
            actualLocales.filterNot { filter -> filter.substringBefore("-") in requiredLanguages }
        if (foreignLocales.isNotEmpty()) {
            problems += "$variantName 的 localeFilters 只允许 $requiredLanguages（含地区变体），实际多出 $foreignLocales"
        }
        if (!snapshot.legacyDexPackaging) {
            problems += "$variantName 的 dex.useLegacyPackaging 应为 true，实际是 false"
        }
        if (!snapshot.legacyJniLibsPackaging) {
            problems += "$variantName 的 jniLibs.useLegacyPackaging 应为 true，实际是 false"
        }

        val actualRules: Set<File> = snapshot.proguardFiles.map { path -> File(path).canonicalFile }.toSet()
        (commonRules + extraRules).forEach { expectedRule ->
            val canonicalExpected: File = expectedRule.canonicalFile
            if (canonicalExpected !in actualRules) {
                problems += "$variantName 的 proguardFiles 应包含 $expectedRule，实际是 ${snapshot.proguardFiles}"
            }
        }
    }
}
