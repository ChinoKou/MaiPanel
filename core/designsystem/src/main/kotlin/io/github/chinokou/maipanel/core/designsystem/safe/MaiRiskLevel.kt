package io.github.chinokou.maipanel.core.designsystem.safe

/**
 * 写操作的风险等级（docs/ARCHITECTURE.md §11.7）。
 *
 * 等级由所属 feature 的领域层声明，确认组件只按等级决定确认形式。
 */
public enum class MaiRiskLevel {
    /** 只读：查询与预览。 */
    ReadOnly,

    /** 可撤销写入：普通保存、开关切换。 */
    Reversible,

    /** 不可撤销写入：删除单项、覆盖配置、停用账号。 */
    Irreversible,

    /** 破坏性或影响运行：重启、自更新、清空数据、重置配置、批量删除。 */
    Destructive,
}

/** 破坏性等级要求输入确认文字。 */
internal val MaiRiskLevel.requiresConfirmationText: Boolean
    get() = this == MaiRiskLevel.Destructive
