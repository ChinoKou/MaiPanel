package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.resolveNotification
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 通知中心的状态管理（docs/ARCHITECTURE.md §11.2、§12）。
 */
@HiltViewModel
internal class NotificationsViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
        private val noticeRepository: UpdateNoticeRepository,
        private val inboxStore: NotificationInboxStore,
        private val profileStore: ProfileStore,
        private val moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<NotificationsUiState> =
            MutableStateFlow(NotificationsUiState())

        private val latestEntriesById: MutableStateFlow<Map<String, StoredNotificationEntry>> =
            MutableStateFlow(emptyMap())

        val state: StateFlow<NotificationsUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                noticeRepository.state.collect { shared ->
                    mutableState.update { state -> state.copy(updateNotice = shared) }
                }
            }
            viewModelScope.launch {
                inboxStore.observeAll().collect { entries ->
                    latestEntriesById.value = entries.associateBy { entry -> entry.id }
                    mutableState.update { state ->
                        state.copy(
                            inboxEntries = entries.map { entry -> entry.toUiItem() },
                            unreadInboxCount = entries.count { entry -> !entry.read },
                        )
                    }
                }
            }
            refreshNews(force = false)
            noticeRepository.refresh()
        }

        fun refresh() {
            refreshNews(force = true)
            noticeRepository.refresh()
        }

        fun markInboxRead(id: String) {
            viewModelScope.launch {
                inboxStore.markRead(id)
            }
        }

        fun markAllInboxRead() {
            viewModelScope.launch {
                inboxStore.markAllRead()
            }
        }

        fun deleteInboxEntry(id: String) {
            viewModelScope.launch {
                inboxStore.delete(id)
            }
        }

        fun clearReadInbox() {
            viewModelScope.launch {
                inboxStore.clearRead()
            }
        }

        suspend fun resolveInboxDestination(entryId: String): Destination? {
            val entry: StoredNotificationEntry = latestEntriesById.value[entryId] ?: return null
            inboxStore.markRead(entryId)
            val appId: String? = entry.targetAppId
            val sourceProfileId: String? = entry.targetProfileId
            if (!appId.isNullOrBlank() && !sourceProfileId.isNullOrBlank()) {
                val currentProfileId: String =
                    profileStore.currentProfileId
                        .first()
                        ?.value
                        .orEmpty()
                moduleDescriptors
                    .resolveNotification(
                        ApplicationNotificationTarget(appId, sourceProfileId),
                        currentProfileId,
                    )?.let { return it }
            }
            return when (entry.targetRouteKey) {
                SystemNotificationRoutes.PANEL_LOGS -> PanelLogs
                SystemNotificationRoutes.STORAGE -> LocalStorage(profileId = entry.profileId.ifBlank { null })
                else -> null
            }
        }

        private fun StoredNotificationEntry.toUiItem(): InboxNotificationItem =
            InboxNotificationItem(
                id = id,
                channelId = channelId,
                title = title,
                body = body,
                details = details,
                severity = severity,
                timestampEpochMillis = timestampEpochMillis,
                read = read,
                hasNavigationTarget =
                    (!targetAppId.isNullOrBlank() && !targetProfileId.isNullOrBlank()) || !targetRouteKey.isNullOrBlank(),
            )

        private fun refreshNews(force: Boolean) {
            if (!force && mutableState.value.news is ContentState.Content) {
                return
            }
            mutableState.update { state -> state.copy(news = ContentState.Loading) }
            viewModelScope.launch {
                val result: ApiResult<List<NewsEntry>> = repository.news(force = force)
                mutableState.update { state ->
                    val mapped: ContentState<List<NewsEntry>> =
                        when (result) {
                            is ApiResult.Success -> {
                                if (result.value.isEmpty()) ContentState.Empty else ContentState.Content(result.value)
                            }

                            is ApiResult.Failure -> {
                                failedNews(state.news, result.error)
                            }
                        }
                    state.copy(news = mapped)
                }
            }
        }
    }
