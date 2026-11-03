package io.github.chinokou.maipanel.core.ui.risk

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 风险确认流程（docs/ARCHITECTURE.md §11.7）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class RiskConfirmationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setConfirmation(gate: FakeUnlockGate): RiskConfirmation {
        var captured: RiskConfirmation? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides gate) {
                MaiTheme(dynamicColor = false) {
                    val confirmation: RiskConfirmation = rememberRiskConfirmation()
                    captured = confirmation
                    confirmation.Host()
                }
            }
        }
        composeRule.waitForIdle()
        return checkNotNull(captured)
    }

    private fun action(level: MaiRiskLevel): RiskAction =
        RiskAction(
            level = level,
            title = "删除记录",
            summary = "删除后无法撤销。",
            confirmLabel = "删除",
        )

    private fun clickConfirm(label: String) {
        composeRule
            .onAllNodes(
                hasText(label) and
                    hasClickAction() and
                    SemanticsMatcher.keyNotDefined(SemanticsProperties.EditableText),
            ).onFirst()
            .performClick()
    }

    @Test
    fun readOnlyExecutesImmediately() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        val confirmation: RiskConfirmation = setConfirmation(gate)
        var confirmed: Int = 0

        composeRule.runOnIdle { confirmation.request(action(MaiRiskLevel.ReadOnly)) { confirmed++ } }
        composeRule.waitForIdle()

        assertEquals(1, confirmed)
        assertEquals(0, gate.calls)
        assertEquals(0, composeRule.onAllNodesWithText("删除记录").fetchSemanticsNodes().size)
    }

    @Test
    fun reversibleExecutesImmediately() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        val confirmation: RiskConfirmation = setConfirmation(gate)
        var confirmed: Int = 0

        composeRule.runOnIdle { confirmation.request(action(MaiRiskLevel.Reversible)) { confirmed++ } }
        composeRule.waitForIdle()

        assertEquals(1, confirmed)
        assertEquals(0, gate.calls)
        assertEquals(0, composeRule.onAllNodesWithText("删除记录").fetchSemanticsNodes().size)
    }

    @Test
    fun irreversibleShowsPanelAndConfirms() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        val confirmation: RiskConfirmation = setConfirmation(gate)
        var confirmed: Int = 0

        composeRule.runOnIdle { confirmation.request(action(MaiRiskLevel.Irreversible)) { confirmed++ } }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("删除记录").assertExists()
        assertEquals(0, gate.calls)
        clickConfirm("删除")
        composeRule.waitForIdle()
        assertEquals(1, confirmed)
    }

    @Test
    fun destructiveRequiresUnlockBeforePanel() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = false)
        val confirmation: RiskConfirmation = setConfirmation(gate)
        var confirmed: Int = 0

        composeRule.runOnIdle { confirmation.request(action(MaiRiskLevel.Destructive)) { confirmed++ } }
        composeRule.waitForIdle()

        assertEquals(1, gate.calls)
        assertEquals(0, confirmed)
        assertEquals(0, composeRule.onAllNodesWithText("删除记录").fetchSemanticsNodes().size)
    }

    @Test
    fun destructiveShowsTextConfirmationAfterUnlock() {
        val gate: FakeUnlockGate = FakeUnlockGate(result = true)
        val confirmation: RiskConfirmation = setConfirmation(gate)
        var confirmed: Int = 0

        composeRule.runOnIdle { confirmation.request(action(MaiRiskLevel.Destructive)) { confirmed++ } }
        composeRule.waitForIdle()

        assertEquals(1, gate.calls)
        composeRule.onNodeWithText("删除记录").assertExists()
        // 要求输入确认文字：确认按钮在输入前不可用。
        composeRule.onAllNodes(hasClickAction() and isNotEnabled()).onFirst().assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction()).performTextInput("删除")
        composeRule.waitForIdle()
        clickConfirm("删除")
        composeRule.waitForIdle()
        assertEquals(1, confirmed)
    }
}
