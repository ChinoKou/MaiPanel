package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel

/**
 * 确认更新提示的风险等级（docs/ARCHITECTURE.md §11.7 第 1 条）。
 *
 * ack 写入服务端的全局状态，其他客户端随之不再显示，没有撤销端点，因此是不可撤销写入。
 */
internal val acknowledgeUpdateNoticeRisk: MaiRiskLevel = MaiRiskLevel.Irreversible
