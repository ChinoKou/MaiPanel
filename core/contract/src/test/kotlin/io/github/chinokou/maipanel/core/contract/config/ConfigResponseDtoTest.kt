package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 配置域新增响应 DTO 与请求体的 fixtures 解码（契约快照 `config.md`）。 */
class ConfigResponseDtoTest {
    @Test
    fun rawContentDecodesMainConfigText() {
        val dto: RawContentResponseDto =
            ContractJson.decodeFromString(
                RawContentResponseDto.serializer(),
                Fixtures.read("config", "bot-raw"),
            )

        assertTrue(dto.success)
        assertTrue(dto.content.contains("[bot]"))
        assertTrue(dto.content.contains("nickname = \"麦麦\""))
    }

    @Test
    fun modelVersionsDecodeActiveConfigAndInvalidCopy() {
        val dto: ModelConfigVersionsDto =
            ContractJson.decodeFromString(
                ModelConfigVersionsDto.serializer(),
                Fixtures.read("config", "model-versions"),
            )

        assertTrue(dto.success)
        assertEquals("active", dto.activeVersion.id)
        assertTrue(dto.activeVersion.active)
        assertTrue(dto.activeVersion.valid)
        assertEquals("1.3.19", dto.activeVersion.innerConfigVersion)
        val copy: ModelConfigVersionDto = dto.versions.single()
        assertEquals("v20261108115900", copy.id)
        assertFalse(copy.valid, "无法通过校验的副本仍列在列表中")
        assertTrue(copy.error?.contains("配置数据验证失败") == true)
        assertNull(copy.innerConfigVersion)
    }

    @Test
    fun modelVersionCreatedDecodesCopyAndMessage() {
        val dto: ModelConfigVersionResultDto =
            ContractJson.decodeFromString(
                ModelConfigVersionResultDto.serializer(),
                Fixtures.read("config", "model-version-created"),
            )

        assertTrue(dto.success)
        assertEquals("模型配置副本已创建", dto.message)
        assertFalse(dto.version.active, "新副本默认未启用")
        assertEquals(2048L, dto.version.size)
        assertEquals(1762503300.0, dto.version.createdAt)
    }

    @Test
    fun promptFileDecodesVersionsAndValidation() {
        val dto: PromptFileDto =
            ContractJson.decodeFromString(PromptFileDto.serializer(), Fixtures.read("config", "prompt-file"))

        assertTrue(dto.success)
        assertEquals("zh-CN", dto.language)
        assertEquals("replyer.prompt", dto.filename)
        assertTrue(dto.content.contains("{bot_name}"))
        assertTrue(dto.customized)
        assertEquals("v20261108120000", dto.activeVersionId)
        assertNull(dto.versionId, "非版本读取端点没有 version_id")
        assertEquals(2, dto.versions.size)
        assertEquals("legacy-current", dto.versions.last().id)
        assertTrue(dto.versions.first().active)
        assertEquals(1762502400.5, dto.versions.first().createdAt)
        assertTrue(dto.validation.valid)
        assertTrue(dto.validation.missingPlaceholders.isEmpty())
    }

    @Test
    fun promptCatalogDecodesLanguagesAndEntries() {
        val dto: PromptCatalogDto =
            ContractJson.decodeFromString(PromptCatalogDto.serializer(), Fixtures.read("config", "prompt-catalog"))

        assertTrue(dto.success)
        assertEquals(listOf("en-US", "zh-CN"), dto.languages)
        val entry: PromptCatalogEntryDto = dto.files.getValue("zh-CN").single()
        assertEquals("replyer.prompt", entry.name)
        assertEquals("回复生成", entry.displayName)
        assertTrue(entry.customized)
        assertEquals(2, entry.customVersionCount)
        assertFalse(entry.validation.valid)
        assertEquals(listOf("bot_name"), entry.validation.missingPlaceholders)
        assertEquals(listOf("extra"), entry.validation.extraPlaceholders)
        assertTrue(dto.files.getValue("en-US").isEmpty())
    }

