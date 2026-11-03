package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 窗格与浮层 metadata（docs/ARCHITECTURE.md §10.3 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MetadataTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun listAndDetailMetadataBuildScene() {
        val listMetadata: EntryMetadata = MaiPanes.list(sceneKey = "records")
        val detailMetadata: EntryMetadata = MaiPanes.detail(sceneKey = "records")

        assertTrue(listMetadata.values.isNotEmpty())
        assertTrue(detailMetadata.values.isNotEmpty())
        assertTrue((listMetadata + detailMetadata).values.isNotEmpty())

        composeRule.setContent {
            val provider =
                entryProvider<NavKey> {
                    entry<Home>(metadata = listMetadata.values) { Text(text = "列表内容") }
                    entry<Detail>(metadata = detailMetadata.values) { key -> Text(text = "详情 ${key.id}") }
                }
            NavDisplay(
                backStack = rememberNavBackStack(Home, Detail("1")),
                sceneStrategies = rememberMaiSceneStrategies(),
                onBack = {},
                entryProvider = provider,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("列表内容").assertIsDisplayed()
        composeRule.onNodeWithText("详情 1").assertIsDisplayed()
    }

    @Test
    fun dialogMetadataCarriesDialogProperties() {
        val secure: EntryMetadata = MaiOverlays.dialog(secure = true)
        val inherit: EntryMetadata = MaiOverlays.dialog()

        val secureProperties: DialogProperties =
            secure.values.values
                .filterIsInstance<DialogProperties>()
                .single()
        val inheritProperties: DialogProperties =
            inherit.values.values
                .filterIsInstance<DialogProperties>()
                .single()
        assertEquals(SecureFlagPolicy.SecureOn, secureProperties.securePolicy)
        assertEquals(SecureFlagPolicy.Inherit, inheritProperties.securePolicy)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun bottomSheetMetadataCarriesModalSheetProperties() {
        val sheet: EntryMetadata = MaiOverlays.bottomSheet()
        val secureSheet: EntryMetadata = MaiOverlays.bottomSheet(secure = true)

        assertTrue(sheet.values.isNotEmpty())
        assertTrue(secureSheet.values.isNotEmpty())
        assertTrue(sheet.values != secureSheet.values)

        val properties: ModalBottomSheetProperties =
            sheet.values.values
                .filterIsInstance<ModalBottomSheetProperties>()
                .single()
        val secureProperties: ModalBottomSheetProperties =
            secureSheet.values.values
                .filterIsInstance<ModalBottomSheetProperties>()
                .single()
        assertEquals(SecureFlagPolicy.Inherit, properties.securePolicy)
        assertEquals(SecureFlagPolicy.SecureOn, secureProperties.securePolicy)
    }
}
