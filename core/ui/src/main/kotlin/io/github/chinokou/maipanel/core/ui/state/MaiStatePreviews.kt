package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import java.time.Duration

private val sampleRequest: RequestSummary = RequestSummary(method = "GET", pathTemplate = "/api/webui/health")

/** 状态容器的全部状态预览（docs/ARCHITECTURE.md §11.10 第 1 条）。 */
@MaiPreviews
@Composable
private fun MaiStateContainerPreview() {
    MaiPreviewSurface {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            MaiStateContainerSample(state = ContentState.Loading, onRetry = {})
            MaiStateContainerSample(state = ContentState.Empty, onRetry = {})
            MaiStateContainerSample(
                state =
                    ContentState.Content(
                        value = "内容",
                        partialErrors = listOf(ApiError.Network(request = sampleRequest, failure = NetworkFailure.Timeout)),
                    ),
                onRetry = {},
            )
            MaiStateContainerSample(
                state =
                    ContentState.Failed(
                        error = ApiError.Http(request = sampleRequest, status = 503, message = "服务不可用"),
                    ),
                onRetry = {},
            )
            MaiStateContainerSample(
                state =
                    ContentState.Failed(
                        error =
                            ApiError.Validation(
                                request = sampleRequest,
                                fieldErrors = listOf(FieldError(location = listOf("mode"), message = "必填", type = null)),
                                message = null,
                            ),
                    ),
                onRetry = {},
            )
            MaiStateContainerSample(
                state = ContentState.Failed(error = ApiError.Unauthorized(request = sampleRequest)),
                onRetry = {},
            )
            MaiStateContainerSample(
                state =
                    ContentState.Failed(
                        error = ApiError.RateLimited(request = sampleRequest, retryAfter = Duration.ofSeconds(30)),
                    ),
                onRetry = {},
            )
            MaiStateContainerSample(
                state =
                    ContentState.Failed(
                        error = ApiError.Contract(request = sampleRequest, reason = "缺少字段 data"),
                    ),
                onRetry = {},
                onViewRawData = {},
            )
        }
    }
}

/** 提交状态的全部状态预览。 */
@MaiPreviews
@Composable
private fun MaiSubmitFeedbackPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.section)) {
            MaiSubmitFeedback(state = SubmitState.Submitting, onDismiss = {})
            MaiSubmitFeedback(state = SubmitState.Succeeded, onDismiss = {})
            MaiSubmitFeedback(
                state =
                    SubmitState.Failed(
                        error = ApiError.Business(request = sampleRequest, message = "服务端拒绝了这次操作"),
                    ),
                onDismiss = {},
            )
        }
    }
}

@Composable
private fun MaiStateContainerSample(
    state: ContentState<String>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)? = null,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        onViewRawData = onViewRawData,
        empty = {
            MaiEmptyState(
                title = "还没有内容",
                description = "读取完成后会显示在这里。",
                actionLabel = "刷新",
                onAction = onRetry,
            )
        },
        content = { value ->
            MaiCard(title = "内容") { MaiText(text = value) }
        },
    )
}
