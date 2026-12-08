package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.ui.risk.RiskAction

/**
 * 学习应用全部写操作的风险等级集中声明（docs/ARCHITECTURE.md §11.7）。
 *
 * 可撤销写入（Reversible）直接执行；不可撤销写入（Irreversible）需确认弹窗；
 * 破坏性或大范围清理（Destructive）需展示后果并输入确认文字。
 */
public object LearningRiskActions {
    public fun deleteExpression(situation: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除表达方式",
            summary = "将永久删除表达「$situation」，此操作无法撤销。",
            confirmLabel = "删除",
        )

    public fun batchDeleteExpressions(count: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "批量删除表达方式",
            summary = "将永久删除所选的 $count 条表达方式并同步更新索引，删除后无法恢复。",
            confirmLabel = "批量删除",
        )

    public fun clearChatExpressions(chatName: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "清空当前聊天表达方式",
            summary = "将清空「$chatName」名下的全部表达方式记录（全局记录不受影响），清空后无法恢复。",
            confirmLabel = "清空全部",
        )

    public fun deleteVectorSpace(spaceLabel: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除未使用向量库",
            summary = "将永久删除向量分组「$spaceLabel」及其磁盘索引文件，此操作无法撤销。",
            confirmLabel = "删除向量库",
        )

    public fun deleteJargon(content: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除黑话词条",
            summary = "将永久删除黑话「$content」，此操作无法撤销。",
            confirmLabel = "删除",
        )

    public fun batchDeleteJargons(count: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "批量删除黑话词条",
            summary = "将永久删除所选的 $count 条黑话记录，删除后无法恢复。",
            confirmLabel = "批量删除",
        )

    public fun overwriteImportJargons(count: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "覆盖导入黑话",
            summary = "即将导入 $count 条黑话，与目标作用域冲突的既有黑话将被删除并替换为新内容。",
            confirmLabel = "覆盖导入",
        )

    public fun deleteEmoji(description: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除表情包",
            summary = "将永久删除表情包「${description.ifBlank { "未命名表情" }}」及其原始文件，此操作无法撤销。",
            confirmLabel = "删除",
        )

    public fun batchDeleteEmojis(count: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "批量删除表情包",
            summary = "将永久删除所选的 $count 个表情包及其本地文件，删除后无法恢复。",
            confirmLabel = "批量删除",
        )

    public fun clearThumbnailCache(totalCount: Long): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "清空全部缩略图缓存",
            summary = "将删除全部 $totalCount 个已生成的缩略图缓存文件，后续浏览时服务端需要重新生成。",
            confirmLabel = "清空缓存",
        )
}
