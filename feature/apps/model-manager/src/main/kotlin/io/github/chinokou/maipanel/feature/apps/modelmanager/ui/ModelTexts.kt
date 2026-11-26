package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelWarning
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_ANYSEARCH
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_DEEPSEEK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_EXA
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_FIRECRAWL
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_STEPSEARCH_MCP
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_TAVILY
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK

/** 任务名称的显示文字。 */
@Composable
internal fun taskLabel(name: String): String =
    when (name) {
        "replyer" -> stringResource(R.string.config_model_task_replyer)
        "planner" -> stringResource(R.string.config_model_task_planner)
        "memory", "a_memorix" -> stringResource(R.string.config_model_task_memory)
        "learner" -> stringResource(R.string.config_model_task_learner)
        "fast_model" -> stringResource(R.string.config_model_task_fast_model)
        "emoji" -> stringResource(R.string.config_model_task_emoji)
        "utils" -> stringResource(R.string.config_model_task_utils)
        "utils_small" -> stringResource(R.string.config_model_task_utils_small)
        "tool_use" -> stringResource(R.string.config_model_task_tool_use)
        "vlm" -> stringResource(R.string.config_model_task_vlm)
        "voice" -> stringResource(R.string.config_model_task_voice)
        "embedding" -> stringResource(R.string.config_model_task_embedding)
        "image_embedding" -> stringResource(R.string.config_model_task_image_embedding)
        "drawing" -> stringResource(R.string.config_model_task_drawing)
        "proactive" -> stringResource(R.string.config_model_task_proactive)
        WEB_SEARCH_TASK -> stringResource(R.string.config_model_task_web_search)
        else -> name
    }

/** 任务用途的说明文字。 */
@Composable
internal fun taskDescription(name: String): String =
    when (name) {
        "replyer" -> stringResource(R.string.config_model_task_desc_replyer)
        "planner" -> stringResource(R.string.config_model_task_desc_planner)
        "memory", "a_memorix" -> stringResource(R.string.config_model_task_desc_memory)
        "learner" -> stringResource(R.string.config_model_task_desc_learner)
        "fast_model" -> stringResource(R.string.config_model_task_desc_fast_model)
        "emoji" -> stringResource(R.string.config_model_task_desc_emoji)
        "utils" -> stringResource(R.string.config_model_task_desc_utils)
        "utils_small" -> stringResource(R.string.config_model_task_desc_utils_small)
        "tool_use" -> stringResource(R.string.config_model_task_desc_tool_use)
        "vlm" -> stringResource(R.string.config_model_task_desc_vlm)
        "voice" -> stringResource(R.string.config_model_task_desc_voice)
        "embedding" -> stringResource(R.string.config_model_task_desc_embedding)
        "image_embedding" -> stringResource(R.string.config_model_task_desc_image_embedding)
        "drawing" -> stringResource(R.string.config_model_task_desc_drawing)
        "proactive" -> stringResource(R.string.config_model_task_desc_proactive)
        WEB_SEARCH_TASK -> stringResource(R.string.config_model_task_desc_web_search)
        else -> ""
    }

/** 任务图标。 */
internal fun taskIcon(name: String): MaiIconRef =
    when (name) {
        "replyer" -> MaiIcons.BotSettings.chat
        "planner" -> MaiIcons.BotSettings.capabilities
        "memory", "a_memorix" -> MaiIcons.BotSettings.memory
        "learner" -> MaiIcons.BotSettings.expression
        "fast_model" -> MaiIcons.BotSettings.replyTiming
        "emoji" -> MaiIcons.BotSettings.emoji
        "utils", "utils_small" -> MaiIcons.Domain.config
        "tool_use" -> MaiIcons.Domain.expert
        "vlm", "drawing" -> MaiIcons.BotSettings.visual
        "voice" -> MaiIcons.BotSettings.voice
        "embedding", "image_embedding" -> MaiIcons.Domain.memory
        "proactive" -> MaiIcons.BotSettings.replyStyle
        WEB_SEARCH_TASK -> MaiIcons.Domain.connection
        else -> MaiIcons.Domain.models
    }

/** 选择策略的显示文字。 */
@Composable
internal fun selectionStrategyLabel(strategy: String?): String =
    when (strategy) {
        "balance", null, "" -> stringResource(R.string.config_model_strategy_balance)
        "random" -> stringResource(R.string.config_model_strategy_random)
        "sequential" -> stringResource(R.string.config_model_strategy_sequential)
        else -> strategy
    }

/** 警告的显示文字。 */
@Composable
internal fun warningText(warning: ModelWarning): String =
    when (warning) {
        is ModelWarning.InvalidModelReference -> {
            stringResource(R.string.config_model_warning_invalid_model, taskLabel(warning.taskName), warning.modelName)
        }

        is ModelWarning.InvalidWebServiceReference -> {
            stringResource(R.string.config_model_warning_invalid_web, taskLabel(warning.taskName), warning.serviceName)
        }

        is ModelWarning.TaskWithoutModels -> {
            stringResource(R.string.config_model_warning_task_without_models, taskLabel(warning.taskName))
        }

        is ModelWarning.InvalidProviderReference -> {
            stringResource(R.string.config_model_warning_invalid_provider, warning.modelName, warning.providerName)
        }
    }

