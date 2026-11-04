package io.github.chinokou.maipanel

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/**
 * 备份规则（docs/ARCHITECTURE.md §8）。
 *
 * 两个规则文件用 Android 的 `XmlPullParser` 解析：`data_extraction_rules.xml` 的 `cloud-backup` 与
 * `device-transfer` 两段都只包含参与备份的两个文件；`backup_rules.xml` 同样只包含这两个文件。
 */
@RunWith(AndroidJUnit4::class)
class BackupRulesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun backupRulesIncludeOnlyProfileAndPreferences() {
        val includes: List<Pair<String, String>> = includesOf(R.xml.backup_rules, SECTION_NONE)
        assertEquals(EXPECTED_INCLUDES, includes)
    }

    @Test
    fun dataExtractionRulesIncludeOnlyProfileAndPreferencesInBothSections() {
        assertEquals(EXPECTED_INCLUDES, includesOf(R.xml.data_extraction_rules, CLOUD_BACKUP))
        assertEquals(EXPECTED_INCLUDES, includesOf(R.xml.data_extraction_rules, DEVICE_TRANSFER))
    }

    private fun includesOf(
        resourceId: Int,
        section: String,
    ): List<Pair<String, String>> {
        val parser: XmlResourceParser = context.resources.getXml(resourceId)
        val includes: MutableList<Pair<String, String>> = mutableListOf()
        var currentSection: String? = null
        try {
            var event: Int = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            CLOUD_BACKUP, DEVICE_TRANSFER -> {
                                currentSection = parser.name
                            }

                            INCLUDE -> {
                                val inRequestedSection: Boolean = section == SECTION_NONE || currentSection == section
                                if (inRequestedSection) {
                                    includes +=
                                        parser.getAttributeValue(null, DOMAIN) to parser.getAttributeValue(null, PATH)
                                }
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        return includes
    }

    private companion object {
        private const val SECTION_NONE: String = "none"
        private const val CLOUD_BACKUP: String = "cloud-backup"
        private const val DEVICE_TRANSFER: String = "device-transfer"
        private const val INCLUDE: String = "include"
        private const val DOMAIN: String = "domain"
        private const val PATH: String = "path"
        private val EXPECTED_INCLUDES: List<Pair<String, String>> =
            listOf(
                "file" to "datastore/profiles.json",
                "file" to "datastore/preferences.json",
            )
    }
}
