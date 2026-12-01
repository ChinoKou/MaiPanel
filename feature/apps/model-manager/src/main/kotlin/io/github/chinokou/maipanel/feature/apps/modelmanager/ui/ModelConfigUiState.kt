package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelWarning
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.TaskRuntimeModelSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WebServiceSummary

/** 模型管理模块的两级视图：一级展示厂商模型摘要与功能分配，二级管理厂商、模型与联网服务。 */
public enum class ModelConfigPage {
    /** 一级主页面（概览与功能分配列表）。 */
    Overview,

    /** 二级管理页面（厂商、模型列表与联网搜索服务）。 */
    Library,
}

/** 二级管理页中的区块筛选范围。 */
public enum class ModelLibrarySection {
    /** 全部区块。 */
    All,

    /** 仅模型厂商。 */
    Providers,

    /** 仅模型列表。 */
    Models,

    /** 仅联网搜索服务。 */
    WebServices,
}

/** 提供商的界面摘要。 */
public data class ProviderUi(
    public val name: String,
    public val modelCount: Int,
    public val clientType: String,
    public val baseUrl: String,
    public val hasApiKey: Boolean,
)

/** 模型列表的一项。 */
public data class ModelUi(
    public val name: String,
    public val modelIdentifier: String,
    public val providerName: String,
    public val modelType: String,
    public val visual: Boolean,
    public val assignedTasks: List<String>,
    public val priceIn: Double? = null,
    public val priceOut: Double? = null,
    public val testState: ModelTestUiState? = null,
)

/** 功能分配的一项；显示名与说明由界面按名称映射文案。 */
public data class TaskUi(
    public val name: String,
    public val modelNames: List<String>,
    public val selectionStrategy: String? = null,
    public val temperature: Double? = null,
    public val maxTokens: Int? = null,
    public val hardTimeout: Double? = null,
)

/** 配置副本的一项。 */
public data class VersionUi(
    public val id: String,
    public val label: String,
    public val createdAtEpochSeconds: Double,
    public val valid: Boolean,
    public val error: String?,
    public val active: Boolean,
)

/** 提供商的编辑状态；表单投影不含密钥。 */
public data class ProviderEditorUiState(
    public val originalName: String? = null,
    public val form: FormViewState,
    public val hasStoredKey: Boolean = false,
    public val templates: List<ProviderTemplateUi> = emptyList(),
    public val selectedTemplateId: String? = null,
    public val clientTypeOptions: List<ProviderClientTypeUi> = defaultClientTypeOptions(),
    public val connection: ConnectionTestUiState? = null,
    public val submitState: SubmitState = SubmitState.Idle,
    public val violation: ConfigViolation? = null,
) {
    /** 是否是新增。 */
    public val isNew: Boolean
        get() = originalName == null

    /** 使用预设模板时锁定基础地址，切换为自定义提供商后才可编辑。 */
    public val isBaseUrlLocked: Boolean
        get() = selectedTemplateId != null

    /** 使用仅支持单一协议的预设模板时锁定客户端类型选择。 */
    public val isClientTypeLocked: Boolean
        get() {
            val template: ProviderTemplateUi =
                selectedTemplateId?.let { id -> templates.firstOrNull { candidate -> candidate.id == id } }
                    ?: return false
            return template.allowedClientTypes.distinct().size <= 1
        }

    public companion object {
        /** 提供商内建客户端协议选项。 */
        public val DEFAULT_PROVIDER_CLIENT_TYPES: List<String> =
            listOf("openai", "openai_responses", "gemini")

        /** 默认内建客户端类型选项列表。 */
        public fun defaultClientTypeOptions(): List<ProviderClientTypeUi> =
            DEFAULT_PROVIDER_CLIENT_TYPES.map { id ->
                ProviderClientTypeUi(id = id, builtin = true)
            }
    }
}

/** 提供商客户端类型可选项，来自服务端注册列表或内建协议。 */
public data class ProviderClientTypeUi(
    public val id: String,
    public val ownerPluginId: String? = null,
    public val description: String? = null,
    public val builtin: Boolean = false,
)

