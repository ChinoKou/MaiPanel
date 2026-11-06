package io.github.chinokou.maipanel.feature.settings.ui.legal

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.settings.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 运行时许可清单、映射与许可页（docs/ARCHITECTURE.md §11.5）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class LicenseScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val artifacts: List<String> =
        listOf(
            "androidx.core:core",
            "io.github.huarangmeng:codehighlight-parser-android",
            "org.commonmark:commonmark",
        )

    @Test
    fun everyRuntimeArtifactHasALicenseMapping() {
        assertTrue(artifacts.isNotEmpty(), "运行时清单不能为空")
        artifacts.forEach { artifact ->
            assertNotNull(LicenseCatalog.licenseFor(artifact), "构件 $artifact 没有许可映射")
        }
    }

    @Test
    fun licenseMappingUsesGroupDefaults() {
        assertEquals(RuntimeLicense.Mit, LicenseCatalog.licenseFor("io.github.huarangmeng:codehighlight-parser-android"))
        assertEquals(RuntimeLicense.Bsd2, LicenseCatalog.licenseFor("org.commonmark:commonmark"))
        assertEquals(RuntimeLicense.Apache2, LicenseCatalog.licenseFor("androidx.core:core"))
    }

    @Test
    fun runtimeArtifactsAreGroupedByLicense() {
        val state: LicensePageUiState = loadLicenseState(context = context, artifacts = artifacts)

        assertEquals(3, state.runtime.size, "三种许可各有一组")
        assertEquals(2, state.fonts.size, "两款字体各有一条许可")
        assertEquals(1, state.icons.size, "图标集有一条许可")
        state.runtime.forEach { entry -> assertTrue(entry.name.isNotBlank()) }
    }

    @Test
    fun everyNoticeHasANonEmptyTextAsset() {
        val state: LicensePageUiState = loadLicenseState(context = context, artifacts = artifacts)

        (state.runtime + state.fonts + state.icons).forEach { entry ->
            assertTrue(entry.textAsset.isNotBlank(), "${entry.name} 缺少授权文本")
            val text: String =
                context.assets
                    .open(entry.textAsset)
                    .bufferedReader()
                    .use { reader -> reader.readText() }
            assertTrue(text.isNotBlank(), "${entry.name} 的授权文本为空")
        }
    }

    @Test
    fun clickingAnEntryOpensItsLicenseText() {
        val state: LicensePageUiState = loadLicenseState(context = context, artifacts = artifacts)
        val runtime: LegalEntryUi = state.runtime.first()
        var opened: String = ""
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LicenseScreen(
                    state = state,
                    onBack = {},
                    onOpenLicenseText = { textAsset -> opened = textAsset },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(runtime.name).performClick()
        composeRule.waitForIdle()

        assertEquals(runtime.textAsset, opened)
    }

    @Test
    fun licenseTextScreenShowsTheText() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LicenseTextScreen(
                    state = LicenseTextUiState.Content("Apache License\nVersion 2.0"),
                    onBack = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Apache License\nVersion 2.0").assertExists()
    }

    @Test
    fun licenseTextScreenShowsMissingFileAsLocalError() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LicenseTextScreen(
                    state = LicenseTextUiState.Missing(textAsset = "licenses/missing.txt"),
                    onBack = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.settings_license_text_missing)).assertExists()
        composeRule.onNodeWithText("licenses/missing.txt").assertExists()
    }
}
