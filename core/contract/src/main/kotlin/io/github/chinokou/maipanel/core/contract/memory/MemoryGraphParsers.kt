package io.github.chinokou.maipanel.core.contract.memory

/*
 * 记忆域第二组的形态归一（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `memory.md` 第 2、9、10 节）。
 *
 * 服务端把枚举型状态写成小写字符串，缺字段与未知取值的处理统一放在这里：未知值一律归为 Unknown，
 * 由调用方按未知状态显示，不在解码时抛异常。时间字段保持 DTO 里的 UTC epoch 秒原值，不做时区换算。
 */

/** 图谱搜索命中项的类型（`items[].type`）。 */
public enum class MemoryGraphSearchItemKind {
    /** 实体节点。 */
    Entity,

    /** 关系。 */
    Relation,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val GRAPH_SEARCH_ITEM_ENTITY: String = "entity"
private const val GRAPH_SEARCH_ITEM_RELATION: String = "relation"

/** 把服务端取值归一为 [MemoryGraphSearchItemKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryGraphSearchItemKind(value: String?): MemoryGraphSearchItemKind =
    when (value?.lowercase()) {
        GRAPH_SEARCH_ITEM_ENTITY -> MemoryGraphSearchItemKind.Entity
        GRAPH_SEARCH_ITEM_RELATION -> MemoryGraphSearchItemKind.Relation
        else -> MemoryGraphSearchItemKind.Unknown
    }

/** [MemoryGraphSearchItemDto] 的命中类型。 */
public fun MemoryGraphSearchItemDto.kind(): MemoryGraphSearchItemKind = parseMemoryGraphSearchItemKind(type)

/** 向量空间目录的状态（`items[].state`）。 */
public enum class MemoryVectorSpaceState {
    /** 当前生效的向量库。 */
    Active,

    /** 正在同步的向量库。 */
    Syncing,

    /** 已归档、可删除的历史向量库。 */
    Saved,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val VECTOR_SPACE_ACTIVE: String = "active"
private const val VECTOR_SPACE_SYNCING: String = "syncing"
private const val VECTOR_SPACE_SAVED: String = "saved"

/** 把服务端取值归一为 [MemoryVectorSpaceState]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryVectorSpaceState(value: String?): MemoryVectorSpaceState =
    when (value?.lowercase()) {
        VECTOR_SPACE_ACTIVE -> MemoryVectorSpaceState.Active
        VECTOR_SPACE_SYNCING -> MemoryVectorSpaceState.Syncing
        VECTOR_SPACE_SAVED -> MemoryVectorSpaceState.Saved
        else -> MemoryVectorSpaceState.Unknown
    }

/** [MemoryVectorSpaceDto] 的状态；能否删除仍以服务端返回的 `can_delete` 为准，不按状态推断。 */
public fun MemoryVectorSpaceDto.stateKind(): MemoryVectorSpaceState = parseMemoryVectorSpaceState(state)

/** 一条关系的生命周期状态（v5 明细的 `items[].state`）。 */
public enum class MemoryLifecycleState {
    /** 活跃关系。 */
    Active,

    /** 已失活、仍可恢复的关系。 */
    Inactive,

    /** 已删除、在回收站里的关系。 */
    Deleted,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val LIFECYCLE_ACTIVE: String = "active"
private const val LIFECYCLE_INACTIVE: String = "inactive"
private const val LIFECYCLE_DELETED: String = "deleted"

/** 把服务端取值归一为 [MemoryLifecycleState]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryLifecycleState(value: String?): MemoryLifecycleState =
    when (value?.lowercase()) {
        LIFECYCLE_ACTIVE -> MemoryLifecycleState.Active
        LIFECYCLE_INACTIVE -> MemoryLifecycleState.Inactive
        LIFECYCLE_DELETED -> MemoryLifecycleState.Deleted
        else -> MemoryLifecycleState.Unknown
    }

/** [MemoryLifecycleItemDto] 的生命周期状态。 */
public fun MemoryLifecycleItemDto.stateKind(): MemoryLifecycleState = parseMemoryLifecycleState(state)

/** 向量池的运行模式（`vector_pools.configured_mode` 与 `effective_mode`）。 */
public enum class MemoryVectorPoolMode {
    /** 单池。 */
    Single,

    /** 双池（段落池与图谱池分开）。 */
    Dual,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val VECTOR_POOL_MODE_SINGLE: String = "single"
private const val VECTOR_POOL_MODE_DUAL: String = "dual"

/** 把服务端取值归一为 [MemoryVectorPoolMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryVectorPoolMode(value: String?): MemoryVectorPoolMode =
    when (value?.lowercase()) {
        VECTOR_POOL_MODE_SINGLE -> MemoryVectorPoolMode.Single
        VECTOR_POOL_MODE_DUAL -> MemoryVectorPoolMode.Dual
        else -> MemoryVectorPoolMode.Unknown
    }

/** [MemoryVectorPoolsDto] 的配置模式。 */
public fun MemoryVectorPoolsDto.configuredModeKind(): MemoryVectorPoolMode = parseMemoryVectorPoolMode(configuredMode)

/** [MemoryVectorPoolsDto] 的实际生效模式；与配置模式不同表示服务端做了降级或迁移。 */
public fun MemoryVectorPoolsDto.effectiveModeKind(): MemoryVectorPoolMode = parseMemoryVectorPoolMode(effectiveMode)
