package io.github.chinokou.maipanel.core.contract.reasoning

/**
 * 推理过程协议的版本号与已知上下文项类型常量。
 *
 * 与 MaiBotCore `src/llm_models/payload_content/context_item.py` 及
 * `dashboard/src/routes/reasoning-process/schema.ts` 保持一致；
 * `:tools:contract-extract` 会将本常量与运行时自省的 `protocolFacts.reasoning` 逐项校验。
 */
public object ReasoningSchemaConstants {
    /** 上下文项快照 schema 版本（对应上游 `CONTEXT_ITEM_SCHEMA_VERSION`）。 */
    public const val ITEM_SCHEMA_VERSION: Int = 1

    /** 推理日志结构化 JSON 的当前目标 schema 版本。 */
    public const val PROMPT_SCHEMA_VERSION: Int = 6

    /** 已知的 Context Item 联合类型名称集合。 */
    public val KNOWN_CONTEXT_ITEM_TYPES: Set<String> =
        setOf(
            "SystemMessageItem",
            "UserMessageItem",
            "AssistantMessageItem",
            "ReasoningItem",
            "FunctionCallItem",
            "FunctionCallOutputItem",
            "ProviderActivityItem",
            "ProviderOpaqueItem",
        )
}
