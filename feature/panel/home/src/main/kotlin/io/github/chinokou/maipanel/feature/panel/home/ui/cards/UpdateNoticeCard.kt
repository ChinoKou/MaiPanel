package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeState
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** 更新提示卡片的 ViewModel。 */
@HiltViewModel
internal class UpdateNoticeCardViewModel
    @Inject
    constructor(
        private val repository: UpdateNoticeRepository,
    ) : ViewModel() {
        val state: StateFlow<UpdateNoticeState> = repository.state

        fun refresh() {
            repository.refresh()
        }
    }

@Composable
internal fun updateNoticePresentation(
    scope: HomeCardScope,
    viewModel: UpdateNoticeCardViewModel = hiltViewModel(key = "update-notice"),
): HomeCardPresentation {
    val shared: UpdateNoticeState by viewModel.state.collectAsStateWithLifecycle()
    val navigator: MaiNavigator = LocalMaiNavigator.current
    return HomeCardPresentation(
        visible = shared.notice != ContentState.Empty,
        content = {
            UpdateNoticeBody(
                notice = shared.notice,
                onRetry = viewModel::refresh,
                onOpenDetail = { navigator.navigate(NotificationDetail(noticeId = UPDATE_NOTICE_ID)) },
            )
        },
    )
}

@Composable
internal fun UpdateNoticeBody(
    notice: ContentState<UpdateNotice>,
    onRetry: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    MaiStateContainer(
        state = notice,
        onRetry = onRetry,
        empty = {},
    ) { value: UpdateNotice ->
        val summary: String =
            if (value.versions.isNotEmpty()) {
                stringResource(R.string.home_update_versions, value.versions.joinToString(", "))
            } else {
                stringResource(R.string.home_update_title)
            }
        MaiBanner(
            title = summary,
            status = MaiStatus.Warning,
            actionLabel = stringResource(R.string.home_action_view_detail),
            onAction = onOpenDetail,
        )
    }
}

@Composable
internal fun UpdateNoticeCardContent(
    notice: ContentState<UpdateNotice>,
    onRetry: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCard(
        title = stringResource(R.string.home_update_title),
        icon = MaiIcons.Status.warning,
        accentColor = MaiColor.warning,
        modifier = modifier,
    ) {
        UpdateNoticeBody(
            notice = notice,
            onRetry = onRetry,
            onOpenDetail = onOpenDetail,
        )
    }
}
