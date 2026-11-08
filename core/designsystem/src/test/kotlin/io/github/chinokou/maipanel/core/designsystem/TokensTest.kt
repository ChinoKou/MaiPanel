package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication
import io.github.chinokou.maipanel.core.designsystem.theme.MaiDarkExtendedColors
import io.github.chinokou.maipanel.core.designsystem.theme.MaiDarkScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiLightExtendedColors
import io.github.chinokou.maipanel.core.designsystem.theme.MaiLightScheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.materialSourceTypography
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiElevation
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 原版主题的取值（docs/ARCHITECTURE.md §11.4）。 */
@RunWith(AndroidJUnit4::class)
class TokensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightTokensMatchTheOriginalMapping() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, darkTheme = false, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        val color = MaiLightScheme
        val extended = MaiLightExtendedColors
        assertEquals(color.background, tokens.color.background)
        assertEquals(color.surfaceContainer, tokens.color.surface)
        assertEquals(color.surfaceVariant, tokens.color.surfaceSunken)
        assertEquals(color.onSurface, tokens.color.content)
        assertEquals(color.onSurfaceVariant, tokens.color.contentSecondary)
        assertEquals(color.onSurface.copy(alpha = 0.38f), tokens.color.contentDisabled)
        assertEquals(color.outline, tokens.color.border)
        assertEquals(color.outlineVariant, tokens.color.divider)
        assertEquals(color.primary, tokens.color.accent)
        assertEquals(color.onPrimary, tokens.color.onAccent)
        assertEquals(color.primary, tokens.color.accentText)
        assertEquals(color.primary, tokens.color.selectionIndicator)
        assertEquals(color.primary, tokens.color.primaryAction)
        assertEquals(color.onPrimary, tokens.color.onPrimaryAction)
        assertEquals(extended.danger, tokens.color.danger)
        assertEquals(color.onError, tokens.color.onDanger)
        assertEquals(extended.danger, tokens.color.dangerText)
        assertEquals(color.primary, tokens.color.focusRing)
        assertEquals(extended.success, tokens.color.success)
        assertEquals(extended.success, tokens.color.successText)
        assertEquals(extended.warning, tokens.color.warning)
        assertEquals(extended.warning, tokens.color.warningText)
        assertEquals(extended.info, tokens.color.info)
        assertEquals(extended.info, tokens.color.infoText)
        assertEquals(color.surface, tokens.color.keycap)
        assertEquals(color.surface, tokens.color.keycapSide)
        assertEquals(color.surface, tokens.color.keycapHighlight)
        assertEquals(color.surface, tokens.color.keycapHover)
        assertEquals(color.primary, tokens.color.accentSide)
        assertEquals(color.primary, tokens.color.primaryActionSide)
        assertEquals(extended.danger, tokens.color.dangerSide)
        assertEquals(color.surfaceVariant, tokens.color.screen)
        assertEquals(color.onSurface, tokens.color.screenText)
        assertEquals(color.onSurfaceVariant, tokens.color.screenTextSecondary)
        assertEquals(color.surfaceVariant, tokens.color.scope)
        assertEquals(color.onSurface, tokens.color.scopeText)
        assertEquals(color.outlineVariant, tokens.color.scopeGrid)
        assertEquals(color.outlineVariant, tokens.color.drop)
        assertEquals(color.scrim.copy(alpha = 0.32f), tokens.color.floatShadow)
        assertEquals(color.surface, tokens.color.bevelBright)
        assertEquals(color.outlineVariant, tokens.color.bevelDark)
        assertEquals(extended.domains, tokens.color.domains)
    }

    @Test
    fun darkTokensFollowTheDarkScheme() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(darkTheme = true, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        assertEquals(MaiDarkScheme.background, tokens.color.background)
        assertEquals(MaiDarkScheme.surfaceContainer, tokens.color.surface)
        assertEquals(MaiDarkScheme.surfaceVariant, tokens.color.screen)
        assertEquals(MaiDarkScheme.onSurface, tokens.color.content)
        assertEquals(MaiDarkExtendedColors.danger, tokens.color.dangerText)
        assertEquals(MaiDarkExtendedColors.domains, tokens.color.domains)
    }

    @Test
    fun spacingDepthAndElevationMatchTheTable() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        assertEquals(16.dp, tokens.spacing.page)
        assertEquals(24.dp, tokens.spacing.section)
        assertEquals(12.dp, tokens.spacing.card)
        assertEquals(8.dp, tokens.spacing.field)
        assertEquals(12.dp, tokens.spacing.listItem)
        assertEquals(8.dp, tokens.spacing.inline)

        assertEquals(1.dp, tokens.depth.lineWidth)
        assertEquals(8.dp, tokens.depth.cornerSmall)
        assertEquals(12.dp, tokens.depth.cornerMedium)
        assertEquals(16.dp, tokens.depth.cornerLarge)
        assertEquals(24.dp, tokens.depth.cornerExtraLarge)
        assertEquals(50, tokens.depth.pillPercent)
        assertEquals(0.dp, tokens.depth.keycapDepth)
        assertEquals(0.dp, tokens.depth.keycapPressedDepth)
        assertEquals(0.dp, tokens.depth.pressOffset)
        assertEquals(0.dp, tokens.depth.floatDepth)
        assertEquals(0.dp, tokens.depth.screenInset)
        assertEquals(1.dp, tokens.depth.elevationCard)
        assertEquals(3.dp, tokens.depth.elevationSheet)
        assertEquals(6.dp, tokens.depth.elevationDialog)
        assertEquals(2.dp, tokens.depth.elevationPressed)
        assertNull(tokens.texture)
    }

    @Test
    fun typographyFollowsMaterialRoles() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        val typography = materialSourceTypography
        assertNull(tokens.type.latin)
        assertEquals(FontFamily.Monospace, tokens.type.mono)
        assertEquals(typography.headlineLarge, tokens.type.display)
        assertEquals(typography.titleLarge, tokens.type.title)
        assertEquals(typography.titleMedium, tokens.type.subtitle)
        assertEquals(typography.bodyMedium, tokens.type.body)
        assertEquals(typography.labelSmall, tokens.type.caption)
        assertEquals(typography.labelLarge, tokens.type.label)
        assertEquals(typography.bodyMedium.copy(fontFeatureSettings = "tnum"), tokens.type.number)
        assertEquals(typography.headlineMedium.copy(fontFeatureSettings = "tnum"), tokens.type.numeric)
        assertEquals(typography.bodySmall.copy(fontFamily = FontFamily.Monospace), tokens.type.code)
    }

    @Test
    fun feedbackUsesRipple() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        assertEquals(MaiIndication.Ripple, tokens.feedback.indication)
        assertTrue(tokens.feedback.rippleEnabled)
    }

    @Test
    fun accessObjectsReadTheTokens() {
        var background: androidx.compose.ui.graphics.Color? = null
        var surfaceVariant: androidx.compose.ui.graphics.Color? = null
        var page: androidx.compose.ui.unit.Dp? = null
        var title: androidx.compose.ui.text.TextStyle? = null
        var short: Int? = null
        var card: androidx.compose.ui.unit.Dp? = null
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
                background = MaiColor.background
                surfaceVariant = MaiColor.surfaceVariant
                page = MaiSpacing.page
                title = MaiTypography.title
                short = MaiMotion.short
                card = MaiElevation.card
            }
        }

        assertEquals(tokens.color.background, background)
        assertEquals(tokens.color.surfaceSunken, surfaceVariant)
        assertEquals(tokens.spacing.page, page)
        assertEquals(tokens.type.title, title)
        assertEquals(tokens.motion.shortMillis, short)
        assertEquals(tokens.depth.elevationCard, card)
        assertEquals(46.dp, MaiSize.control)
        assertEquals(36.dp, MaiSize.controlSmall)
        assertEquals(30.dp, MaiSize.controlExtraSmall)
        assertEquals(52.dp, MaiSize.controlLarge)
        assertEquals(58.dp, MaiSize.navKeycap)
        assertEquals(48.dp, MaiSize.touchTarget)
    }

    @Test
    fun materialSchemeComesFromTokens() {
        lateinit var tokens: MaiThemeTokens
        var materialBackground: androidx.compose.ui.graphics.Color? = null
        var materialMediumShape: androidx.compose.ui.graphics.Shape? = null
        var cardShape: androidx.compose.ui.graphics.Shape? = null
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
                materialBackground = MaterialTheme.colorScheme.background
                materialMediumShape = MaterialTheme.shapes.medium
                cardShape = MaiShape.card
            }
        }

        assertEquals(tokens.color.background, materialBackground)
        assertEquals(MaiLightScheme.background, materialBackground)
        assertEquals(cardShape, materialMediumShape)
    }

    @Test
    fun themeStateIsImmutableAcrossReads() {
        var first: MaiThemeTokens? = null
        var second: MaiThemeTokens? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                first = LocalMaiThemeTokens.current
                second = LocalMaiThemeTokens.current
            }
        }

        assertSame(first, second)
    }
}