/** 提供商模板的界面摘要。 */
public data class ProviderTemplateUi(
    public val id: String,
    public val displayName: String,
    public val baseUrl: String,
    public val clientType: String,
    public val allowedClientTypes: List<String> = listOf(clientType),
)

/** 模型的编辑状态。 */
public data class ModelEditorUiState(
    public val originalName: String? = null,
    public val form: FormViewState,
    public val providers: List<String> = emptyList(),
    public val pulledModels: List<String> = emptyList(),
    public val pullState: SubmitState = SubmitState.Idle,
    public val submitState: SubmitState = SubmitState.Idle,
    public val violation: ConfigViolation? = null,
) {
    /** 是否是新增。 */
    public val isNew: Boolean
        get() = originalName == null
}

/** DeepSeek 联网服务可选的已有提供商。 */
public data class DeepSeekWebProviderOptionUi(
    public val name: String,
    public val baseUrl: String,
    public val hasApiKey: Boolean,
)

/** `stepsearch_mcp` 读取 MCP 状态时的提示类型。 */
public enum class WebMcpNoticeKind {
    /** MCP 功能未启用。 */
    Disabled,

    /** 尚未配置已启用的 MCP 连接。 */
    NoServers,

    /** 加载 MCP 连接失败。 */
    LoadFailed,
}

/** 全局网页预览字数上限编辑弹窗。 */
public data class WebPreviewEditorUiState(
    public val valueInput: String = "",
    public val violation: ConfigViolation? = null,
)

/** 联网服务的编辑浮层；密钥只接受新输入。 */
public data class WebEditorUiState(
    public val originalName: String? = null,
    public val name: String = "",
    public val isAssigned: Boolean = false,
    public val adapter: String = "deepseek",
    public val deepSeekProviders: List<DeepSeekWebProviderOptionUi> = emptyList(),
    public val connectionSource: String = "custom",
    public val baseUrl: String = "",
    public val serverRef: String = "",
    public val timeout: String = "60",
    public val searchDepth: String = "basic",
    public val extractDepth: String = "basic",
    public val category: String = "",
    public val hasStoredKey: Boolean = false,
    public val mcpServerOptions: List<String> = emptyList(),
    public val mcpServersLoading: Boolean = false,
    public val mcpNoticeKind: WebMcpNoticeKind? = null,
    public val mcpNoticeDetail: String? = null,
    public val keyInputGeneration: Int = 0,
    public val submitState: SubmitState = SubmitState.Idle,
    public val violation: ConfigViolation? = null,
    /** 浮层里是否已有未保存的修改；关闭浮层前据此要求确认。 */
    public val dirty: Boolean = false,
) {
    /** 是否是新增。 */
    public val isNew: Boolean
        get() = originalName == null

    /** 当前选用的已有 DeepSeek 提供商；选择自定义或非 DeepSeek 服务商时为 null。 */
    public val selectedDeepSeekProvider: DeepSeekWebProviderOptionUi?
        get() =
            if (adapter == "deepseek" && connectionSource.startsWith("provider:")) {
                val targetName: String = connectionSource.removePrefix("provider:")
                deepSeekProviders.firstOrNull { option -> option.name == targetName }
            } else {
                null
            }
}

/** 任务多选删除时的复合选择键（按任务名与模型名区分同名引用）。 */
public data class TaskModelSelectionKey(
    public val taskName: String,
    public val modelName: String,
)

/** 任务运行参数校验错误种类。 */
public enum class TaskParamError {
    /** 温度超出 0 到 2 范围。 */
    TemperatureRange,

    /** 最大 Token 必须是大于 0 的整数。 */
    MaxTokensRequired,

    /** 超时上限必须是不小于 1 的数值。 */
    HardTimeoutRequired,
}

