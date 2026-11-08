package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.navigation.notifications.Notifications
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.ui.home.newsSubtitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 公告卡片的 ViewModel（docs/ARCHITECTURE.md §11.1）。
 *
 * 卡片只显示最近的两条公告，"查看全部"进入通知页。
 */
@HiltViewModel
internal class NewsCardViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ContentState<List<NewsEntry>>> = MutableStateFlow(ContentState.Loading)
        private var handledRefreshToken: Int = 0

        /** 卡片状态。 */
        val state: StateFlow<ContentState<List<NewsEntry>>> = mutableState.asStateFlow()

        init {
            refresh(force = false)
        }

        /** 下拉刷新：同一刷新计数只处理一次。 */
        fun onRefreshSignal(token: Int) {
            if (token == handledRefreshToken) {
                return
            }
            handledRefreshToken = token
            refresh(force = true)
        }

        /** 重新读取公告；[force] 为 true 时跳过服务端缓存。 */
        fun refresh(force: Boolean = true) {
            viewModelScope.launch {
                when (val result = repository.news(force = force)) {
                    is ApiResult.Success -> {
                        mutableState.value =
                            if (result.value.isEmpty()) {
                                ContentState.Empty
                            } else {
                                ContentState.Content(result.value)
                            }
                    }

                    is ApiResult.Failure -> {
                        mutableState.value = failedState(mutableState.value, result.error)
                    }
                }
            }
        }
    }

private fun failedState(
    current: ContentState<List<NewsEntry>>,
    error: ApiError,
): ContentState<List<NewsEntry>> =
    if (current is ContentState.Content) {
        current.copy(partialErrors = listOf(error))
    } else {
        ContentState.Failed(error)
    }

/**
 * 公告卡的一次准备（docs/ARCHITECTURE.md §11.2）。
 *
 * @param scope 卡片可用的条件。
 * @param viewModel 卡片自己的 ViewModel。
 */
@Composable
internal fun newsPresentation(
    scope: HomeCardScope,
    viewModel: NewsCardViewModel = hiltViewModel(key = "news"),
): HomeCardPresentation {
    val state: ContentState<List<NewsEntry>> by viewModel.state.collectAsStateWithLifecycle()
    HomeBenchmarkData("news", state, (state as? ContentState.Content)?.value?.size ?: 0)
    LaunchedEffect(scope.refreshToken) {
        viewModel.onRefreshSignal(scope.refreshToken)
    }
    val navigator: MaiNavigator = LocalMaiNavigator.current
    return HomeCardPresentation(
        visible = true,
        content = {
            NewsBody(
                state = state,
                onRetry = { viewModel.refresh(force = true) },
                onViewRawData = state.viewRawData(navigator),
                onOpenNotice = { noticeId -> navigator.navigate(NotificationDetail(noticeId = noticeId)) },
                onOpenAll = { navigator.navigate(Notifications) },
            )
        },
    )
}

/** 公告卡的正文；卡片外框由宿主创建。 */
@Composable
internal fun NewsBody(
    state: ContentState<List<NewsEntry>>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    onOpenNotice: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        onViewRawData = onViewRawData,
        empty = {
            MaiText(
                text = stringResource(R.string.home_news_empty),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
        },
    ) { entries: List<NewsEntry> ->
        entries.take(NEWS_PREVIEW_COUNT).forEach { entry ->
            MaiListRow(
                title = entry.title,
                subtitle = newsSubtitle(entry),
                trailing =
                    if (entry.pinned) {
                        {
                            MaiStatusPill(
                                text = stringResource(R.string.home_news_pinned),
                                status = MaiStatus.Info,
                            )
                        }
                    } else {
                        null
                    },
                onClick = { onOpenNotice(entry.id) },
            )
        }
        MaiButton(
            text = stringResource(R.string.home_news_open_all),
            onClick = onOpenAll,
            style = MaiButtonStyle.Text,
        )
    }
}

/** 公告卡的内容；带外框，供诊断页与预览使用。 */
@Composable
internal fun NewsCardContent(
    state: ContentState<List<NewsEntry>>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    onOpenNotice: (String) -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCard(title = stringResource(R.string.home_news_title), modifier = modifier) {
        NewsBody(
            state = state,
            onRetry = onRetry,
            onViewRawData = onViewRawData,
            onOpenNotice = onOpenNotice,
            onOpenAll = onOpenAll,
        )
    }
}

/** 卡片上最多显示几条公告。 */
private const val NEWS_PREVIEW_COUNT: Int = 2
