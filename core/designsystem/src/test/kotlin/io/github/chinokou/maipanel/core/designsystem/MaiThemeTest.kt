package io.github.chinokou.maipanel.core.designsystem

import android.app.UiModeManager
import android.content.Context
import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication
import io.github.chinokou.maipanel.core.designsystem.theme.MaiDarkExtendedColors
import io.github.chinokou.maipanel.core.designsystem.theme.MaiDarkScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiHighContrastLightScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiLightExtendedColors
import io.github.chinokou.maipanel.core.designsystem.theme.MaiLightScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiMediumContrastLightScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.theme.rememberSystemContrast
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 主题的方案选择与扩展颜色（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiThemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun contrastThresholds() {
        var contrast: Float by mutableFloatStateOf(0f)
        var captured: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false, contrast = contrast) {
                captured = MaiColor.content
            }
        }

        assertEquals(MaiLightScheme.onSurface, captured)

        contrast = 0.5f
        composeRule.waitForIdle()
        assertEquals(MaiMediumContrastLightScheme.onSurface, captured)

        contrast = 0.8f
        composeRule.waitForIdle()
        assertEquals(MaiHighContrastLightScheme.onSurface, captured)

        contrast = -1f
        composeRule.waitForIdle()
        assertEquals(MaiLightScheme.onSurface, captured)
    }

    @Test
    fun lightAndDark() {
        var darkTheme: Boolean by mutableStateOf(false)
        var captured: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(darkTheme = darkTheme, dynamicColor = false, contrast = 0f) {
                captured = MaiColor.background
            }
        }

        assertEquals(MaiLightScheme.background, captured)

        darkTheme = true
        composeRule.waitForIdle()
        assertEquals(MaiDarkScheme.background, captured)
    }

    @Test
    fun extendedColorsProvided() {
        var capturedStatus: Color = Color.Unspecified
        var capturedDomains: List<Color> = emptyList()
        composeRule.setContent {
            MaiTheme(darkTheme = true, dynamicColor = false, contrast = 0f) {
                capturedStatus = MaiColor.success
                capturedDomains = MaiColor.domains
            }
        }

        assertEquals(MaiDarkExtendedColors.success, capturedStatus)
        assertNotEquals(MaiLightExtendedColors.success, capturedStatus)
        assertEquals(MaiDarkExtendedColors.domains, capturedDomains)
    }

    @Test
    @Config(sdk = [30])
    fun dynamicColorIgnoredBelowApi31() {
        var captured: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, darkTheme = false, dynamicColor = true) {
                captured = MaiColor.background
            }
        }

        assertEquals(MaiLightScheme.background, captured)
    }

    /** API 34 起读取系统对比度；默认值与公开主题的组合都要正常。 */
    @Test
    @Config(sdk = [34])
    fun systemContrastDefaultsToZeroOnApi34() {
        var capturedContrast: Float = -1f
        var capturedContent: Color = Color.Unspecified
        composeRule.setContent {
            capturedContrast = rememberSystemContrast()
            MaiTheme(style = MaiThemeStyle.Original, darkTheme = false, dynamicColor = false) {
                capturedContent = MaiColor.content
            }
        }

        assertEquals(0f, capturedContrast, 0.0001f)
        assertEquals(MaiLightScheme.onSurface, capturedContent)
    }

    /** 系统对比度变化经监听回调传入，组合移除后监听注销，再次组合读取新值。 */
    @Test
    @Config(sdk = [34])
    fun systemContrastFollowsSystemChangeOnApi34() {
        var show: Boolean by mutableStateOf(true)
        var capturedContrast: Float = -1f
        composeRule.setContent {
            if (show) {
                capturedContrast = rememberSystemContrast()
            }
        }
        assertEquals(0f, capturedContrast, 0.0001f)

        val context: Context = ApplicationProvider.getApplicationContext()
        val uiModeManager: UiModeManager = checkNotNull(context.getSystemService(UiModeManager::class.java))
        shadowOf(uiModeManager).setContrast(0.7f)
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals(0.7f, capturedContrast, 0.0001f)

        // 组合移除后监听注销，此时再改系统设置不抛异常。
        show = false
        composeRule.waitForIdle()
        shadowOf(uiModeManager).setContrast(0.2f)
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        show = true
        composeRule.waitForIdle()
        assertEquals(0.2f, capturedContrast, 0.0001f)
    }

    /** 缺省风格是千禧，theme 向下提供 token（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
    @Test
    fun defaultStyleProvidesMillenniumTokens() {
        var captured: MaiThemeTokens? = null
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                captured = LocalMaiThemeTokens.current
            }
        }

        val tokens: MaiThemeTokens = checkNotNull(captured)
        assertEquals("缺省风格应取千禧的 token", millenniumStaticTokens(darkTheme = false, contrast = 0f), tokens)
    }

    /** 显式给出千禧风格与缺省风格得到同一套取值。 */
    @Test
    fun explicitMillenniumStyleMatchesDefault() {
        var defaultTokens: MaiThemeTokens? = null
        var explicitTokens: MaiThemeTokens? = null
        var showExplicit: Boolean by mutableStateOf(false)
        composeRule.setContent {
            if (showExplicit) {
                MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false) {
                    explicitTokens = LocalMaiThemeTokens.current
                }
            } else {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    defaultTokens = LocalMaiThemeTokens.current
                }
            }
        }

        showExplicit = true
        composeRule.waitForIdle()
        assertEquals(defaultTokens, explicitTokens)
    }

    /** MaterialTheme 的全部十五个排版角色都由排版令牌映射而来（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
    @Test
    fun materialTypographyComesFromTypeTokens() {
        var material: Typography? = null
        var tokenType: MaiTypeTokens? = null
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                tokenType = LocalMaiThemeTokens.current.type
                material = MaterialTheme.typography
            }
        }

        val type: MaiTypeTokens = checkNotNull(tokenType)
        val typography: Typography = checkNotNull(material)
        assertEquals("displayLarge", type.display, typography.displayLarge)
        assertEquals("displayMedium", type.display, typography.displayMedium)
        assertEquals("displaySmall", type.display, typography.displaySmall)
        assertEquals("headlineLarge", type.display, typography.headlineLarge)
        assertEquals("headlineMedium", type.numeric, typography.headlineMedium)
        assertEquals("headlineSmall", type.title, typography.headlineSmall)
        assertEquals("titleLarge", type.title, typography.titleLarge)
        assertEquals("titleMedium", type.subtitle, typography.titleMedium)
        assertEquals("titleSmall", type.subtitle, typography.titleSmall)
        assertEquals("bodyLarge", type.body, typography.bodyLarge)
        assertEquals("bodyMedium", type.body, typography.bodyMedium)
        assertEquals("bodySmall", type.caption, typography.bodySmall)
        assertEquals("labelLarge", type.label, typography.labelLarge)
        assertEquals("labelMedium", type.label, typography.labelMedium)
        assertEquals("labelSmall", type.caption, typography.labelSmall)
    }
}
