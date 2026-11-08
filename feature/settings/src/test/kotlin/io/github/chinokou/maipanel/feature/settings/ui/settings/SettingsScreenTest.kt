package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * 设置页的语义与导航回调（docs/ARCHITECTURE.md §11.7、§11.9）。
 *
 * 打开应用锁的两条路径由页面承担：解锁入口成功后才写开关，失败时开关保持关闭并说明。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var enableCalls: Int = 0

    private var disableCalls: Int = 0

    private var navigated: Destination? = null

    @Test
    fun successfulUnlockEnablesLock() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        setScreen(gate = gate, initialState = SettingsTestData.state(appLockEnabled = false))

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).performClick()
        composeRule.waitForIdle()

        assertEquals(1, gate.calls)
        assertEquals(1, enableCalls)
        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).assertIsOn()
    }

    @Test
    fun failedUnlockKeepsLockOffAndExplains() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = false)
        setScreen(gate = gate, initialState = SettingsTestData.state(appLockEnabled = false))

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).performClick()
        composeRule.waitForIdle()

        assertEquals(1, gate.calls)
        assertEquals(0, enableCalls)
        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).assertIsOff()
        composeRule.onNodeWithTag(SettingsTestTags.UNLOCK_FAILED).assertIsDisplayed()
    }

    @Test
    fun disablingLockDoesNotAskForUnlock() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        setScreen(gate = gate, initialState = SettingsTestData.state(appLockEnabled = true))

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).performClick()
        composeRule.waitForIdle()

        assertEquals(0, gate.calls, "关闭应用锁是可撤销写入，不要求解锁")
        assertEquals(1, disableCalls)
        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).assertIsOff()
    }

    @Test
    fun noCredentialDisablesSwitchWithReason() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        setScreen(
            gate = gate,
            initialState =
                SettingsTestData.state(
                    appLockEnabled = false,
                    lockAvailability = LockAvailability.NoCredential,
                ),
        )

        composeRule
            .onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH)
            .assertIsNotEnabled()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "已关闭；设备上没有可用的锁屏或生物识别，无法启用应用锁。",
                ),
            )
        composeRule.onNodeWithText("设备上没有可用的锁屏或生物识别，无法启用应用锁。").assertIsDisplayed()

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).performClick()
        composeRule.waitForIdle()

        assertEquals(0, gate.calls, "开关不可用时点击不发起解锁")
    }

    @Test
    fun unknownAvailabilityKeepsSwitchUsable() {
        setScreen(
            gate = FakeUnlockGate(result = true),
            initialState =
                SettingsTestData.state(
                    appLockEnabled = false,
                    lockAvailability = LockAvailability.Unknown,
                ),
        )

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_SWITCH).assertIsEnabled().assertIsOff()
    }

    @Test
    fun selectionsAnnounceCurrentValue() {
        setScreen(
            gate = FakeUnlockGate(result = true),
            initialState =
                SettingsTestData.state(
                    localeTags = listOf("zh-CN"),
                    appLockTimeout = AppLockTimeouts.thirtySeconds,
                ),
        )

        composeRule
            .onNodeWithTag(SettingsTestTags.LANGUAGE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "简体中文"))
        composeRule
            .onNodeWithTag(SettingsTestTags.LOCK_TIMEOUT)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "30 秒"))
    }

    @Test
    fun themeSelectionWritesMode() {
        val state: MutableState<SettingsUiState> = setScreen(gate = FakeUnlockGate(result = true))

        composeRule.onNodeWithText("深色").performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeMode.Dark, state.value.themeMode)
    }

    @Test
    fun themeStyleSelectionWritesStyle() {
        val state: MutableState<SettingsUiState> = setScreen(gate = FakeUnlockGate(result = true))

        composeRule.onNodeWithText("千禧").performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeStyle.Millennium, state.value.themeStyle)
    }

    @Test
    fun millenniumDisablesDynamicColorWithHint() {
        setScreen(
            gate = FakeUnlockGate(result = true),
            initialState = SettingsTestData.state(themeStyle = ThemeStyle.Millennium),
        )

        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH).assertIsNotEnabled()
        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_HINT).assertIsDisplayed()
        composeRule.onNodeWithText("千禧主题使用固定色板，动态色彩不可用。").assertIsDisplayed()
    }

    @Test
    fun originalStyleKeepsDynamicColorAvailable() {
        setScreen(gate = FakeUnlockGate(result = true))

        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH).assertIsEnabled()
        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_HINT).assertDoesNotExist()
    }

    @Test
    fun highContrastHintIsShownInBothStyles() {
        setScreen(gate = FakeUnlockGate(result = true))
        composeRule.onNodeWithTag(SettingsTestTags.HIGH_CONTRAST_HINT).assertIsDisplayed()

        composeRule.onNodeWithText("千禧").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(SettingsTestTags.HIGH_CONTRAST_HINT).assertIsDisplayed()
    }

    @Test
    fun instanceManagementIsNotOnSettings() {
        setScreen(gate = FakeUnlockGate(result = true))

        assertEquals(
            0,
            composeRule.onAllNodesWithTag(SettingsTestTags.INSTANCE_ROW).fetchSemanticsNodes().size,
            "实例管理由应用菜单进入，设置页不再重复入口",
        )
    }

    @Test
    fun aboutIsNotOnSettings() {
        setScreen(gate = FakeUnlockGate(result = true))

        assertEquals(
            0,
            composeRule.onAllNodesWithTag(SettingsTestTags.ABOUT_ROW).fetchSemanticsNodes().size,
            "关于由应用菜单进入，设置页不再重复入口",
        )
    }

    @Test
    fun developerToolsSectionIsShown() {
        setScreen(gate = FakeUnlockGate(result = true))

        composeRule.onAllNodesWithText("开发者工具").onFirst().assertIsDisplayed()
    }

    @Test
    fun applicationAndWidgetEntrancesDoNotExist() {
        setScreen(gate = FakeUnlockGate(result = true))

        assertEquals(
            0,
            composeRule.onAllNodesWithTag("settings-modules").fetchSemanticsNodes().size,
            "设置页没有应用入口",
        )
        listOf("全部应用", "首页应用", "编辑小组件", "全部模块", "首页与模块").forEach { label ->
            assertEquals(
                0,
                composeRule.onAllNodesWithText(label).fetchSemanticsNodes().size,
                "设置页不出现$label",
            )
        }
    }

    private fun setScreen(
        gate: FakeUnlockGate,
        initialState: SettingsUiState = SettingsTestData.state(),
    ): MutableState<SettingsUiState> {
        val state: MutableState<SettingsUiState> = mutableStateOf(initialState)
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides gate) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    SettingsScreen(
                        state = state.value,
                        callbacks =
                            SettingsCallbacks(
                                onThemeModeChange = { mode -> state.value = state.value.copy(themeMode = mode) },
                                onThemeStyleChange = { style -> state.value = state.value.copy(themeStyle = style) },
                                onDynamicColorChange = { enabled ->
                                    state.value = state.value.copy(dynamicColor = enabled)
                                },
                                onLocaleChange = {},
                                onEnableLock = {
                                    enableCalls += 1
                                    state.value = state.value.copy(appLockEnabled = true)
                                },
                                onDisableLock = {
                                    disableCalls += 1
                                    state.value = state.value.copy(appLockEnabled = false)
                                },
                                onLockTimeoutChange = { timeout ->
                                    state.value = state.value.copy(appLockTimeout = timeout)
                                },
                                onNavigate = { destination -> navigated = destination },
                            ),
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return state
    }
}
