package io.github.chinokou.maipanel.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration

/** 架构测试的检查范围、文件归属与受限引用的共用逻辑（docs/ARCHITECTURE.md §5.4、§13）。 */
internal object SourceFiles {
    /** `:app` 的 Kotlin 源码根，架构规则中的 `<app>/` 位置。 */
    const val APP_SOURCE_ROOT: String = "app/src/main/kotlin/io/github/chinokou/maipanel/"

    /** okhttp3 类型引用的完整限定名。 */
    internal val okHttp3Reference: Regex = Regex("\\bokhttp3\\.")

    /** retrofit2 类型引用的完整限定名。 */
    internal val retrofit2Reference: Regex = Regex("\\bretrofit2\\.")

    /** 凭证类型 Secret 的完整限定名。 */
    internal val secretReference: Regex = Regex("\\bcore\\.common\\.security\\.Secret\\b")

    /** SQLite 驱动与连接类型引用的完整限定名。 */
    internal val sqliteReference: Regex = Regex("\\bandroidx\\.sqlite\\.")

    /** Room 3 注解与运行时类型引用的完整限定名。 */
    internal val room3Reference: Regex = Regex("\\bandroidx\\.room3\\.")

    /** Material 主题入口的引用；设计系统与 core:ui 只能读 token，不能直接引用它。 */
    internal val materialThemeReference: Regex = Regex("\\bMaterialTheme\\b")

    /** `core:designsystem` 的源码前缀。 */
    internal const val DESIGN_SYSTEM_PREFIX: String = "core/designsystem/src/main/"

    /** 主题装配目录：唯一允许引用 MaterialTheme 的位置。 */
    internal const val DESIGN_SYSTEM_THEME_PREFIX: String =
        "core/designsystem/src/main/kotlin/io/github/chinokou/maipanel/core/designsystem/theme/"

    /** `core:ui` 的源码前缀。 */
    internal const val CORE_UI_PREFIX: String = "core/ui/src/main/"

    /** 去掉行注释与块注释后的源码文本，避免按注释里的文字误判。 */
    internal fun codeWithoutComments(text: String): String =
        text
            .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("//[^\\n]*"), "")

    private val checkedSourceSets: Set<String> =
        setOf("main", "debug", "release", "share", "commonMain", "jvmCommonMain", "androidMain", "jvmMain")

    private val topLevelModules: Set<String> = setOf("app", "benchmark")

    private val layeredModuleRoots: Set<String> = setOf("core", "feature", "tools")

    private val excludedPathPrefixes: List<String> = listOf("build-logic/", "docs/", ".local/")

    /** 参与架构检查的文件包含全部产品变体及共用负载源集，排除 included build、文档与测试源集。 */
    val production: List<KoFileDeclaration> by lazy {
        Konsist
            .scopeFromProject()
            .files
            .filter { file -> file.sourceSetName in checkedSourceSets }
            .filterNot { file -> excludedPathPrefixes.any { prefix -> file.relativePath.startsWith(prefix) } }
    }

    /** 以 `/` 分隔、相对项目根的路径。 */
    val KoFileDeclaration.relativePath: String
        get() = projectPath.replace('\\', '/').trimStart('/')

    /** 所属模块按仓库目录识别，包含轻量 fixtures 子模块。 */
    val KoFileDeclaration.module: String?
        get() {
            val modulePath: String = relativePath.substringBefore("/src/")
            val segments: List<String> = modulePath.split('/')
            return when {
                segments.size == 1 && segments.first() in topLevelModules -> segments.first()

                segments.size == 2 && segments.first() in layeredModuleRoots -> modulePath

                segments.size == 3 &&
                    (modulePath.startsWith("feature/apps/") || modulePath.startsWith("feature/panel/")) -> modulePath

                modulePath == "core/testing/fixtures" -> modulePath

                else -> null
            }
        }

    /** 文件声明了 `*UiState` 的类或接口（docs/ARCHITECTURE.md §11.1 的页面结构）。 */
    fun declaresUiState(file: KoFileDeclaration): Boolean =
        file.classes().any { declaration -> declaration.name.endsWith("UiState") } ||
            file.interfaces().any { declaration -> declaration.name.endsWith("UiState") }

    /** 文件位于允许的位置。 */
    fun isAllowed(
        file: KoFileDeclaration,
        allowedPrefixes: List<String>,
    ): Boolean = allowedPrefixes.any { prefix -> file.relativePath.startsWith(prefix) }

    /** 文件不在允许的位置，且文本命中任一正则。 */
    fun referencesOutside(
        file: KoFileDeclaration,
        allowedPrefixes: List<String>,
        patterns: List<Regex>,
    ): Boolean = !isAllowed(file, allowedPrefixes) && patterns.any { pattern -> pattern.containsMatchIn(file.text) }
}
