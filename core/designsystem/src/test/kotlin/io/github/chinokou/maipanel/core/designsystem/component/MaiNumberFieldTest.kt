package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 数字输入只保留数字与正负号（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiNumberFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun numberFieldFiltersNonNumericInput() {
        var value: String by mutableStateOf("")
        composeRule.setContent {
            MaiTheme {
                MaiNumberField(
                    value = value,
                    onValueChange = { updated -> value = updated },
                    label = "端口",
                    modifier = Modifier.testTag("mai-number-field"),
                )
            }
        }

        composeRule.onNodeWithTag("mai-number-field").performTextReplacement("-12a3b")
        composeRule.waitForIdle()
        assertEquals("-123", value)
    }

    @Test
    fun decimalNumberFieldKeepsDecimalPoint() {
        var value: String by mutableStateOf("")
        composeRule.setContent {
            MaiTheme {
                MaiNumberField(
                    value = value,
                    onValueChange = { updated -> value = updated },
                    label = "概率",
                    modifier = Modifier.testTag("mai-number-field"),
                    allowDecimal = true,
                )
            }
        }

        composeRule.onNodeWithTag("mai-number-field").performTextReplacement("0.35a")
        composeRule.waitForIdle()
        assertEquals("0.35", value)
    }
}
