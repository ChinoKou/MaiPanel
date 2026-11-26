package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ContractSnapshotTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun derivesCatalogFromRegisteredRoutesIncludingWebSockets() {
        val registry =
            Json
                .parseToJsonElement(
                    """{"routes":[{"method":"GET","path":"/new","module":"upstream.new"},{"method":"WEBSOCKET","path":"/ws","module":"src.webui.routers.websocket.unified"}],"documents":[]}""",
                ).jsonObject
        val contract = contractSnapshot(registry, JsonObject(emptyMap()))
        assertEquals(2, contract.getValue("endpoints").jsonObject.size)
        assertEquals(listOf(IndexRow("WEBSOCKET", "/ws", "websocket")), endpointRows(contract))
        assertTrue("GET /api/webui/config/schema/bot" in missingTyped(contract))
    }

    @Test
    fun rejectsDuplicateRegisteredRoutes() {
        val route = """{"method":"GET","path":"/test","module":"upstream"}"""
        val registry = Json.parseToJsonElement("""{"routes":[$route,$route],"documents":[]}""").jsonObject
        assertFailsWith<IllegalStateException> { contractSnapshot(registry, JsonObject(emptyMap())) }
    }

    @Test
    fun structuralDiffIdentifiesNamedFieldAndEndpoint() {
        val previous = Json.parseToJsonElement("""{"/schema":[{"name":"port","type":"string"}]}""")
        val current = Json.parseToJsonElement("""{"/schema":[{"name":"port","type":"integer"}],"/new":{}}""")
        assertEquals(listOf("新增 /~1new", "变化 /~1schema/port/type · string → integer"), differences(previous, current))
    }

    @Test
    fun hidesCredentialsInSchemaDefaultsAndSampleValues() {
        val localRoot = Path.of("C:\\workspace\\maipanel")
        val hexToken = "0123456789abcdef".repeat(4)
        val homeDir = System.getProperty("user.home")
        val value =
            buildJsonObject {
                putJsonArray("fields") {
                    add(
                        buildJsonObject {
                            put("name", "provider_api_key")
                            put("default", "private-value")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("name", "custom_secret_field")
                            put("x-widget", "password")
                            put("default", "pw-default")
                            putJsonArray("examples") { add(JsonPrimitive("pw-example")) }
                        },
                    )
                }
                putJsonObject("headers") { put("Cookie", "private-value") }
                put(
                    "paths",
                    buildJsonArray {
                        add(JsonPrimitive("C:\\workspace\\maipanel\\.local\\data"))
                        add(JsonPrimitive("C:/workspace/maipanel/.local/data"))
                        add(JsonPrimitive("$homeDir/secret.txt"))
                        add(JsonPrimitive("token=$hexToken"))
                    },
                )
            }
        val cleaned = sanitize(value, listOf(localRoot))
        val text = cleaned.toString()
        assertTrue("private-value" !in text)
        assertTrue("pw-default" !in text)
        assertTrue("pw-example" !in text)
        assertTrue("workspace" !in text)
        assertTrue(homeDir.replace("\\", "\\\\") !in text)
        assertTrue(homeDir.replace("\\", "/") !in text)
        assertTrue(hexToken !in text)
        assertTrue("provider_api_key" in text)
    }

    @Test
    fun usesTheNewestPassingIntervalAndDoesNotBridgeMissingEvidence() {
        val releases = (1..5).map { requireNotNull(CoreVersion.parse("1.$it")) }

        fun range(vararg statuses: Verdict) = supportedRange(releases.zip(statuses.asList()).toMap())
        assertEquals(
            releases.subList(2, 4),
            range(Verdict.PASSED, Verdict.INCOMPATIBLE, Verdict.PASSED, Verdict.PASSED, Verdict.INCOMPATIBLE),
        )
        assertEquals(listOf(releases[2]), range(Verdict.PASSED, Verdict.UNVERIFIED, Verdict.PASSED))
        assertTrue(range(Verdict.UNVERIFIED, Verdict.INCOMPATIBLE).isEmpty())
    }

    @Test
    fun resolvesFixedLocalPathsWithoutLocalPropertiesAndRequiresBaselineFile() {
        val root: Path = tempFolder.newFolder("workspace").toPath()
        val baseline: Path = baselineContractPath(root)
        val output: Path = verificationOutputDir(root)

        assertEquals(root.resolve(".local/api-contract/contract.json"), baseline)
        assertEquals(root.resolve(".local/core-verification"), output)

        val missingError = assertFailsWith<IllegalStateException> { requireBaselineContract(baseline) }
        assertTrue("acceptContract" in missingError.message.orEmpty())

        Files.createDirectories(baseline.parent)
        Files.writeString(baseline, """{"endpoints":{}}""")
        assertEquals(0, requireBaselineContract(baseline).getValue("endpoints").jsonObject.size)
    }
}
