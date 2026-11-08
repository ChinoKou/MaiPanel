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

/**
 * 主题风格字段的读取与写入（docs/ARCHITECTURE.md §8、§11.4）。
 *
 * 缺省 themeStyle 与非法 themeStyle 都回退到 `AppPreferences` 的同一个默认值，缺省风格因此是千禧；
 * 非法值记入 `invalidFields`，其余字段照常读取；显式给出的有效风格照原样读取。
 */
class PreferencesDocumentTest {
    @Test
    fun fileWithoutThemeStyleTakesTheDefault() {
        val document: PreferencesDocument = decode(DOCUMENT_WITHOUT_THEME_STYLE)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Millennium, read.preferences.themeStyle)
        assertFalse(read.invalidFields.contains("themeStyle"))
        assertEquals(ThemeMode.Dark, read.preferences.themeMode, "其余字段照常读取")
        assertEquals(false, read.preferences.dynamicColor)
        assertEquals(listOf("system"), read.preferences.homeModuleIds)
    }

    @Test
    fun invalidThemeStyleOnlyAffectsThatField() {
        val document: PreferencesDocument = decode(DOCUMENT_WITH_INVALID_THEME_STYLE)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Millennium, read.preferences.themeStyle)
        assertTrue(read.invalidFields.contains("themeStyle"))
        assertEquals(ThemeMode.Light, read.preferences.themeMode, "其余字段照常读取")
        assertEquals(true, read.preferences.appLockEnabled)
        assertEquals(Duration.ofSeconds(300), read.preferences.appLockTimeout)
        assertEquals(listOf("chat", "journal"), read.preferences.navModuleIds)
    }

    @Test
    fun explicitValidThemeStyleIsRead() {
        val original: PreferencesRead = decode(DOCUMENT_WITH_ORIGINAL_THEME_STYLE).toPreferences()
        assertEquals(ThemeStyle.Original, original.preferences.themeStyle, "显式原版风格照原样读取")
        assertFalse(original.invalidFields.contains("themeStyle"))
        assertEquals(ThemeMode.System, original.preferences.themeMode, "其余字段照常读取")

        val millennium: PreferencesRead = decode(DOCUMENT_WITH_MILLENNIUM_THEME_STYLE).toPreferences()
        assertEquals(ThemeStyle.Millennium, millennium.preferences.themeStyle, "显式千禧风格照原样读取")
        assertFalse(millennium.invalidFields.contains("themeStyle"))
    }

    @Test
    fun themeStyleRoundTripsAsAString() {
        val preferences: AppPreferences = AppPreferences(themeStyle = ThemeStyle.Original)

        val document: PreferencesDocument = preferences.toDocument()
        assertEquals("original", document.themeStyle)
        assertEquals(PREFERENCES_DOCUMENT_VERSION, document.version)

        val read: PreferencesRead = document.toPreferences()
        assertEquals(ThemeStyle.Original, read.preferences.themeStyle)
        assertEquals(preferences, read.preferences)
    }

    @Test
    fun defaultPreferencesWriteMillennium() {
        val document: PreferencesDocument = AppPreferences().toDocument()

        assertEquals("millennium", document.themeStyle, "缺省风格写入千禧")
        assertEquals(ThemeStyle.Millennium, document.toPreferences().preferences.themeStyle)
    }

    @Test
    fun documentVersionStaysThreeWithoutANewMigration() {
        assertEquals(3, PREFERENCES_DOCUMENT_VERSION)
        val document: PreferencesDocument = AppPreferences().toDocument()
        assertEquals(3, document.version)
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

        private val DOCUMENT_WITH_ORIGINAL_THEME_STYLE: String =
            """
            {
              "version": 3,
              "themeMode": "system",
              "themeStyle": "original"
            }
            """.trimIndent()

        private val DOCUMENT_WITH_MILLENNIUM_THEME_STYLE: String =
            """
            {
              "version": 3,
              "themeMode": "system",
              "themeStyle": "millennium"
            }
            """.trimIndent()

        private val VERSION_THREE_DOCUMENT: String =
            """
            {
              "version": 3,
              "themeMode": "system",
              "themeStyle": "original"
            }
            """.trimIndent()
    }
}
