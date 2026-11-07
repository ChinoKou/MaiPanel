package io.github.chinokou.maipanel.platform.diagnostics

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.diagnostics.BenchmarkReportCodec
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class BenchmarkReportExportTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val codec = BenchmarkReportCodec()
    private val report = BenchmarkReport("export-1", 1L, BenchmarkConfig(), BenchmarkStatus.Completed)

    @Test
    fun clipboardJsonAndReadableComeFromTheSameReport() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val exporter = AndroidBenchmarkReportExporter(context, codec, FakeAppDispatchers(dispatcher, dispatcher))
            val clipboard: ClipboardManager = requireNotNull(context.getSystemService(ClipboardManager::class.java))
            exporter.copy(report, BenchmarkReportFormat.Json)
            val json: String = requireNotNull(clipboard.primaryClip).getItemAt(0).text.toString()
            assertEquals(codec.clipboardJson(report), json)
            assertTrue(requireNotNull(LocalJson.parseToJsonElement(json).jsonObject["rawFramesOmitted"]).jsonPrimitive.boolean)
            exporter.copy(report, BenchmarkReportFormat.Readable)
            assertEquals(codec.readable(report), requireNotNull(clipboard.primaryClip).getItemAt(0).text.toString())
        }

    @Test
    fun sharingProviderOnlyExposesDedicatedCacheDirectory() {
        // API 29 使用 int flags 重载，ProviderInfo 取值后立即显式收窄。
        @Suppress("DEPRECATION")
        val provider =
            requireNotNull(
                context.packageManager.resolveContentProvider(
                    "${context.packageName}.diagnostics.files",
                    PackageManager.GET_META_DATA,
                ),
            )
        assertFalse(provider.exported)
        assertTrue(provider.grantUriPermissions)
        assertEquals(R.xml.diagnostics_file_paths, requireNotNull(provider.metaData).getInt("android.support.FILE_PROVIDER_PATHS"))
        val entries: MutableList<Pair<String, String>> = mutableListOf()
        context.resources.getXml(R.xml.diagnostics_file_paths).use { parser ->
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name != "paths") {
                    entries += requireNotNull(parser.name) to requireNotNull(parser.getAttributeValue(null, "path"))
                }
                parser.next()
            }
        }
        assertEquals(listOf("cache-path" to "diagnostics-export/"), entries)
    }
}