    @Test
    fun promptVersionListDefaultsMissingCollections() {
        val dto: PromptVersionListDto =
            ContractJson.decodeFromString(
                PromptVersionListDto.serializer(),
                """{"success": true, "language": "zh-CN", "filename": "replyer.prompt", "active_version_id": null}""",
            )

        assertNull(dto.activeVersionId)
        assertTrue(dto.versions.isEmpty(), "缺失的 versions 按空列表处理")
        assertNull(dto.message)
    }

    @Test
    fun adapterPathDecodesThreeShapes() {
        val existing: AdapterConfigPathDto =
            ContractJson.decodeFromString(
                AdapterConfigPathDto.serializer(),
                Fixtures.read("config", "adapter-path"),
            )
        assertEquals("adapters/MaiBot-Napcat-Adapter/config.toml", existing.path)
        assertEquals("2026-11-08T12:00:00.123456", existing.lastModified)

        val unset: AdapterConfigPathDto =
            ContractJson.decodeFromString(AdapterConfigPathDto.serializer(), """{"success": true, "path": null}""")
        assertNull(unset.path)
        assertNull(unset.lastModified)

        val missingFile: AdapterConfigPathDto =
            ContractJson.decodeFromString(
                AdapterConfigPathDto.serializer(),
                """{"success": true, "path": "adapters/config.toml", "lastModified": null}""",
            )
        assertEquals("adapters/config.toml", missingFile.path)
        assertNull(missingFile.lastModified)
    }

    @Test
    fun mcpStatusKeepsDisconnectedServers() {
        val dto: McpStatusDto =
            ContractJson.decodeFromString(McpStatusDto.serializer(), Fixtures.read("config", "mcp-status"))

        assertTrue(dto.initialized)
        assertEquals(1, dto.serverCount)
        assertEquals(2, dto.servers.size, "失败的服务仍出现在列表里")
        assertEquals(2, dto.toolCount)
        val connected: McpServerStatusDto = dto.servers.first()
        assertEquals("filesystem", connected.name)
        assertEquals("stdio", connected.transport)
        assertTrue(connected.connected)
        assertEquals("2025-06-18", connected.protocolVersion)
        val disconnected: McpServerStatusDto = dto.servers.last()
        assertFalse(disconnected.connected)
        assertEquals("连接超时", disconnected.error)
        assertEquals("streamable_http", disconnected.transport)
    }

    @Test
    fun mcpTestFailureIsBusinessFailureWithReason() {
        val dto: McpTestResultDto =
            ContractJson.decodeFromString(McpTestResultDto.serializer(), Fixtures.read("config", "mcp-test"))

        assertFalse(dto.success, "连接失败是 200 且 success=false")
        assertTrue(dto.error.contains("连接超时"))
        assertEquals("", dto.protocolVersion)
        assertTrue(dto.tools.isEmpty())
        assertNull(dto.message, "服务端不返回 message")
    }

    @Test
    fun mcpTestSuccessDecodesTools() {
        val dto: McpTestResultDto =
            ContractJson.decodeFromString(
                McpTestResultDto.serializer(),
                """
                {
                  "success": true,
                  "error": "",
                  "protocol_version": "2025-06-18",
                  "tools": [
                    {"name": "read_file", "title": "读取文件", "description": "读取一个文件", "read_only": true, "destructive": false},
                    {"name": "write_file", "read_only": null, "destructive": true}
                  ]
                }
                """.trimIndent(),
            )

        assertTrue(dto.success)
        assertEquals("2025-06-18", dto.protocolVersion)
        assertEquals(2, dto.tools.size)
        assertEquals(true, dto.tools.first().readOnly)
        assertEquals(false, dto.tools.first().destructive)
        assertNull(dto.tools.last().readOnly)
        assertEquals("", dto.tools.last().title, "缺失的可选文本按空串处理")
    }

