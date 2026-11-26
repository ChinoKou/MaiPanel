package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

/**
 * 运行时库使用的许可（docs/ARCHITECTURE.md §11.5）。
 *
 * 每种许可一份文本，运行时文本放在本模块的 `src/main/assets/licenses/`。
 *
 * @param licenseName 授权名称。
 * @param textAsset 授权文本在 assets 中的路径，不含 `assets/` 前缀。
 */
public enum class RuntimeLicense(
    public val licenseName: String,
    public val textAsset: String,
) {
    /** Apache License 2.0。 */
    Apache2(licenseName = "Apache License 2.0", textAsset = "licenses/apache-2.0.txt"),

    /** MIT License。 */
    Mit(licenseName = "MIT License", textAsset = "licenses/mit.txt"),

    /** BSD 2-Clause License。 */
    Bsd2(licenseName = "BSD 2-Clause License", textAsset = "licenses/bsd-2-clause.txt"),
}

/**
 * 构件到许可的映射（docs/ARCHITECTURE.md §11.5）。
 *
 * 按 `group` 的前缀取默认许可，前缀匹配上的构件自动得到对应许可；默认许可不适用的组需要在前缀表中
 * 显式列出。映射由 `:app` 与 `:feature:panel:settings` 的单元测试覆盖。
 */
public object LicenseCatalog {
    /** group 前缀的默认许可。 */
    public val groupPrefixes: List<Pair<String, RuntimeLicense>> =
        listOf(
            "androidx" to RuntimeLicense.Apache2,
            "android.arch" to RuntimeLicense.Apache2,
            "com.android" to RuntimeLicense.Apache2,
            "com.google" to RuntimeLicense.Apache2,
            "com.mikepenz" to RuntimeLicense.Apache2,
            "com.patrykandpatrick.vico" to RuntimeLicense.Apache2,
            "com.squareup" to RuntimeLicense.Apache2,
            "io.coil-kt" to RuntimeLicense.Apache2,
            "io.github.huarangmeng" to RuntimeLicense.Mit,
            "jakarta.inject" to RuntimeLicense.Apache2,
            "javax.inject" to RuntimeLicense.Apache2,
            "org.commonmark" to RuntimeLicense.Bsd2,
            "org.jetbrains" to RuntimeLicense.Apache2,
            "org.jspecify" to RuntimeLicense.Apache2,
        )

    /**
     * 取一个构件的许可；没有映射时返回 null，由测试报出。
     *
     * @param artifact `group:name` 形式的构件。
     */
    public fun licenseFor(artifact: String): RuntimeLicense? {
        val group: String = artifact.substringBefore(':')
        return groupPrefixes.firstOrNull { (prefix, _) -> group.startsWith(prefix) }?.second
    }

    /**
     * 按许可分组构件；没有映射的构件按许可未知处理。
     *
     * @param artifacts `group:name` 形式的构件列表。
     */
    public fun groupByLicense(artifacts: List<String>): List<Pair<RuntimeLicense?, List<String>>> =
        artifacts
            .distinct()
            .sorted()
            .groupBy { artifact -> licenseFor(artifact) }
            .toList()
            .sortedWith(
                compareBy<Pair<RuntimeLicense?, List<String>>> { (license, _) -> license?.ordinal ?: Int.MAX_VALUE }
                    .thenBy { (license, _) -> license?.licenseName ?: "" },
            )
}
