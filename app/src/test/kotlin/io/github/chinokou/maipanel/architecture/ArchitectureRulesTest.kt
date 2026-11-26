package io.github.chinokou.maipanel.architecture

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertNotEmpty
import io.github.chinokou.maipanel.architecture.SourceFiles.isAllowed
import io.github.chinokou.maipanel.architecture.SourceFiles.module
import io.github.chinokou.maipanel.architecture.SourceFiles.relativePath
import org.junit.Test

/**
 * 架构规则的反向校验（docs/ARCHITECTURE.md §5.4、§13）。
 *
 * 每条规则以文件文本中的完整限定名判定引用：ktlint 禁止通配 import，跨包引用因此都以完整限定名出现。
 */
class ArchitectureRulesTest {
    @Test
    fun eachApplicationRegistersItsOwnNavigationRoot() {
        val registrations = Regex("\\bpanelApplication\\s*\\(")
        val byModule = SourceFiles.production.filter { it.module.orEmpty().startsWith("feature/apps/") }.groupBy { it.module }
        require(byModule.isNotEmpty())
        byModule.forEach { (module, files) ->
            val found =
                files.sumOf { file ->
                    registrations.findAll(SourceFiles.codeWithoutComments(file.text)).count()
                }
            org.junit.Assert.assertEquals("$module 必须通过 panelApplication 向核心声明唯一应用入口", 1, found)
        }
        val perAppNavFiles =
            SourceFiles.production.filter { file ->
                file.relativePath.startsWith("core/navigation/src/main/kotlin/io/github/chinokou/maipanel/core/navigation/apps/") &&
                    file.relativePath.substringAfter("core/navigation/apps/").contains('/')
            }
        org.junit.Assert.assertTrue(
            "core:navigation/apps 不应按具体应用设立子包或逐应用 .kt 文件：${perAppNavFiles.map { it.relativePath }}",
            perAppNavFiles.isEmpty(),
        )
    }

    @Test
    fun navigationDisplaysUsePageTransitionHost() {
        SourceFiles.production.filterNot { it.relativePath.endsWith("/MaiPageHost.kt") }.assertFalse {
            Regex("\\bNavDisplay\\s*\\(").containsMatchIn(SourceFiles.codeWithoutComments(it.text))
        }
    }

    private val production: List<KoFileDeclaration> = SourceFiles.production

    private val appSourceRoot: String = SourceFiles.APP_SOURCE_ROOT

    /**
     * 允许凭证出现在界面状态中的页面（docs/ARCHITECTURE.md §9.2）。
     *
     * 访问令牌管理在凭证展示页读取原值；登录页在 ViewModel 中读取已保存的令牌并回填到令牌框。
     */
    private val credentialPages: List<String> =
        listOf(
            "feature/panel/connection/src/main/kotlin/io/github/chinokou/maipanel/feature/panel/connection/ui/credential/",
            "feature/panel/connection/src/main/kotlin/io/github/chinokou/maipanel/feature/panel/connection/ui/login/LoginViewModel.kt",
        )

    private val uiStateForbiddenReferences: List<Regex> =
        listOf(
            Regex("\\bcore\\.contract\\.(?!generated\\.)"),
            Regex("\\bcore\\.network\\."),
            SourceFiles.okHttp3Reference,
            SourceFiles.retrofit2Reference,
        )

    private val uiStateForbiddenSecretReferences: List<Regex> = listOf(SourceFiles.secretReference)

    @Test
    fun productionScopeIsAttributable() {
        production.assertNotEmpty(additionalMessage = "架构测试的检查范围为空")
        production
            .filter { file ->
                file.relativePath ==
                    "core/common/src/main/kotlin/io/github/chinokou/maipanel/core/common/result/ApiResult.kt"
            }.assertNotEmpty(additionalMessage = "检查范围必须包含 core/common 的 ApiResult 文件")
        production.assertFalse(strict = true, additionalMessage = "每个 Kotlin 源文件都必须有模块归属") { file ->
            file.module == null
        }
    }

    @Test
    fun featureModulesLiveUnderPanelOrApps() {
        production
            .filter { file -> file.relativePath.startsWith("feature/") }
            .assertFalse(
                strict = true,
                additionalMessage = "feature 模块必须位于 feature/panel/ 或 feature/apps/ 下（docs/ARCHITECTURE.md R14）",
            ) { file ->
                !file.relativePath.startsWith("feature/panel/") && !file.relativePath.startsWith("feature/apps/")
            }
    }

