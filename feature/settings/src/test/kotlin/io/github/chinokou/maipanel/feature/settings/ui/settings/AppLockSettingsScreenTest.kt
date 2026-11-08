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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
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
 * 应用锁页的开关与锁定时长（docs/ARCHITECTURE.md §11.7、§11.9）。
 *
 * 打开应用锁的两条路径由页面承担：解锁入口成功后才写开关，失败时开关保持关闭并说明。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class AppLockSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var enableCalls: Int = 0

    private var disableCalls: Int = 0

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
    fun timeoutSelectAnnouncesCurrentValue() {
        setScreen(
            gate = FakeUnlockGate(result = true),
            initialState = SettingsTestData.state(appLockTimeout = AppLockTimeouts.thirtySeconds),
        )

        composeRule
            .onNodeWithTag(SettingsTestTags.LOCK_TIMEOUT)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "30 秒"))
    }

    private fun setScreen(
        gate: FakeUnlockGate,
        initialState: SettingsUiState = SettingsTestData.state(),
    ): MutableState<SettingsUiState> {
        val state: MutableState<SettingsUiState> = mutableStateOf(initialState)
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides gate) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    AppLockSettingsScreen(
                        state = state.value,
                        callbacks =
                            AppLockSettingsCallbacks(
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
