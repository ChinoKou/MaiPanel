package io.github.chinokou.maipanel.core.data.preferences

import io.github.chinokou.maipanel.core.data.LocalJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 主题风格字段的读取与写入（docs/ARCHITECTURE.md §8）。 */
class PreferencesDocumentTest {
    @Test
    fun fileWithoutThemeStyleTakesTheDefault() {
        val document: PreferencesDocument = decode(DOCUMENT_WITHOUT_THEME_STYLE)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Original, read.preferences.themeStyle)
        assertFalse(read.invalidFields.contains("themeStyle"))
        assertEquals(ThemeMode.Dark, read.preferences.themeMode, "其余字段照常读取")
        assertEquals(false, read.preferences.dynamicColor)
        assertEquals(listOf("system"), read.preferences.homeModuleIds)
    }

    @Test
    fun invalidThemeStyleOnlyAffectsThatField() {
        val document: PreferencesDocument = decode(DOCUMENT_WITH_INVALID_THEME_STYLE)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Original, read.preferences.themeStyle)
        assertTrue(read.invalidFields.contains("themeStyle"))
        assertEquals(ThemeMode.Light, read.preferences.themeMode, "其余字段照常读取")
        assertEquals(true, read.preferences.appLockEnabled)
        assertEquals(Duration.ofSeconds(300), read.preferences.appLockTimeout)
        assertEquals(listOf("chat", "journal"), read.preferences.navModuleIds)
    }

    @Test
    fun themeStyleRoundTripsAsAString() {
        val preferences: AppPreferences = AppPreferences(themeStyle = ThemeStyle.Millennium)

        val document: PreferencesDocument = preferences.toDocument()
        assertEquals("millennium", document.themeStyle)
        assertEquals(PREFERENCES_DOCUMENT_VERSION, document.version)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Millennium, read.preferences.themeStyle)
        assertEquals(preferences, read.preferences)
    }

    @Test
    fun documentVersionStaysThreeWithoutANewMigration() {
        assertEquals(3, PREFERENCES_DOCUMENT_VERSION)
        val document: PreferencesDocument = AppPreferences().toDocument()
        assertEquals(3, document.version)
        assertEquals("original", document.themeStyle)
        val migrated: JsonObject = migratePreferences(LocalJson.parseToJsonElement(VERSION_THREE_DOCUMENT).jsonObject)
        assertEquals(3, (migrated["version"] as kotlinx.serialization.json.JsonPrimitive).content.toInt())
    }

    private fun decode(text: String): PreferencesDocument =
        LocalJson.decodeFromJsonElement(PreferencesDocument.serializer(), LocalJson.parseToJsonElement(text).jsonObject)

    private companion object {
        private val DOCUMENT_WITHOUT_THEME_STYLE: String =
            """
            {
              "version": 3,
              "themeMode": "dark",
              "dynamicColor": false,
              "homeModuleIds": ["system"]
            }
            """.trimIndent()

        private val DOCUMENT_WITH_INVALID_THEME_STYLE: String =
            """
            {
              "version": 3,
              "themeMode": "light",
              "themeStyle": "neon",
              "appLockEnabled": true,
              "appLockTimeoutSeconds": 300,
              "navModuleIds": ["chat", "journal"]
            }
            """.trimIndent()

        private val VERSION_THREE_DOCUMENT: String =
            """
            {
              "version": 3,
              "themeMode": "system"
            }
            """.trimIndent()
    }
}