/** 任务运行参数编辑浮层。 */
public data class TaskParamEditorUiState(
    public val taskName: String,
    public val selectionStrategy: String = DEFAULT_TASK_SELECTION_STRATEGY,
    public val temperature: Float = DEFAULT_TASK_TEMPERATURE,
    public val maxTokensInput: String = "",
    public val hardTimeoutInput: String = "",
    public val dirty: Boolean = false,
    public val paramError: TaskParamError? = null,
    public val submitState: SubmitState = SubmitState.Idle,
    public val violation: ConfigViolation? = null,
) {
    /** 是否支持模型选择策略。 */
    public val showSelectionStrategy: Boolean
        get() = taskSupportsSelectionStrategy(taskName)

    /** 是否支持温度设置。 */
    public val showTemperature: Boolean
        get() = taskSupportsTemperature(taskName)

    /** 是否支持最大 Token 设置。 */
    public val showMaxTokens: Boolean
        get() = taskSupportsMaxTokens(taskName)

    /** 是否支持超时上限设置。 */
    public val showHardTimeout: Boolean
        get() = taskSupportsHardTimeout(taskName)
}

/** 任务状态与用量只读信息弹窗。 */
public data class TaskInfoUiState(
    public val taskName: String,
    public val modelNames: List<String> = emptyList(),
    public val usageLoading: Boolean = true,
    public val usage: TaskUsageUi? = null,
    public val expressionProgress: VectorProgressUi? = null,
    public val expressionFailed: Boolean = false,
    public val memoryProgress: VectorProgressUi? = null,
    public val memoryFailed: Boolean = false,
    public val runtime: List<TaskRuntimeModelSummary> = emptyList(),
) {
    /** 是否是嵌入任务；嵌入任务显示两路向量构建进度。 */
    public val isEmbedding: Boolean
        get() = taskName == TASK_EMBEDDING

    /** 是否是联网搜索任务。 */
    public val isWebSearch: Boolean
        get() = taskName == WEB_SEARCH_TASK

    /** 是否显示任务用量。 */
    public val showUsage: Boolean
        get() = modelNames.isNotEmpty() && !isEmbedding

    /** 是否显示已配置模型摘要。 */
    public val showRuntime: Boolean
        get() = taskName == TASK_PLANNER || taskName == TASK_REPLYER
}

/** 任务选用模型 / 联网服务的弹窗状态；改动直接作用于草稿。 */
public data class TaskModelPickerUiState(
    public val taskName: String,
) {
    /** 是否为单选任务。 */
    public val isSingleSelect: Boolean
        get() = taskSupportsSingleTarget(taskName)

    /** 是否是联网搜索任务。 */
    public val isWebSearch: Boolean
        get() = taskName == WEB_SEARCH_TASK
}

/** 任务用量摘要。 */
public data class TaskUsageUi(
    public val taskName: String,
    public val requestCount: Long,
    public val models: List<TaskUsageModelUi>,
)

/** 任务用量中的一项模型统计。 */
public data class TaskUsageModelUi(
    public val modelName: String,
    public val modelIdentifier: String = "",
    public val providerName: String,
    public val requestCount: Long,
    public val failureCount: Long,
    public val avgDurationSeconds: Double?,
    public val failureRate: Double,
)

/** 一路向量构建进度。 */
public data class VectorProgressUi(
    public val status: String,
    public val completed: Int,
    public val total: Int,
    public val percent: Double,
)

/** 连接测试的状态。 */
public sealed interface ConnectionTestUiState {
    /** 测试进行中。 */
    public data object Running : ConnectionTestUiState

    /** 测试结果；[error] 有值时表示连接或鉴权失败。 */
    public data class Result(
        public val networkOk: Boolean,
        public val apiKeyValid: Boolean?,
        public val latencyMillis: Double?,
        public val httpStatus: Int?,
        public val error: String?,
    ) : ConnectionTestUiState
}

/** 嵌入对比相似度条目。 */
public data class EmbeddingPairUi(
    public val label: String,
    public val similarity: Double,
)

/** 模型测试的状态。 */
public sealed interface ModelTestUiState {
    /** 测试进行中。 */
    public data object Running : ModelTestUiState

    /** 测试成功。 */
    public data class Success(
        public val latencyMillis: Double?,
        public val promptTokens: Long,
        public val completionTokens: Long,
        public val response: String,
        public val reasoning: String,
        public val toolCalls: List<String>,
        public val visualTested: Boolean,
        public val toolCallOk: Boolean = false,
        public val testKind: String = "chat",
        public val embeddingDimension: Int? = null,
        public val embeddingPairs: List<EmbeddingPairUi> = emptyList(),
    ) : ModelTestUiState

