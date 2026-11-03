package io.github.chinokou.maipanel.core.ui.risk

import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel

/**
 * 写操作的确认信息（docs/ARCHITECTURE.md §11.7 第 1 条）。
 *
 * 风险等级由所属 feature 的领域层声明；确认组件只接收等级、变更摘要与文案。
 */
public data class RiskAction(
    public val level: MaiRiskLevel,
    public val title: String,
    public val summary: String,
    public val confirmLabel: String,
)