    @Test
    fun writeResultsAndErrorsDecodeExistingFixtures() {
        val sectionSaved: MessageResponseDto =
            ContractJson.decodeFromString(
                MessageResponseDto.serializer(),
                Fixtures.read("config", "section-saved"),
            )
        assertEquals("配置节 'bot' 已保存", sectionSaved.message)

        val modelReloadFailed = parseErrorBody(Fixtures.read("config", "model-reload-failed"))
        assertTrue(
            modelReloadFailed.message?.contains("热重载失败") == true,
            "热重载失败是 500 加 detail 字符串，文件已写入",
        )
        val validationFailed = parseErrorBody(Fixtures.read("config", "validation-failed"))
        assertTrue(validationFailed.message?.contains("配置数据验证失败") == true)
    }

    @Test
    fun mcpDraftEncodesTransportAndBearerToken() {
        val draft: McpServerDraftDto =
            McpServerDraftDto(
                name = "远程检索",
                transport = "sse",
                url = "https://example.invalid/mcp",
                authorization =
                    McpAuthorizationDto(
                        mode = "bearer",
                        bearerToken = Secret.of("placeholder-bearer-token"),
                    ),
            )
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(McpServerDraftDto.serializer(), draft),
                ).jsonObject

        assertEquals("sse", encoded["transport"]?.jsonPrimitive?.content)
        assertEquals(
            "placeholder-bearer-token",
            encoded
                .getValue("authorization")
                .jsonObject
                .getValue("bearer_token")
                .jsonPrimitive
                .content,
            "请求体编码时写出凭证原值",
        )
        assertEquals("Secret(***)", draft.authorization.bearerToken?.toString(), "凭证的 toString 必须是掩码")
    }

    @Test
    fun mcpDraftOmitsDefaultsAndEmptyOptionalText() {
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(McpServerDraftDto.serializer(), McpServerDraftDto()),
                ).jsonObject

        assertTrue(encoded.isEmpty(), "默认值在编码时省略，由服务端取相同默认值")
        assertEquals(DEFAULT_MCP_TRANSPORT, McpServerDraftDto().transport)
        assertEquals(DEFAULT_MCP_AUTHORIZATION_MODE, McpServerDraftDto().authorization.mode)
    }

    @Test
    fun rawWriteRequestUsesRawContentKey() {
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(
                        RawContentWriteDto.serializer(),
                        RawContentWriteDto(rawContent = "[bot]\nnickname = \"麦麦\"\n"),
                    ),
                ).jsonObject

        assertEquals("[bot]\nnickname = \"麦麦\"\n", encoded.getValue("raw_content").jsonPrimitive.content)
        assertEquals(1, encoded.size, "请求体只有 raw_content 一个键")
    }

    @Test
    fun adapterWriteRequestUsesPathAndContentKeys() {
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(
                        AdapterConfigWriteDto.serializer(),
                        AdapterConfigWriteDto(path = "adapters/config.toml", content = "[adapter]\n"),
                    ),
                ).jsonObject

        assertEquals("adapters/config.toml", encoded.getValue("path").jsonPrimitive.content)
        assertEquals("[adapter]\n", encoded.getValue("content").jsonPrimitive.content)
    }

    @Test
    fun promptSaveDefaultsToNewVersionAndOmitsNullVersionId() {
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(PromptSaveDto.serializer(), PromptSaveDto(content = "你是 {bot_name}")),
                ).jsonObject

        assertEquals("你是 {bot_name}", encoded.getValue("content").jsonPrimitive.content)
        assertFalse("version_id" in encoded, "缺失的 version_id 编码时省略")
        assertFalse("label" in encoded, "空 label 是缺省值，编码时省略")
        assertFalse("create_version" in encoded, "false 是缺省值，编码时省略")
    }

    @Test
    fun modelVersionActivateDefaultsToArchivingCurrentConfig() {
        val encoded: JsonObject =
            ContractJson
                .parseToJsonElement(
                    ContractJson.encodeToString(
                        ModelConfigVersionActivateDto.serializer(),
                        ModelConfigVersionActivateDto(),
                    ),
                ).jsonObject

        assertTrue(encoded.isEmpty(), "默认归档当前配置且不指定归档名")
        assertTrue(ModelConfigVersionActivateDto().archiveCurrent)
        assertEquals("", ModelConfigVersionActivateDto().archiveLabel)
    }
}
