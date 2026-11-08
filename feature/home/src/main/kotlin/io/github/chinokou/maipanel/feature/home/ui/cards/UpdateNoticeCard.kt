package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeState
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * 更新提示卡片的 ViewModel。
 *
 * 卡片不自己保存状态，只读共享来源 [UpdateNoticeRepository]；确认在通知详情页完成，成功后卡片与角标
 * 随共享状态一起消失。
 */
@HiltViewModel
internal class UpdateNoticeCardViewModel
    @Inject
    constructor(
        private val repository: UpdateNoticeRepository,
    ) : ViewModel() {
        /** 共享的更新提示状态。 */
        val state: StateFlow<UpdateNoticeState> = repository.state

        /** 重新读取更新提示；已有请求进行中时不重复发出。 */
        fun refresh() {
            repository.refresh()
        }
    }

/**
 * 更新提示卡的一次准备（docs/ARCHITECTURE.md §11.2）。
 *
 * 没有待展示内容时返回不可见，宿主不创建卡片项；加载、失败与有内容都保留卡片。
 *
 * @param scope 卡片可用的条件。
 * @param viewModel 卡片自己的 ViewModel。
 */
@Composable
internal fun updateNoticePresentation(
    scope: HomeCardScope,
    viewModel: UpdateNoticeCardViewModel = hiltViewModel(key = "update-notice"),
): HomeCardPresentation {
    val shared: UpdateNoticeState by viewModel.state.collectAsStateWithLifecycle()
    HomeBenchmarkData("update-notice", shared.notice, if (shared.notice is ContentState.Content) 1 else 0)
    val navigator: MaiNavigator = LocalMaiNavigator.current
    return HomeCardPresentation(
        visible = shared.notice != ContentState.Empty,
        content = {
            UpdateNoticeBody(
                notice = shared.notice,
                onRetry = viewModel::refresh,
                onViewRawData = shared.notice.viewRawData(navigator),
                onOpenDetail = { navigator.navigate(NotificationDetail(noticeId = UPDATE_NOTICE_ID)) },
            )
        },
    )
}

/** 更新提示的正文；卡片外框由宿主创建。 */
@Composable
internal fun UpdateNoticeBody(
    notice: ContentState<UpdateNotice>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    onOpenDetail: () -> Unit,
) {
    MaiStateContainer(
        state = notice,
        onRetry = onRetry,
        onViewRawData = onViewRawData,
        empty = {},
    ) { value: UpdateNotice ->
        if (value.versions.isNotEmpty()) {
            MaiText(
                text = stringResource(R.string.home_update_versions, value.versions.joinToString(", ")),
                role = MaiTextRole.Body,
            )
        }
        MaiButton(
            text = stringResource(R.string.home_action_view_detail),
            onClick = onOpenDetail,
            style = MaiButtonStyle.Secondary,
        )
    }
}

/** 更新提示卡片的内容；带外框，供诊断页与预览使用。 */
@Composable
internal fun UpdateNoticeCardContent(
    notice: ContentState<UpdateNotice>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCard(title = stringResource(R.string.home_update_title), modifier = modifier) {
        UpdateNoticeBody(
            notice = notice,
            onRetry = onRetry,
            onViewRawData = onViewRawData,
            onOpenDetail = onOpenDetail,
        )
    }
}
