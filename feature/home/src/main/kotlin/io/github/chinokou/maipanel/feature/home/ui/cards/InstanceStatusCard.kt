package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.home.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.home.ui.home.instantText
import io.github.chinokou.maipanel.feature.home.ui.home.uptimeText
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 实例状态卡片的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。
 *
 * 页面在前台收集 [statusUpdates] 时立即读取一次，之后每 30 秒读取一次；离开前台时收集取消、轮询停止。
 */
@HiltViewModel
internal class InstanceStatusCardViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ContentState<InstanceStatus>> = MutableStateFlow(ContentState.Loading)

        /** 卡片状态。 */
        val state: StateFlow<ContentState<InstanceStatus>> = mutableState.asStateFlow()

        /** 实例状态的读取节奏：收集时立即读取一次，之后每 30 秒读取一次。 */
        fun statusUpdates(): Flow<Unit> =
            flow {
                while (currentCoroutineContext().isActive) {
                    readStatus()
                    emit(Unit)
                    delay(STATUS_POLL_INTERVAL_MILLIS)
                }
            }

        /** 手动重试。 */
        fun refresh() {
            viewModelScope.launch { readStatus() }
        }

        private suspend fun readStatus() {
            when (val result = repository.instanceStatus()) {
                is ApiResult.Success -> {
                    mutableState.update { ContentState.Content(result.value) }
                }

                is ApiResult.Failure -> {
                    mutableState.update { state -> state.orFailure(result.error) }
                }
            }
        }

        private companion object {
            /** 实例状态的轮询间隔。 */
            private const val STATUS_POLL_INTERVAL_MILLIS: Long = 30_000L
        }
    }

/** 已有内容时保留旧数据并记录本次失败；没有内容时转为失败状态。 */
private fun <T> ContentState<T>.orFailure(error: ApiError): ContentState<T> =
    if (this is ContentState.Content) {
        copy(partialErrors = listOf(error))
    } else {
        ContentState.Failed(error)
    }

/**
 * 实例状态卡片（docs/ARCHITECTURE.md §7.1 的系统行）。
 *
 * @param modifier 修饰符。
 * @param viewModel 卡片自己的 ViewModel；键取卡片标识，避免与其他卡片共享实例。
 */
@Composable
internal fun InstanceStatusCard(
    modifier: Modifier = Modifier,
    viewModel: InstanceStatusCardViewModel = hiltViewModel(key = "instance-status"),
) {
    val state: ContentState<InstanceStatus> by viewModel.state.collectAsStateWithLifecycle()
    HomeBenchmarkData("instance-status", state, if (state is ContentState.Content) 1 else 0)
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    val navigator: MaiNavigator = LocalMaiNavigator.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.statusUpdates().collect { }
        }
    }
    InstanceStatusCardContent(
        state = state,
        onRetry = viewModel::refresh,
        onViewRawData = state.viewRawData(navigator),
        modifier = modifier,
    )
}

/** 实例状态卡片的内容；状态由调用方给出，便于预览与截图测试。 */
@Composable
internal fun InstanceStatusCardContent(
    state: ContentState<InstanceStatus>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MaiCard(title = stringResource(R.string.home_status_title), modifier = modifier) {
        MaiStateContainer(
            state = state,
            onRetry = onRetry,
            onViewRawData = onViewRawData,
            empty = {},
        ) { status: InstanceStatus ->
            MaiStatusPill(
                text =
                    stringResource(
                        if (status.running) R.string.home_status_running else R.string.home_status_stopped,
                    ),
                status = if (status.running) MaiStatus.Success else MaiStatus.Danger,
            )
            MaiText(
                text = stringResource(R.string.home_status_uptime, uptimeText(status.uptime)),
                role = MaiTextRole.Body,
            )
            MaiText(
                text = stringResource(R.string.home_status_version, status.version),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            status.startedAt?.let { startedAt ->
                MaiText(
                    text = stringResource(R.string.home_status_started_at, instantText(startedAt)),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
    }
}

/** 失败状态的原始数据入口；其他状态返回 null。 */
@Composable
internal fun ContentState<*>.viewRawData(navigator: MaiNavigator): (() -> Unit)? {
    val request: RequestSummary = (this as? ContentState.Failed)?.error?.request ?: return null
    return {
        navigator.navigate(rawDataPrefill(method = request.method, pathTemplate = request.pathTemplate))
    }
}