    /** 测试失败；[detail] 是服务端给出的诊断文本。 */
    public data class Failed(
        public val detail: String,
    ) : ModelTestUiState
}

/** 配置副本对话框的类型。 */
public enum class VersionDialogType {
    /** 保存当前配置为副本。 */
    Create,

    /** 重命名副本。 */
    Rename,

    /** 删除副本。 */
    Delete,

    /** 切换到副本。 */
    Activate,
}

/** 副本对话框的状态。 */
public data class VersionDialogUiState(
    public val type: VersionDialogType,
    public val versionId: String? = null,
    public val label: String = "",
    public val archiveCurrent: Boolean = true,
    public val submitState: SubmitState = SubmitState.Idle,
    public val error: String? = null,
)

/** 删除确认的对象。 */
public sealed interface PendingDeleteUi {
    /** 删除提供商，附带待级联删除的模型与关联任务名称。 */
    public data class Provider(
        public val name: String,
        public val affectedModels: List<String> = emptyList(),
        public val affectedTasks: List<String> = emptyList(),
    ) : PendingDeleteUi

    /** 删除模型。 */
    public data class Model(
        public val name: String,
    ) : PendingDeleteUi

    /** 删除联网服务。 */
    public data class WebService(
        public val name: String,
    ) : PendingDeleteUi
}

/** 模型管理页顶栏保存胶囊状态，优先级为失败、提交中、未保存、保存成功、已同步。 */
public sealed interface ModelSaveCapsule {
    /** 最近一次保存失败。 */
    public data class Failed(
        public val error: ApiError,
    ) : ModelSaveCapsule

    /** 正在提交保存到服务端。 */
    public data object Submitting : ModelSaveCapsule

    /** 页面存在未保存修改。 */
    public data object Unsaved : ModelSaveCapsule

    /** 本次保存刚成功。 */
    public data object Saved : ModelSaveCapsule

    /** 当前配置与服务端基线一致。 */
    public data object Synced : ModelSaveCapsule
}

/** 存在未保存修改的配置分类。 */
public enum class ModelUnsavedArea {
    /** 模型提供商。 */
    Providers,

    /** 模型列表。 */
    Models,

    /** 功能分配。 */
    Tasks,

    /** 联网搜索服务。 */
    WebServices,
}

/** 丢弃未保存修改后的待执行动作。 */
public enum class ModelLossAction {
    /** 离开模型管理页面。 */
    Exit,

    /** 放弃本地修改并重新从服务端读取。 */
    Refresh,
}

