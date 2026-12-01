package io.github.chinokou.maipanel.core.data.panel.settings

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 基于 Room 3 的面板全局设置、首页布局与策略/渠道空表默认回退测试（docs/ARCHITECTURE.md §8）。 */
class PreferencesStoreTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun freshDatabaseGivesDefaultsAndFallsBackWhenPolicyOrChannelRowsAbsent() {
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomPreferencesStore(db)
                val prefs: AppPreferences = store.preferences.first()

                assertEquals(AppPreferences(), prefs)
                assertTrue(prefs.domainPolicies.isEmpty())
                assertTrue(prefs.notificationChannelsEnabled.isEmpty())
                assertTrue(prefs.backgroundSubscriptionsEnabled.isEmpty())
                val customDefault = DomainStoragePolicy(enabled = false, retentionDays = 14, maxCount = 2_000)
                assertEquals(customDefault, prefs.policyFor(StorageDomainIds.PANEL_LOGS, defaults = customDefault))
                assertTrue(prefs.isNotificationChannelEnabled("system_crash", defaultEnabled = true))
                assertFalse(prefs.isNotificationChannelEnabled("logs_error", defaultEnabled = false))
                assertFalse(prefs.isBackgroundSubscriptionEnabled(StorageDomainIds.APP_LOGS, defaultEnabled = false))
                assertTrue(prefs.isBackgroundSubscriptionEnabled("custom_sub", defaultEnabled = true))
            }
        }
    }

    @Test
    fun updatesPersistAcrossAllFiveTablesAndDatabaseReopen() {
        runBlocking {
            val dir = tempFolder.newFolder("prefs").toPath()
            val policy = DomainStoragePolicy(enabled = false, retentionDays = 30, maxCount = 10_000)

            TestMaiPanelDatabase.create(dir).use { db ->
                val store = RoomPreferencesStore(db)
                store.update { current ->
                    current
                        .copy(
                            themeMode = ThemeMode.Dark,
                            themeStyle = ThemeStyle.Original,
                            dynamicColor = false,
                            homeModuleIds = listOf("logs", "bot-settings"),
                            hiddenModuleIds = setOf("model-manager"),
                            homeCardIds = listOf("news"),
                            hiddenCardIds = setOf("instance-status"),
                            navModuleIds = listOf("logs"),
                            navModulesCustomized = true,
                            realtimeBackgroundKeepAlive = true,
                            inAppNotificationBannerEnabled = false,
                        ).withDomainPolicy(StorageDomainIds.APP_LOGS, policy)
                        .withNotificationChannel("logs_error", true)
                        .withBackgroundSubscription(StorageDomainIds.APP_LOGS, true)
                }
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val store = RoomPreferencesStore(reopenedDb)
                val prefs: AppPreferences = store.preferences.first()

                assertEquals(ThemeMode.Dark, prefs.themeMode)
                assertEquals(ThemeStyle.Original, prefs.themeStyle)
                assertFalse(prefs.dynamicColor)
                assertEquals(listOf("logs", "bot-settings"), prefs.homeModuleIds)
                assertEquals(setOf("model-manager"), prefs.hiddenModuleIds)
                assertEquals(listOf("news"), prefs.homeCardIds)
                assertEquals(setOf("instance-status"), prefs.hiddenCardIds)
                assertEquals(listOf("logs"), prefs.navModuleIds)
                assertTrue(prefs.navModulesCustomized)
                assertTrue(prefs.realtimeBackgroundKeepAlive)
                assertFalse(prefs.inAppNotificationBannerEnabled)
                assertEquals(policy, prefs.policyFor(StorageDomainIds.APP_LOGS))
                assertTrue(prefs.isNotificationChannelEnabled("logs_error", defaultEnabled = false))
                assertTrue(prefs.isBackgroundSubscriptionEnabled(StorageDomainIds.APP_LOGS, defaultEnabled = false))
            }
        }
    }

    @Test
    fun clientDeviceIdIsGeneratedOnceAndPersistsAcrossReopen() {
        runBlocking {
            val dir = tempFolder.newFolder("client-id").toPath()
            val generatedId: String =
                TestMaiPanelDatabase.create(dir).use { db ->
                    val store = RoomPreferencesStore(db)
                    val first: String = store.ensureClientDeviceId()
                    val second: String = store.ensureClientDeviceId()
                    assertTrue(Regex("^maipanel-[0-9a-f]{12}$").matches(first))
                    assertEquals(first, second)
                    first
                }
            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val store = RoomPreferencesStore(reopenedDb)
                assertEquals(generatedId, store.ensureClientDeviceId())
            }
        }
    }
}
