package io.github.chinokou.maipanel

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 开源许可清单完整性校验（docs/ARCHITECTURE.md §11.5）。
 *
 * 读取 AboutLibraries 插件针对 debug 变体导出的 `aboutlibraries.json`，核对全部运行时库、原生网络组件与
 * 自定义形象/字体/图标条目均带有效协议名称与非空协议全文。
 */
class LicenseTest {
    private val aboutLibrariesJson: File =
        File(
            checkNotNull(System.getProperty("maipanel.aboutLibrariesJson")) {
                "缺少 maipanel.aboutLibrariesJson 系统属性"
            },
        )

    private val rootDir: File =
        File(
            checkNotNull(System.getProperty("maipanel.rootDir")) {
                "缺少 maipanel.rootDir 系统属性"
            },
        )

    private fun parseCatalog(): JsonObject {
        assertTrue("AboutLibraries 导出文件不存在：${aboutLibrariesJson.path}", aboutLibrariesJson.isFile)
        val jsonText: String = aboutLibrariesJson.readText()
        assertTrue("AboutLibraries 导出文件为空", jsonText.isNotBlank())
        return Json.parseToJsonElement(jsonText).jsonObject
    }

    @Test
    fun exportedCatalogContainsRuntimeAndCustomEntriesWithFullLicenseText() {
        val root: JsonObject = parseCatalog()
        val libraries: JsonArray = checkNotNull(root["libraries"]).jsonArray
        val licenses: JsonObject = checkNotNull(root["licenses"]).jsonObject

        assertTrue("开源许可清单不能为空", libraries.isNotEmpty())
        assertTrue(
            "清单应包含运行时第三方依赖库",
            libraries.any { element ->
                val uniqueId: String =
                    element.jsonObject["uniqueId"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                uniqueId.isNotEmpty() && !uniqueId.startsWith("maipanel.")
            },
        )

        libraries.forEach { element: JsonElement ->
            val library: JsonObject = element.jsonObject
            val uniqueId: String = library["uniqueId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val declaredLicenses: JsonArray = library["licenses"]?.jsonArray ?: JsonArray(emptyList())
            assertFalse("条目 $uniqueId 未声明开源协议", declaredLicenses.isEmpty())
            declaredLicenses.forEach { licenseRef ->
                val hash: String = licenseRef.jsonPrimitive.content
                val licenseObj: JsonObject? = licenses[hash]?.jsonObject
                assertNotNull("条目 $uniqueId 引用的协议键 $hash 缺失", licenseObj)
                val name: String =
                    licenseObj
                        ?.get("name")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                val content: String =
                    licenseObj
                        ?.get("content")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                assertTrue("条目 $uniqueId 的协议名称不能为空", name.isNotBlank())
                assertTrue("条目 $uniqueId（$name）缺少协议正文", content.isNotBlank())
            }
        }
    }

    @Test
    fun requiredCustomAssetsAndNativeComponentsAreRegistered() {
        val root: JsonObject = parseCatalog()
        val libraries: Map<String, JsonObject> =
            checkNotNull(root["libraries"])
                .jsonArray
                .map { element -> element.jsonObject }
                .associateBy { obj -> obj["uniqueId"]?.jsonPrimitive?.contentOrNull.orEmpty() }

        val expectedIds: List<String> =
            listOf(
                "maipanel.asset:maibot-character",
                "maipanel.native:easytier-android-jni",
                "maipanel.font:departure-mono",
                "maipanel.font:jetbrains-mono",
                "maipanel.icon:lucide",
            )
        expectedIds.forEach { id ->
            assertNotNull("缺少自定义开源许可条目：$id", libraries[id])
        }

        val character: JsonObject = checkNotNull(libraries["maipanel.asset:maibot-character"])
        val characterDesc: String = character["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        assertTrue("麦麦形象条目应声明来自 MaiBot 项目团队", characterDesc.contains("MaiBot"))

        val easytier: JsonObject = checkNotNull(libraries["maipanel.native:easytier-android-jni"])
        val easytierVersion: String = easytier["artifactVersion"]?.jsonPrimitive?.contentOrNull.orEmpty()
        assertTrue("EasyTier 条目版本号应为 2.7.1", easytierVersion == "2.7.1")
    }

    @Test
    fun rootThirdPartyNoticesMatchesCustomAboutLibrariesDefinitions() {
        val noticesFile: File = File(rootDir, "THIRD_PARTY_NOTICES.md")
        assertTrue("根目录缺少 THIRD_PARTY_NOTICES.md", noticesFile.isFile)
        val noticesText: String = noticesFile.readText().replace("\r\n", "\n")

        val customRoot: File = File(rootDir, "app/config/aboutlibraries")
        val libraryFiles: List<File> =
            checkNotNull(File(customRoot, "libraries").listFiles { file -> file.extension == "json" })
                .sortedBy { file -> file.name }
        assertTrue("app/config/aboutlibraries/libraries 不能为空", libraryFiles.isNotEmpty())

        val licenseByHash: Map<String, JsonObject> =
            checkNotNull(File(customRoot, "licenses").listFiles { file -> file.extension == "json" })
                .map { file -> Json.parseToJsonElement(file.readText()).jsonObject }
                .associateBy { obj -> checkNotNull(obj["hash"]?.jsonPrimitive?.contentOrNull) }

        libraryFiles.forEach { file ->
            val lib: JsonObject = Json.parseToJsonElement(file.readText()).jsonObject
            val name: String = checkNotNull(lib["name"]?.jsonPrimitive?.contentOrNull)
            val version: String = checkNotNull(lib["artifactVersion"]?.jsonPrimitive?.contentOrNull)
            val website: String = checkNotNull(lib["website"]?.jsonPrimitive?.contentOrNull)
            assertTrue("THIRD_PARTY_NOTICES.md 缺少条目名称：$name", noticesText.contains(name))
            assertTrue("THIRD_PARTY_NOTICES.md 缺少条目版本：$name ($version)", noticesText.contains(version))
            assertTrue("THIRD_PARTY_NOTICES.md 缺少上游链接：$website", noticesText.contains(website))

            val licenseHashes: JsonArray = checkNotNull(lib["licenses"]).jsonArray
            licenseHashes.forEach { hashElement ->
                val hash: String = hashElement.jsonPrimitive.content
                val licenseObj: JsonObject = checkNotNull(licenseByHash[hash]) { "缺少许可定义：$hash" }
                val licenseContent: String =
                    checkNotNull(licenseObj["content"]?.jsonPrimitive?.contentOrNull)
                        .replace("\r\n", "\n")
                assertTrue(
                    "THIRD_PARTY_NOTICES.md 缺少或未同步 $name 的完整许可文本（$hash）",
                    noticesText.contains(licenseContent),
                )
            }
        }
    }
}