/** 领域拒绝原因的显示文字。 */
@Composable
internal fun violationText(violation: ConfigViolation): String =
    when (violation) {
        ConfigViolation.EmptyProviderName -> {
            stringResource(R.string.config_model_violation_provider_name)
        }

        ConfigViolation.InvalidProviderInput -> {
            stringResource(R.string.config_model_violation_provider_input)
        }

        is ConfigViolation.DuplicateProviderName -> {
            stringResource(R.string.config_model_violation_provider_duplicate, violation.name)
        }

        is ConfigViolation.ProviderInUse -> {
            stringResource(
                R.string.config_model_violation_provider_in_use,
                violation.name,
                violation.modelNames.joinToString(separator = "、"),
            )
        }

        ConfigViolation.LastProvider -> {
            stringResource(R.string.config_model_violation_last_provider)
        }

        ConfigViolation.EmptyModelName -> {
            stringResource(R.string.config_model_violation_model_name)
        }

        is ConfigViolation.DuplicateModelName -> {
            stringResource(R.string.config_model_violation_model_duplicate, violation.name)
        }

        is ConfigViolation.ModelInUse -> {
            stringResource(
                R.string.config_model_violation_model_in_use,
                violation.name,
                violation.taskNames.joinToString(separator = "、"),
            )
        }

        is ConfigViolation.WebServiceInUse -> {
            stringResource(R.string.config_model_violation_web_in_use, violation.name)
        }

        is ConfigViolation.InvalidWebServiceName -> {
            stringResource(R.string.config_model_violation_web_name, violation.name)
        }

        ConfigViolation.InvalidWebPreviewChars -> {
            stringResource(R.string.config_model_violation_web_preview)
        }

        ConfigViolation.InvalidWebServerRef -> {
            stringResource(R.string.config_model_violation_web_server_ref)
        }

        is ConfigViolation.InvalidWebApiKey -> {
            stringResource(
                if (violation.fromProvider) {
                    R.string.config_model_violation_web_provider_key
                } else {
                    R.string.config_model_violation_web_api_key
                },
            )
        }

        ConfigViolation.InvalidWebTimeout -> {
            stringResource(R.string.config_model_violation_web_timeout)
        }

        ConfigViolation.InvalidWebBaseUrl -> {
            stringResource(R.string.config_model_violation_web_base_url)
        }

        is ConfigViolation.ModelReferenceMissing -> {
            stringResource(
                R.string.config_model_violation_model_missing,
                taskLabel(violation.taskName),
                violation.modelName,
            )
        }
    }

/** 联网服务商的显示名称。 */
internal fun webAdapterLabel(adapter: String): String =
    when (adapter) {
        WEB_ADAPTER_DEEPSEEK -> "DeepSeek"
        WEB_ADAPTER_TAVILY -> "Tavily"
        WEB_ADAPTER_STEPSEARCH_MCP -> "StepSearch MCP"
        WEB_ADAPTER_ANYSEARCH -> "AnySearch"
        WEB_ADAPTER_EXA -> "Exa"
        WEB_ADAPTER_FIRECRAWL -> "Firecrawl"
        else -> adapter
    }

/** 联网搜索或网页提取深度的显示名称。 */
@Composable
internal fun webDepthLabel(depth: String): String =
    when (depth) {
        "basic" -> stringResource(R.string.config_model_web_depth_basic)
        "advanced" -> stringResource(R.string.config_model_web_depth_advanced)
        "fast" -> stringResource(R.string.config_model_web_depth_fast)
        "ultra-fast" -> stringResource(R.string.config_model_web_depth_ultra_fast)
        else -> depth
    }

/** 模型类型的显示文字。 */
@Composable
internal fun modelTypeLabel(type: String): String =
    when (type) {
        "llm" -> stringResource(R.string.config_model_type_llm)
        "embedding" -> stringResource(R.string.config_model_type_embedding)
        "image_embedding" -> stringResource(R.string.config_model_type_image_embedding)
        "vlm" -> stringResource(R.string.config_model_type_vlm)
        else -> type
    }

/** 模型类型的展示图标。 */
internal fun modelTypeIcon(type: String): MaiIconRef =
    when (type) {
        "embedding", "image_embedding" -> MaiIcons.Domain.memory
        "vlm" -> MaiIcons.BotSettings.visual
        else -> MaiIcons.Domain.models
    }

/** 向量构建状态的显示文字。 */
@Composable
internal fun vectorStatusLabel(status: String): String =
    when (status) {
        "disabled" -> stringResource(R.string.config_model_vector_disabled)
        "unconfigured" -> stringResource(R.string.config_model_vector_unconfigured)
        "waiting_profile" -> stringResource(R.string.config_model_vector_waiting_profile)
        "completed" -> stringResource(R.string.config_model_vector_completed)
        "running" -> stringResource(R.string.config_model_vector_running)
        "pending" -> stringResource(R.string.config_model_vector_pending)
        "failed" -> stringResource(R.string.config_model_vector_failed)
        else -> status
    }
