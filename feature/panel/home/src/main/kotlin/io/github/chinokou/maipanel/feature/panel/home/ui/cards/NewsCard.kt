package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationCenterTab
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.navigation.home.notifications.Notifications
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.panel.home.ui.home.newsSubtitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 公告卡片的 ViewModel（docs/ARCHITECTURE.md §11.1）。
 *
 * 卡片只显示最近的两条公告，「查看全部」直达通知中心公告页签。
 */
@HiltViewModel
internal class NewsCardViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ContentState<List<NewsEntry>>> = MutableStateFlow(ContentState.Loading)
        private var handledRefreshToken: Int = 0

        val state: StateFlow<ContentState<List<NewsEntry>>> = mutableState.asStateFlow()

        init {
            refresh(force = false)
        }

        fun onRefreshSignal(token: Int) {
            if (token == handledRefreshToken) {
                return
            }
            handledRefreshToken = token
            refresh(force = true)
        }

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

@Composable
internal fun newsPresentation(
    scope: HomeCardScope,
    viewModel: NewsCardViewModel = hiltViewModel(key = "news"),
): HomeCardPresentation {
    val state: ContentState<List<NewsEntry>> by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(scope.refreshToken) {
        viewModel.onRefreshSignal(scope.refreshToken)
    }
    val navigator: MaiNavigator = LocalMaiNavigator.current
    val openAllAnnouncements: () -> Unit = {
        navigator.navigate(Notifications(initialTab = NotificationCenterTab.Announcements))
    }
    return HomeCardPresentation(
        visible = true,
        actions = {
            MaiButton(
                text = stringResource(R.string.home_news_open_all),
                onClick = openAllAnnouncements,
                style = MaiButtonStyle.Text,
                size = MaiButtonSize.Small,
            )
        },
        content = {
            NewsBody(
                state = state,
                onRetry = { viewModel.refresh(force = true) },
                onOpenNotice = { noticeId -> navigator.navigate(NotificationDetail(noticeId = noticeId)) },
                onOpenAll = openAllAnnouncements,
                showBottomAction = false,
            )
        },
    )
}

@Composable
internal fun NewsBody(
    state: ContentState<List<NewsEntry>>,
    onRetry: () -> Unit,
    onOpenNotice: (String) -> Unit,
    onOpenAll: () -> Unit,
    showBottomAction: Boolean = true,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        empty = {
            MaiText(
                text = stringResource(R.string.home_news_empty),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        },
    ) { entries: List<NewsEntry> ->
        val visibleEntries: List<NewsEntry> = entries.take(NEWS_PREVIEW_COUNT)
        visibleEntries.forEachIndexed { index, entry ->
            MaiListRow(
                title = entry.title,
                subtitle = newsSubtitle(entry),
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        if (entry.pinned) {
                            MaiTag(
                                text = stringResource(R.string.home_news_pinned),
                                tone = MaiTagTone.Status(MaiStatus.Info),
                            )
                        }
                        MaiIcon(
                            ref = MaiIcons.Navigation.forward,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                onClick = { onOpenNotice(entry.id) },
            )
            if (index < visibleEntries.lastIndex) {
                MaiDivider()
            }
        }
        if (showBottomAction) {
            MaiButton(
                text = stringResource(R.string.home_news_open_all),
                onClick = onOpenAll,
                style = MaiButtonStyle.Text,
                size = MaiButtonSize.Small,
            )
        }
    }
}

@Composable
internal fun NewsCardContent(
    state: ContentState<List<NewsEntry>>,
    onRetry: () -> Unit,
    onOpenNotice: (String) -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCard(
        title = stringResource(R.string.home_news_title),
        icon = MaiIcons.Status.info,
        modifier = modifier,
    ) {
        NewsBody(
            state = state,
            onRetry = onRetry,
            onOpenNotice = onOpenNotice,
            onOpenAll = onOpenAll,
        )
    }
}

private const val NEWS_PREVIEW_COUNT: Int = 2
