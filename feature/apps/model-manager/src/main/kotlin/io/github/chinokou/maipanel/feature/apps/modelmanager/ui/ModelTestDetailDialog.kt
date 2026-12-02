package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewBox
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R

/** 展示单模型最近一次能力测试结果的详情弹窗。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelTestDetailDialog(
    modelName: String,
    testState: ModelTestUiState,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = "${stringResource(R.string.config_model_test_detail_title)} · $modelName",
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ConfigTestTags.MODEL_TEST_DETAIL),
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                when (testState) {
                    ModelTestUiState.Running -> {
                        MaiText(
                            text = stringResource(R.string.config_model_test_running),
                            role = MaiTextRole.Body,
                        )
                    }

                    is ModelTestUiState.Failed -> {
                        MaiTag(
                            text = stringResource(R.string.config_model_test_fail),
                            tone = MaiTagTone.Status(MaiStatus.Danger),
                        )
                        DetailOutputBlock(
                            label = stringResource(R.string.config_model_test_error_title),
                            content = testState.detail.ifBlank { stringResource(R.string.config_model_unknown) },
                            isDanger = true,
                        )
                    }

                    is ModelTestUiState.Success -> {
                        val isEmbedding: Boolean =
                            testState.testKind == TEST_KIND_TEXT_EMBEDDING ||
                                testState.testKind == TEST_KIND_IMAGE_EMBEDDING ||
                                testState.embeddingPairs.isNotEmpty()
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        ) {
                            MaiTag(
                                text = stringResource(R.string.config_model_test_pass),
                                tone = MaiTagTone.Status(MaiStatus.Success),
                            )
                            testState.latencyMillis?.let { latency ->
                                MaiKeyValueTag(
                                    label = stringResource(R.string.config_model_test_latency_label),
                                    value = "${latency.toInt()} ms",
                                )
                            }
                            if (!isEmbedding) {
                                MaiKeyValueTag(
                                    label = stringResource(R.string.config_model_test_tokens_label),
                                    value =
                                        stringResource(
                                            R.string.config_model_test_tokens_value,
                                            testState.promptTokens,
                                            testState.completionTokens,
                                        ),
                                    monospacedValue = false,
                                )
                                MaiTag(
                                    text =
                                        stringResource(
                                            if (testState.visualTested) {
                                                R.string.config_model_test_visual_yes
                                            } else {
                                                R.string.config_model_test_visual_no
                                            },
                                        ),
                                )
                                if (testState.testKind != TEST_KIND_REPLYER) {
                                    MaiTag(
                                        text =
                                            stringResource(
                                                if (testState.toolCallOk || testState.toolCalls.isNotEmpty()) {
                                                    R.string.config_model_test_tool_call_ok
                                                } else {
                                                    R.string.config_model_test_tool_call_none
                                                },
                                            ),
                                        tone =
                                            MaiTagTone.Status(
                                                if (testState.toolCallOk || testState.toolCalls.isNotEmpty()) {
                                                    MaiStatus.Success
                                                } else {
                                                    MaiStatus.Warning
                                                },
                                            ),
                                    )
                                }
                            }
                        }

                        if (isEmbedding && testState.embeddingPairs.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                                MaiText(
                                    text =
                                        stringResource(
                                            R.string.config_model_test_embedding_pairs,
                                            testState.embeddingDimension?.toString() ?: "—",
                                        ),
                                    role = MaiTextRole.Subtitle,
                                )
                                testState.embeddingPairs.forEach { pair ->
                                    MaiSurface(
                                        kind = MaiSurfaceKind.Screen,
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            MaiText(
                                                text = pair.label,
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.ScreenContent,
                                                modifier = Modifier.weight(1f),
                                            )
                                            MaiText(
                                                text = String.format(java.util.Locale.ROOT, "%.4f", pair.similarity),
                                                role = MaiTextRole.Number,
                                                tone = MaiTextTone.ScreenContent,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!isEmbedding && testState.toolCalls.isNotEmpty()) {
                            DetailOutputBlock(
                                label = stringResource(R.string.config_model_test_tool_call_label),
                                content = testState.toolCalls.joinToString(separator = "\n"),
                            )
                        }

                        if (testState.reasoning.isNotBlank()) {
                            DetailOutputBlock(
                                label = stringResource(R.string.config_model_test_reasoning_title),
                                content = testState.reasoning,
                            )
                        }

                        DetailOutputBlock(
                            label = stringResource(R.string.config_model_test_response_title),
                            content = testState.response.ifBlank { stringResource(R.string.config_model_test_no_output) },
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
        },
    )
}

@Composable
private fun DetailOutputBlock(
    label: String,
    content: String,
    isDanger: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        MaiText(text = label, role = MaiTextRole.Subtitle)
        MaiCodePreviewBox(
            text = content,
            surface = MaiCodePreviewSurface.Screen,
            contentPadding = PaddingValues(MaiSpacing.inline),
            textColor = if (isDanger) MaiColor.dangerText else null,
        )
    }
}

private const val TEST_KIND_TEXT_EMBEDDING: String = "text_embedding"
private const val TEST_KIND_IMAGE_EMBEDDING: String = "image_embedding"
private const val TEST_KIND_REPLYER: String = "replyer"
