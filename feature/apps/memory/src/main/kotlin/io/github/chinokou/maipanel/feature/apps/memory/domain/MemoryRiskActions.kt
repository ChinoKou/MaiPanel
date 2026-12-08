package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.ui.risk.RiskAction

/** 长期记忆应用全部高风险与不可撤销写操作的风险声明（docs/ARCHITECTURE.md §11.7）。 */
public object MemoryRiskActions {
    public fun retractFact(factKey: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "撤回结构化事实",
            summary = "事实「$factKey」将被标记为已撤回，不再参与记忆检索与人物画像生成。",
            confirmLabel = "确认撤回",
        )

    public fun deleteBasicPerson(name: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除人物基础档案",
            summary = "人物档案「$name」将从基础人物表中删除，操作不可撤销。",
            confirmLabel = "确认删除",
        )

    public fun batchDeleteBasicPersons(count: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "批量删除人物档案",
            summary = "即将删除选中的 $count 条人物基础档案，操作不可撤销。",
            confirmLabel = "确认批量删除",
        )

    public fun correctProfileEvidence(summary: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "停用画像支撑证据",
            summary = "将删除该支撑证据并立即重新生成该人物的自动画像：${summary.take(80)}",
            confirmLabel = "停用并刷新",
        )

    public fun deleteImageOccurrence(chatName: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除图片出现记录",
            summary = "将移除在「$chatName」的该条出现记录；若无其他引用，图片文件与向量将一并释放。",
            confirmLabel = "确认删除",
        )

    public fun invalidateImageLink(): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "使图片记忆关联失效",
            summary = "该图片与文本记忆之间的关联将置为无效，后续以图搜图不再展开此记忆。",
            confirmLabel = "确认失效",
        )

    public fun renameGraphNode(
        oldName: String,
        newName: String,
    ): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "重命名实体节点",
            summary = "将把实体「$oldName」重命名为「$newName」，并改写关联关系与重算向量。",
            confirmLabel = "确认重命名",
        )

    public fun deleteGraphNode(name: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除实体节点",
            summary = "将删除实体「$name」及其受影响关联，操作完成后可在删除历史宽限期内恢复。",
            confirmLabel = "确认删除",
        )

    public fun deleteGraphEdge(label: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除关系边",
            summary = "将删除关系「$label」并清理对应外部向量。",
            confirmLabel = "确认删除",
        )

    public fun executeCorrectionPlan(planId: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "执行内容修正计划",
            summary = "将按计划 $planId 写入新记忆、标旧原记录并刷新相关画像。",
            confirmLabel = "确认执行",
        )

    public fun rollbackCorrectionPlan(planId: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "回滚内容修正计划",
            summary = "将撤销计划 $planId 写入的段落与关系并恢复被取代目标。",
            confirmLabel = "确认回滚",
        )

    public fun rollbackFeedbackCorrection(taskId: Long): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "回退自动反馈纠错",
            summary = "将回退任务 #$taskId 执行的遗忘与纠正写入，并重新排队派生任务。",
            confirmLabel = "确认回退",
        )

    public fun discardEpisodeBackfill(candidates: Int): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "丢弃情景迁移回填",
            summary = "将丢弃 $candidates 条升级迁移遗留的情景重建任务，不影响已有情景与后续增量。",
            confirmLabel = "确认丢弃",
        )

    public fun rebuildAllEpisodes(): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "全量重建全部情景记忆",
            summary = "将同步扫描并重建全部来源的情景记忆，耗时较长并消耗模型调用额度。",
            confirmLabel = "开始全量重建",
        )

    public fun uninstallBundle(name: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "卸载记忆包",
            summary = "将卸载记忆包「$name」，移除该包独占的段落、向量与图片记录，共享内容会保留。",
            confirmLabel = "确认卸载",
        )

    public fun restoreInstallBundle(fileName: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "以恢复模式安装记忆包",
            summary = "恢复模式将使用「$fileName」完整还原记忆状态表，请确认目标库满足恢复要求。",
            confirmLabel = "确认恢复安装",
        )

    public fun deleteVectorSpace(spaceLabel: String): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "删除归档向量空间",
            summary = "将从磁盘永久删除未使用的向量空间目录「$spaceLabel」。",
            confirmLabel = "确认删除",
        )

    public fun rebuildVectors(total: Long): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "全量重建记忆向量",
            summary = "即将重新编码 $total 条记忆对象，重建期间检索将临时降级并耗时较长。",
            confirmLabel = "确认重建向量",
        )

    public fun applyTuningProfile(): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "应用检索调优参数",
            summary = "将更新当前运行的记忆检索参数并覆盖上次应用前快照。",
            confirmLabel = "确认应用",
        )

    public fun rollbackTuningProfile(): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = "回滚检索调优参数",
            summary = "将把运行中的检索参数恢复到上一次应用前保存的内存快照。",
            confirmLabel = "确认回滚",
        )

    public fun savePluginConfig(isRawToml: Boolean): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Irreversible,
            title = if (isRawToml) "整段替换记忆插件配置" else "保存记忆插件配置",
            summary =
                if (isRawToml) {
                    "将使用当前 TOML 原文整段替换 [a_memorix] 配置并热重载，省略的键会恢复默认值。"
                } else {
                    "将合并更新 [a_memorix] 配置、写入备份并触发记忆组件热重载。"
                },
            confirmLabel = "确认保存",
        )

    public fun executeMemoryDelete(
        summary: String,
        totalItems: Int,
    ): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "执行记忆抹除",
            summary = "即将删除 $totalItems 项命中记录（$summary），删除后仅可在宽限期内通过删除历史恢复。",
            confirmLabel = "确认抹除",
        )

    public fun purgeDeletedMemories(): RiskAction =
        RiskAction(
            level = MaiRiskLevel.Destructive,
            title = "彻底物理清理已删除记忆",
            summary = "将永久清理超过宽限期且带有删除快照的对象，清理后将彻底无法恢复。",
            confirmLabel = "确认彻底清理",
        )
}
