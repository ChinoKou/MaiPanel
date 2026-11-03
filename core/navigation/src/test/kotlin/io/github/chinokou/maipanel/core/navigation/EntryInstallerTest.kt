package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** entry builder 的 multibinding 注册（docs/ARCHITECTURE.md §10.3 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class EntryInstallerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun twoInstallersRegisterTheirKeys() {
        val installers: List<EntryInstaller> =
            listOf(
                EntryInstaller { scope ->
                    scope.destination<Home> { Text(text = "Home 内容") }
                },
                EntryInstaller { scope ->
                    scope.destination<Detail> { key -> Text(text = "Detail ${key.id}") }
                },
            )
        val provider: (NavKey) -> NavEntry<NavKey> =
            entryProvider<NavKey> {
                installers.forEach { installer -> installer.install(this) }
            }

        composeRule.setContent {
            provider(Home).Content()
            provider(Detail("1")).Content()
        }

        composeRule.onNodeWithText("Home 内容").assertIsDisplayed()
        composeRule.onNodeWithText("Detail 1").assertIsDisplayed()
    }
}
