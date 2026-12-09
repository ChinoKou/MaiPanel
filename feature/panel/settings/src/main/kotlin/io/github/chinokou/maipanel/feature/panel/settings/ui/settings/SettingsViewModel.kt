package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import io.github.chinokou.maipanel.core.ui.platform.BackgroundSubscriptionUiSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 设置、通知控制与关于共用的 ViewModel（docs/ARCHITECTURE.md §8、§11.1、§12）。
 */
@HiltViewModel
internal class SettingsViewModel
    @Inject
    constructor(
        private val preferencesStore: PreferencesStore,
        private val localeController: LocaleController,
        private val appVersion: AppVersion,
        private val notificationChannelSpecs: Set<@JvmSuppressWildcards NotificationChannelUiSpec>,
        private val backgroundSubscriptionSpecs: Set<@JvmSuppressWildcards BackgroundSubscriptionUiSpec>,
        private val storageDomainRegistry: StorageDomainRegistry,
        private val profileStore: ProfileStore,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val localeTags: MutableStateFlow<List<String>> = MutableStateFlow(localeController.current())
        private val storageSnapshot: MutableStateFlow<StorageSummaryBadge> = MutableStateFlow(StorageSummaryBadge())

        private val sortedChannelSpecs: List<NotificationChannelUiSpec> =
            notificationChannelSpecs
                .filter { spec -> spec.showInSettings }
                .sortedWith(compareBy<NotificationChannelUiSpec> { spec -> spec.order }.thenBy { spec -> spec.channelId })

        private val sortedBackgroundSubscriptionSpecs: List<BackgroundSubscriptionUiSpec> =
            backgroundSubscriptionSpecs.sortedWith(
                compareBy<BackgroundSubscriptionUiSpec> { spec -> spec.order }.thenBy { spec -> spec.subscriptionId },
            )

        val state: StateFlow<SettingsUiState> =
            combine(
                preferencesStore.preferences,
                localeTags,
                storageSnapshot,
            ) { preferences, tags, storage ->
                toUiState(
                    preferences = preferences,
                    tags = tags,
                    storage = storage,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue =
                    toUiState(
                        preferences = AppPreferences(),
                        tags = localeTags.value,
                        storage = storageSnapshot.value,
                    ),
            )

        init {
            refreshStorageSummary()
        }

        fun setThemeMode(mode: ThemeMode) {
            viewModelScope.launch { preferencesStore.update { it.copy(themeMode = mode) } }
        }

        fun setThemeStyle(style: ThemeStyle) {
            viewModelScope.launch { preferencesStore.update { it.copy(themeStyle = style) } }
        }

        fun setDynamicColor(enabled: Boolean) {
            viewModelScope.launch { preferencesStore.update { it.copy(dynamicColor = enabled) } }
        }

        fun setRealtimeBackgroundKeepAlive(enabled: Boolean) {
            viewModelScope.launch {
                preferencesStore.update { current -> current.copy(realtimeBackgroundKeepAlive = enabled) }
            }
        }

        fun setBackgroundSubscriptionEnabled(
            subscriptionId: String,
            enabled: Boolean,
        ) {
            viewModelScope.launch {
                preferencesStore.update { current ->
                    current.withBackgroundSubscription(subscriptionId = subscriptionId, enabled = enabled)
                }
            }
        }

        fun setInAppNotificationBannerEnabled(enabled: Boolean) {
            viewModelScope.launch {
                preferencesStore.update { current -> current.copy(inAppNotificationBannerEnabled = enabled) }
            }
        }

        fun setNotificationChannelEnabled(
            channelId: String,
            enabled: Boolean,
        ) {
            viewModelScope.launch {
                preferencesStore.update { current ->
                    current.withNotificationChannel(channelId = channelId, enabled = enabled)
                }
            }
        }

        fun setLanguage(tags: List<String>) {
            localeController.apply(tags)
            localeTags.value = localeController.current()
        }

        fun refreshStorageSummary() {
            viewModelScope.launch(dispatchers.io) {
                val profiles = profileStore.profiles.first()
                val currentId = profileStore.currentProfileId.first()
                val summaries = storageDomainRegistry.listSummaries(profiles, currentId)
                storageSnapshot.value =
                    StorageSummaryBadge(
                        domainCount = summaries.size,
                        totalBytes = storageDomainRegistry.databaseSizeBytes(),
                    )
            }
        }

        private fun toUiState(
            preferences: AppPreferences,
            tags: List<String>,
            storage: StorageSummaryBadge,
        ): SettingsUiState =
            SettingsUiState(
                themeMode = preferences.themeMode,
                themeStyle = preferences.themeStyle,
                dynamicColor = preferences.dynamicColor,
                localeTags = tags,
                versionText = versionText(version = appVersion),
                coreRangeText = coreRangeText(),
                realtimeBackgroundKeepAlive = preferences.realtimeBackgroundKeepAlive,
                backgroundSubscriptions =
                    sortedBackgroundSubscriptionSpecs.map { spec ->
                        BackgroundSubscriptionSettingUi(
                            subscriptionId = spec.subscriptionId,
                            titleRes = spec.titleRes,
                            descriptionRes = spec.descriptionRes,
                            icon = spec.icon,
                            enabled =
                                preferences.isBackgroundSubscriptionEnabled(
                                    subscriptionId = spec.subscriptionId,
                                    defaultEnabled = spec.defaultEnabled,
                                ),
                            order = spec.order,
                        )
                    },
                inAppNotificationBannerEnabled = preferences.inAppNotificationBannerEnabled,
                autoCheckUpdatesEnabled = preferences.autoCheckUpdatesEnabled,
                updateChannel = preferences.updateChannel,
                notificationChannels =
                    sortedChannelSpecs.map { spec ->
                        NotificationChannelSettingUi(
                            channelId = spec.channelId,
                            titleRes = spec.titleRes,
                            descriptionRes = spec.descriptionRes,
                            icon = spec.icon,
                            enabled =
                                preferences.isNotificationChannelEnabled(
                                    channelId = spec.channelId,
                                    defaultEnabled = spec.defaultEnabled,
                                ),
                            order = spec.order,
                        )
                    },
                storageDomainCount = storage.domainCount,
                storageTotalBytes = storage.totalBytes,
            )

        private data class StorageSummaryBadge(
            val domainCount: Int = 0,
            val totalBytes: Long = 0L,
        )
    }

internal fun versionText(version: AppVersion): String = "${version.name}（${version.code}）"

internal fun coreRangeText(): String {
    val minText: String = CoreCompatibility.MIN_SUPPORTED.toString()
    val maxText: String = CoreCompatibility.MAX_SUPPORTED.toString()
    val base: String = if (minText == maxText) minText else "$minText – $maxText"
    val excluded: List<String> = CoreCompatibility.RULE.sortedExcludedTexts()
    return if (excluded.isEmpty()) base else "$base（! ${excluded.joinToString(", ")}）"
}
