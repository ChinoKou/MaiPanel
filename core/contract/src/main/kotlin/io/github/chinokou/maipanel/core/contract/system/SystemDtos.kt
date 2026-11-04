package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 实例状态的响应（`GET /api/webui/system/status`）。 */
@Serializable
public data class SystemStatusDto(
    @SerialName("running") public val running: Boolean,
    @SerialName("uptime") public val uptime: Double,
    @SerialName("version") public val version: String,
    @SerialName("start_time") public val startTime: String,
)

/** 公告列表的响应（`GET /api/webui/news`）。 */
@Serializable
public data class NewsDto(
    @SerialName("items") public val items: List<NewsItemDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("updated_at") public val updatedAt: String = "",
)

/** 一条公告；字段全部可缺省，服务端会丢弃没有标题的条目。 */
@Serializable
public data class NewsItemDto(
    @SerialName("id") public val id: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("url") public val url: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("published_at") public val publishedAt: String = "",
    @SerialName("pinned") public val pinned: Boolean = false,
)

/** 更新提示的响应（`GET /api/webui/system/update-notice`）。 */
@Serializable
public data class UpdateNoticeDto(
    @SerialName("pending") public val pending: Boolean,
    @SerialName("current_version") public val currentVersion: String = "",
    @SerialName("from_version") public val fromVersion: String? = null,
    @SerialName("versions") public val versions: List<String> = emptyList(),
    @SerialName("content") public val content: String = "",
    @SerialName("incompatible_plugins") public val incompatiblePlugins: List<IncompatiblePluginDto> = emptyList(),
)

/** 因主程序升级而不再兼容的已安装插件。 */
@Serializable
public data class IncompatiblePluginDto(
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("installed_version") public val installedVersion: String = "",
    @SerialName("host_min_version") public val hostMinVersion: String = "",
    @SerialName("host_max_version") public val hostMaxVersion: String = "",
    @SerialName("update_status") public val updateStatus: String = "",
    @SerialName("update_version") public val updateVersion: String? = null,
)

/** 确认更新提示的结果（`POST /api/webui/system/update-notice/ack`）。 */
@Serializable
public data class UpdateNoticeAckDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("version") public val version: String = "",
) : SuccessEnvelope
