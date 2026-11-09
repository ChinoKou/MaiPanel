package io.github.chinokou.maipanel.core.designsystem.component

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 复选框的角色、状态描述与触摸尺寸（docs/ARCHITECTURE.md §11.4 第 3 条、§11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiCheckboxTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun checkboxHasRoleAndStateDescription() {
        val checked = mutableStateOf(true)
        composeRule.setContent {
            MaiTheme {
                MaiCheckbox(
                    checked = checked.value,
                    onCheckedChange = { value -> checked.value = value },
                    label = "自动登录",
                    modifier = Modifier.testTag("mai-checkbox"),
                )
            }
        }

        composeRule
            .onNodeWithTag("mai-checkbox")
            .assert(stateDescription(context.getString(R.string.mai_checkbox_checked)))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assertIsOn()

        composeRule.onNodeWithTag("mai-checkbox").performClick()
        assertEquals(false, checked.value)

        composeRule
            .onNodeWithTag("mai-checkbox")
            .assert(stateDescription(context.getString(R.string.mai_checkbox_unchecked)))
            .assertIsOff()
    }

    private fun stateDescription(value: String): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)
}