    @Test
    fun sqliteAndRoomTypesStayInDataAndTestingLayers() {
        production.assertFalse(
            strict = true,
            additionalMessage = "androidx.sqlite 与 androidx.room3 只能出现在 core/data 与 core/testing（docs/ARCHITECTURE.md §8）",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/data/", "core/testing/"),
                patterns = listOf(SourceFiles.sqliteReference, SourceFiles.room3Reference),
            )
        }
    }

    @Test
    fun okHttpTypesStayInNetworkLayer() {
        production.assertFalse(
            strict = true,
            additionalMessage = "okhttp3 只能出现在 core/network、core/testing 与 app/platform",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/network/", "core/testing/", "${appSourceRoot}platform/"),
                patterns = listOf(SourceFiles.okHttp3Reference),
            )
        }
    }

    @Test
    fun retrofitTypesStayInNetworkLayer() {
        production.assertFalse(
            strict = true,
            additionalMessage = "retrofit2 只能出现在 core/network、core/contract 与 core/testing",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/network/", "core/contract/", "core/testing/"),
                patterns = listOf(SourceFiles.retrofit2Reference),
            )
        }
        production.assertFalse(
            strict = true,
            additionalMessage = "retrofit2.http 以外的 Retrofit 类型只能出现在 core/network",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/network/"),
                patterns = listOf(Regex("\\bretrofit2\\.(?!http\\.)")),
            )
        }
    }

    @Test
    fun uiStateCarriesNoContractNetworkOrSecretTypes() {
        production.assertFalse(
            strict = true,
            additionalMessage = "界面状态不得引用 contract、network、okhttp3、retrofit2 与 Secret 类型",
        ) { file ->
            if (!SourceFiles.declaresUiState(file)) {
                false
            } else {
                val patterns: List<Regex> =
                    if (SourceFiles.isAllowed(file, credentialPages)) {
                        uiStateForbiddenReferences
                    } else {
                        uiStateForbiddenReferences + uiStateForbiddenSecretReferences
                    }
                patterns.any { pattern -> pattern.containsMatchIn(file.text) }
            }
        }
    }

    @Test
    fun jsonConfigurationStaysInContractAndData() {
        production.filterNot { file -> file.module == "core/liveinstance" || file.module.orEmpty().startsWith("tools/") }.assertFalse(
            strict = true,
            additionalMessage = "产品代码的 Json 配置实例只能定义在 core/contract 与 core/data",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/contract/", "core/data/"),
                patterns = listOf(Regex("\\bJson\\s*[({.]")),
            )
        }
    }

    @Test
    fun authEventsStayInNetworkAndSession() {
        production.assertFalse(
            strict = true,
            additionalMessage = "鉴权事件只能出现在 core/network、core/session 与 core/testing 的测试装配",
        ) { file ->
            // core/testing 的测试装配构造控制器与工厂，需要直接创建通道；与 okhttp 规则对 core/testing 的例外一致。
            // :app 的依赖注入装配创建应用级单例通道，不发出也不消费事件。
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/network/", "core/session/", "core/testing/", "core/liveinstance/", "${appSourceRoot}di/"),
                patterns = listOf(Regex("\\bcore\\.network\\.(\\w+\\.)*AuthEvents\\b")),
            )
        }
    }

    @Test
    fun webViewStaysInPlatformWebView() {
        production.assertFalse(
            strict = true,
            additionalMessage = "WebView 只能出现在 app/platform/webview",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("${appSourceRoot}platform/webview/"),
                patterns = listOf(Regex("\\bandroidx?\\.webkit\\.")),
            )
        }
    }

    @Test
    fun platformAdapterApiStaysInPlatform() {
        production.assertFalse(
            strict = true,
            additionalMessage = "平台适配接口只能出现在 core/network 与 app/platform",
        ) { file ->
            SourceFiles.referencesOutside(
                file = file,
                allowedPrefixes = listOf("core/network/", "${appSourceRoot}platform/"),
                patterns = listOf(Regex("\\bcore\\.network\\.(\\w+\\.)*PlatformAdapterApi\\b")),
            )
        }
    }

    /**
     * 设计系统（主题装配目录除外）与 core:ui 只能读设计令牌，不能引用 MaterialTheme 的三组方案
     * （docs/ARCHITECTURE.md §11.4）。
     *
     * 判定依据是去掉注释后的源码文本：导入、声明与使用都算引用；注释里提到 MaterialTheme 不算。
     */
    @Test
    fun designSystemReadsTokensOnly() {
        production.assertFalse(
            strict = true,
            additionalMessage =
                "core:designsystem（theme 包除外）与 core:ui 只能读 token，不能引用 MaterialTheme 的三组方案",
        ) { file ->
            val path: String = file.relativePath
            val checked: Boolean =
                (
                    path.startsWith(SourceFiles.DESIGN_SYSTEM_PREFIX) &&
                        !path.startsWith(SourceFiles.DESIGN_SYSTEM_THEME_PREFIX)
                ) ||
                    path.startsWith(SourceFiles.CORE_UI_PREFIX)
            checked && SourceFiles.materialThemeReference.containsMatchIn(SourceFiles.codeWithoutComments(file.text))
        }
    }
}
