package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionCreateDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionRenameDto
import io.github.chinokou.maipanel.core.liveinstance.LiveMaiBot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

internal class CaseFailure(
    message: String,
    val unavailable: Boolean = false,
) : IllegalStateException(message)

internal fun <T> ApiResult<T>.value(operation: String): T =
    when (this) {
        is ApiResult.Success -> {
            value
        }

        is ApiResult.Failure -> {
            val request = error.request
            val detail =
                when (val failure = error) {
                    is ApiError.Http -> "HTTP ${failure.status}"
                    is ApiError.Contract -> "响应无法解析"
                    else -> failure.javaClass.simpleName
                }
            throw CaseFailure("$operation · ${request.method} ${request.pathTemplate} · $detail", error is ApiError.Network)
        }
    }

private fun expect(
    condition: Boolean,
    message: String,
) {
    if (!condition) throw CaseFailure(message)
}

internal class LiveScenarios(
    private val bot: LiveMaiBot,
) {
    private val auth = bot.api(AuthApi::class)
    private val config = bot.api(ConfigApi::class)

    suspend fun identify(version: CoreVersion) {
        val actual = auth.versionCompatibility(WEBUI_VERSION_QUERY).value("AuthApi.versionCompatibility").coreVersion()
        check(actual == version) { "实例自报版本 $actual 与目标 $version 不一致" }
    }

    suspend fun handshake() {
        expect(auth.health().value("AuthApi.health").status == "healthy", "AuthApi.health · 状态异常")
        expect(auth.authCheck().value("AuthApi.authCheck").authenticated, "AuthApi.authCheck · 专用实例凭证未获认可")
        expect(!auth.setupStatus().value("AuthApi.setupStatus").isFirstSetup, "AuthApi.setupStatus · 首次配置状态异常")
    }

    suspend fun botSettings() {
        val fields =
            config
                .botSchema()
                .value("ConfigApi.botSchema")
                .schema.fields
        val values = config.botConfig().value("ConfigApi.botConfig").config
        expect(fields.isNotEmpty() && fields.any { it.name in values }, "ConfigApi.botConfig · schema 中没有可以读取的配置分区")
    }

    suspend fun models() {
        val fields =
            config
                .modelSchema()
                .value("ConfigApi.modelSchema")
                .schema.fields
        val document = config.modelConfig().value("ConfigApi.modelConfig").config
        expect(fields.any { it.name == "models" } && "models" in document.rest, "ConfigApi.modelConfig · 缺少 models 配置分区")
    }

    suspend fun modelCopies(capture: suspend () -> Unit) {
        val before = config.modelVersions().value("ConfigApi.modelVersions")
        val copy = config.createModelVersion(ModelConfigVersionCreateDto("MaiPanel sample")).value("ConfigApi.createModelVersion").version
        expect(
            copy.id.isNotBlank() && copy.id != before.activeVersion.id &&
                before.versions.none {
                    it.id == copy.id
                },
            "ConfigApi.createModelVersion · 没有返回新副本 ID",
        )
        try {
            config.renameModelVersion(copy.id, ModelConfigVersionRenameDto("MaiPanel renamed")).value("ConfigApi.renameModelVersion")
            val listed = config.modelVersions().value("ConfigApi.modelVersions")
            expect(
                listed.versions.singleOrNull { it.id == copy.id }?.label == "MaiPanel renamed",
                "ConfigApi.renameModelVersion · 重新读取后副本名称不符",
            )
            expect(listed.activeVersion.id == before.activeVersion.id, "ConfigApi.renameModelVersion · 当前启用配置发生变化")
            capture()
        } finally {
            config.deleteModelVersion(copy.id).value("ConfigApi.deleteModelVersion")
        }
        expect(
            config.modelVersions().value("ConfigApi.modelVersions").versions.none {
                it.id == copy.id
            },
            "ConfigApi.deleteModelVersion · 删除后仍能读取副本",
        )
    }

    fun sample(path: String): JsonObject {
        val scheme: String =
            bot.endpoint.scheme.name
                .lowercase()
        val uri: URI = URI.create("$scheme://${bot.endpoint.host}:${bot.endpoint.port}${bot.endpoint.basePath}$path")
        val encodedToken: String = URLEncoder.encode(bot.token.reveal(), StandardCharsets.UTF_8)
        val client: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
        val request: HttpRequest =
            HttpRequest
                .newBuilder(uri)
                .GET()
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "MaiPanel/liveTest")
                .header("Cookie", "maibot_session=$encodedToken")
                .build()
        val response: HttpResponse<String> = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        expect(response.statusCode() == 200, "GET $path · HTTP ${response.statusCode()}")
        return Json.parseToJsonElement(response.body()).jsonObject
    }
}
