package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.contract.system.PluginUpdateStatus
import java.time.Duration
import java.time.LocalDateTime

/**
 * 实例状态（`GET /api/webui/system/status`）。
 *
 * [uptime] 是服务端给出的运行时长；[startedAt] 是服务端本地日期时间，无法解析时为 null，不换算手机时区。
 */
internal data class InstanceStatus(
    val running: Boolean,
    val uptime: Duration,
    val version: String,
    val startedAt: LocalDateTime?,
)

/** 一条公告；[content] 是 Markdown，为空时详情显示 [summary]。 */
internal data class NewsEntry(
    val id: String,
    val title: String,
    val summary: String,
    val content: String,
    val url: String,
    val source: String,
    val publishedAt: LocalDateTime?,
    val pinned: Boolean,
)

/** 待展示的版本更新提示。 */
internal data class UpdateNotice(
    val currentVersion: String,
    val fromVersion: String?,
    val versions: List<String>,
    val content: String,
    val incompatiblePlugins: List<IncompatiblePlugin>,
)

/** 因主程序升级而不再兼容的已安装插件。 */
internal data class IncompatiblePlugin(
    val pluginId: String,
    val name: String,
    val installedVersion: String,
    val hostMinVersion: String,
    val hostMaxVersion: String,
    val updateStatus: PluginUpdateStatus,
    val updateVersion: String?,
)