/** 模型管理页的完整状态。 */
public data class ModelConfigUiState(
    public val content: ContentState<Unit> = ContentState.Loading,
    public val page: ModelConfigPage = ModelConfigPage.Overview,
    public val librarySection: ModelLibrarySection = ModelLibrarySection.All,
    public val providers: List<ProviderUi> = emptyList(),
    public val allModels: List<ModelUi> = emptyList(),
    public val models: List<ModelUi> = emptyList(),
    public val tasks: List<TaskUi> = emptyList(),
    public val webServices: List<WebServiceSummary> = emptyList(),
    public val webPreviewChars: Int = 4000,
    public val selectedProvider: String? = null,
    public val expandedProviders: Set<String> = emptySet(),
    public val invalidProviderModelsExpanded: Boolean = true,
    public val webSectionExpanded: Boolean = false,
    public val modelSearch: String = "",
    public val modelTypeFilter: String? = null,
    public val warnings: List<ModelWarning> = emptyList(),
    public val activeVersionLabel: String = "",
    public val activeVersionValid: Boolean = true,
    public val versions: List<VersionUi> = emptyList(),
    public val providerEditor: ProviderEditorUiState? = null,
    public val modelEditor: ModelEditorUiState? = null,
    public val webEditor: WebEditorUiState? = null,
    public val webPreviewEditor: WebPreviewEditorUiState? = null,
    public val taskInfo: TaskInfoUiState? = null,
    public val taskParamEditor: TaskParamEditorUiState? = null,
    public val taskModelPicker: TaskModelPickerUiState? = null,
    public val versionHubOpen: Boolean = false,
    public val versionCreateLabel: String = "",
    public val versionCreating: Boolean = false,
    public val versionCreateError: String? = null,
    public val versionDialog: VersionDialogUiState? = null,
    public val pendingDelete: PendingDeleteUi? = null,
    public val pendingBatchDelete: Set<String> = emptySet(),
    public val selectedModelTestName: String? = null,
    public val saveCapsule: ModelSaveCapsule = ModelSaveCapsule.Synced,
    public val hasUnsavedChanges: Boolean = false,
    public val unsavedAreas: List<ModelUnsavedArea> = emptyList(),
    public val dirtyProviderConfigs: Set<String> = emptySet(),
    public val dirtyProviderChildren: Set<String> = emptySet(),
    public val dirtyProviderRemovedModels: Set<String> = emptySet(),
    public val dirtyModels: Set<String> = emptySet(),
    public val dirtyTasks: Set<String> = emptySet(),
    public val dirtyWebServices: Set<String> = emptySet(),
    public val dirtyWebSectionMeta: Boolean = false,
    public val unsavedSummaryOpen: Boolean = false,
    public val saveErrorDetail: ApiError? = null,
    public val confirmLossAction: ModelLossAction? = null,
    public val refreshing: Boolean = false,
    public val submitState: SubmitState = SubmitState.Idle,
    public val violation: ConfigViolation? = null,
    public val feedback: ModelConfigFeedback? = null,
    public val connectionTests: Map<String, ConnectionTestUiState> = emptyMap(),
    public val modelTests: Map<String, ModelTestUiState> = emptyMap(),
    public val status: ModelStatusUiState = ModelStatusUiState(),
    public val focusTaskName: String? = null,
    public val focusTaskToken: Long = 0L,
) {
    /** 是否在提供商或模型独立二级编辑页中存在尚未应用到主草稿的改动。 */
    public val hasPendingSubEditorDraft: Boolean
        get() =
            (providerEditor?.form?.fields?.any { field -> field.modified } == true) ||
                (modelEditor?.form?.fields?.any { field -> field.modified } == true)
}

/** 页面级反馈。 */
public sealed interface ModelConfigFeedback {
    /** 配置已保存，但服务端热重载失败；数据已写入，[serverMessage] 是服务端给出的原因。 */
    public data class SavedNotApplied(
        public val serverMessage: String?,
    ) : ModelConfigFeedback

    /** 副本切换完成，页面已重新读取。 */
    public data object VersionActivated : ModelConfigFeedback

    /** 配置已保存。 */
    public data object Saved : ModelConfigFeedback
}

/** 嵌入任务名。 */
public const val TASK_EMBEDDING: String = "embedding"

/** 图片嵌入任务名。 */
public const val TASK_IMAGE_EMBEDDING: String = "image_embedding"

/** 语音识别任务名。 */
public const val TASK_VOICE: String = "voice"

/** planner 任务名。 */
public const val TASK_PLANNER: String = "planner"

/** replyer 任务名。 */
public const val TASK_REPLYER: String = "replyer"

/** 视觉语言任务名。 */
public const val TASK_VLM: String = "vlm"

/** 默认任务温度初值。 */
public const val DEFAULT_TASK_TEMPERATURE: Float = 0.7f

/** 默认模型选择策略。 */
public const val DEFAULT_TASK_SELECTION_STRATEGY: String = "balance"

/** 归一化任务选择策略；空白或缺失时回退为默认策略。 */
public fun resolveTaskSelectionStrategy(strategy: String?): String =
    strategy?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_TASK_SELECTION_STRATEGY

/** 默认最大 Token 初值。 */
public const val DEFAULT_TASK_MAX_TOKENS: Int = 4096

/** 默认超时上限初值（秒）。 */
public const val DEFAULT_TASK_HARD_TIMEOUT: Double = 240.0

/** 属于高级开关控制的功能名集合。 */
public val ADVANCED_TASK_NAMES: Set<String> =
    setOf(
        "memory",
        "learner",
        "fast_model",
        "emoji",
        TASK_VOICE,
        TASK_IMAGE_EMBEDDING,
    )

/** 判断任务是否归类在高级开关下（按上游前端约定展示控制）。 */
public fun isAdvancedTask(taskName: String): Boolean = taskName in ADVANCED_TASK_NAMES

/** 格式化数字：整数省去小数尾缀，否则保留原值文本。 */
internal fun formatCompactNumber(value: Double): String =
    if (value % 1.0 == 0.0 && value >= Long.MIN_VALUE.toDouble() && value <= Long.MAX_VALUE.toDouble()) {
        value.toLong().toString()
    } else {
        value.toString()
    }

/** 格式化温度显示：若数值为整数则补充 `.0`，非整数保持原精简数值。 */
internal fun formatTemperatureDisplay(value: Double): String =
    if (value % 1.0 == 0.0 && value >= Long.MIN_VALUE.toDouble() && value <= Long.MAX_VALUE.toDouble()) {
        "${value.toLong()}.0"
    } else {
        formatCompactNumber(value)
    }

/** 判断任务是否支持选择策略设置。 */
public fun taskSupportsSelectionStrategy(taskName: String): Boolean =
    taskName != WEB_SEARCH_TASK && taskName != TASK_EMBEDDING && taskName != TASK_IMAGE_EMBEDDING

/** 判断任务是否支持温度设置。 */
public fun taskSupportsTemperature(taskName: String): Boolean = taskSupportsSelectionStrategy(taskName) && taskName != TASK_VOICE

/** 判断任务是否支持最大 Token 设置。 */
public fun taskSupportsMaxTokens(taskName: String): Boolean = taskSupportsTemperature(taskName)

/** 判断任务是否支持超时上限设置。 */
public fun taskSupportsHardTimeout(taskName: String): Boolean = taskName != WEB_SEARCH_TASK

/** 判断任务在目标选用弹窗中是否仅允许单选。 */
public fun taskSupportsSingleTarget(taskName: String): Boolean =
    taskName == TASK_EMBEDDING || taskName == TASK_IMAGE_EMBEDDING || taskName == WEB_SEARCH_TASK

/** 判断任务在模型选用弹窗中是否显示视觉能力胶囊。 */
public fun taskShowsVisionBadgeInPicker(taskName: String): Boolean =
    taskName == TASK_REPLYER || taskName == TASK_PLANNER || taskName == TASK_VLM

/** 嵌入类模型类型名。 */
public const val MODEL_TYPE_EMBEDDING: String = "embedding"

/** 图片嵌入模型类型名。 */
public const val MODEL_TYPE_IMAGE_EMBEDDING: String = "image_embedding"

/** 判断任务在模型选用弹窗中是否显示模型类型胶囊。 */
public fun taskShowsModelTypeBadgeInPicker(taskName: String): Boolean = taskName == TASK_EMBEDDING || taskName == TASK_IMAGE_EMBEDDING

/** 判断模型类型是否属于文本或图片嵌入模型。 */
public fun isEmbeddingModelType(modelType: String): Boolean = modelType == MODEL_TYPE_EMBEDDING || modelType == MODEL_TYPE_IMAGE_EMBEDDING

/** 判断模型与任务是否兼容（嵌入任务与非嵌入任务相互隔离）。 */
public fun isModelCompatibleWithTask(
    taskName: String,
    modelType: String,
): Boolean =
    if (taskName == TASK_EMBEDDING || taskName == TASK_IMAGE_EMBEDDING) {
        isEmbeddingModelType(modelType)
    } else if (taskName == WEB_SEARCH_TASK) {
        false
    } else {
        !isEmbeddingModelType(modelType)
    }

/** 模型配置的只读状态摘要。 */
public data class ModelStatusUiState(
    public val expression: VectorProgressUi? = null,
    public val expressionFailed: Boolean = false,
    public val memory: VectorProgressUi? = null,
    public val memoryFailed: Boolean = false,
    public val usages: Map<String, TaskUsageUi> = emptyMap(),
)
