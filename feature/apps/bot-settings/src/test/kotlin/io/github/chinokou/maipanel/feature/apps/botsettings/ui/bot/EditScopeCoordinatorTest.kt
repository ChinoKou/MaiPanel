package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ADVANCED_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.COMMON_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.OVERVIEW_ROW_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_PAGE_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.CapsuleState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 协调器：组页签切换、丢失确认、胶囊、跳转、保存排队与后台处理（docs/ARCHITECTURE.md §11.8）。 */
class EditScopeCoordinatorTest {
    @Test
    fun initialSelectionIsOverviewRow() =
        coordinatorTest { _, coordinator ->
            val state = await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            assertEquals(null, state.currentGroupId)
            assertEquals(null, state.currentTabId)
            assertEquals(null, state.expandedGroupId)
            assertEquals(null, state.expandedTabId)
            assertEquals(null, state.selectedPageId)
            assertEquals(null, state.scope)
            val overview = requireNotNull(state.overview)
            assertEquals(5, overview.tabs.size)
            assertTrue(overview.tabs.all { tab -> tab.status == ScopeStatus.NotOpened })
            assertEquals(listOf(SettingsLabel.Fixed(FixedLabel.Overview)), state.breadcrumb)
            val overviewRow = requireNotNull(state.overviewRow)
            assertEquals(OVERVIEW_ROW_ID, overviewRow.id)
            assertEquals(NavRowKind.Overview, overviewRow.kind)
            assertTrue(overviewRow.selected)
        }

    @Test
    fun groupClickOnlyTogglesExpansionWithoutSwitchingScope() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }

            coordinator.toggleGroup(ADVANCED_GROUP_ID)
            val expanded = coordinator.state.value
            assertEquals(ADVANCED_GROUP_ID, expanded.expandedGroupId)
            assertEquals(null, expanded.currentGroupId, "点击组行不改变当前编辑域所在的组")
            assertEquals(null, expanded.currentTabId, "点击组行不自动选中页签")
            assertEquals(null, expanded.scope, "点击组行不创建编辑域")
            assertFalse(expanded.confirmLoss)

            coordinator.toggleGroup(ADVANCED_GROUP_ID)
            val collapsed = coordinator.state.value
            assertEquals(null, collapsed.expandedGroupId)
            assertEquals(null, collapsed.currentTabId, "折叠后仍停在概览")
            assertEquals(null, collapsed.scope)
        }

    @Test
    fun groupClickKeepsCurrentDraftAndTab() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
            assertEquals(
                CapsuleState.Unsaved,
                coordinator.state.value.scope
                    ?.capsule,
            )

            coordinator.toggleGroup(ALL_GROUP_ID)
            val expanded = coordinator.state.value
            assertEquals(ALL_GROUP_ID, expanded.expandedGroupId)
            assertEquals("common.identity", expanded.currentTabId, "点组不切换编辑域")
            assertTrue(expanded.scope?.hasDraft == true, "点组不清空草稿")
            assertFalse(expanded.confirmLoss, "点组不弹丢失确认")

            coordinator.toggleGroup(COMMON_GROUP_ID)
            val restored = coordinator.state.value
            assertEquals(COMMON_GROUP_ID, restored.expandedGroupId)
            assertEquals("common.identity", restored.currentTabId, "重新展开后仍停在原页签")
            assertTrue(restored.scope?.hasDraft == true)
        }

    @Test
    fun overviewClickWithDraftRequiresConfirmationAndDestroysScope() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))

            coordinator.selectOverview()
            assertTrue(coordinator.state.value.confirmLoss, "有草稿时进入概览先确认")
            assertEquals("common.identity", coordinator.state.value.currentTabId, "确认前留在当前域")
            assertEquals(null, coordinator.state.value.overview, "确认前不显示概览")

            coordinator.cancelLoss()
            assertFalse(coordinator.state.value.confirmLoss)
            assertEquals("common.identity", coordinator.state.value.currentTabId, "取消后留在当前页面")
            assertTrue(
                coordinator.state.value.scope
                    ?.hasDraft == true,
                "取消后保留草稿",
            )

            coordinator.selectOverview()
            coordinator.confirmLoss()
            val state =
                await("确认后进入概览") {
                    coordinator.state.value.takeIf { current -> current.currentTabId == null && current.overview != null }
                }
            assertFalse(state.confirmLoss)
            assertEquals(null, state.scope, "确认后销毁当前编辑域")
            assertEquals(listOf(SettingsLabel.Fixed(FixedLabel.Overview)), state.breadcrumb)
            assertEquals(null, state.currentGroupId)
            assertTrue(requireNotNull(state.overviewRow).selected)
        }

    @Test
    fun multiPageTabClickOnlyExpandsPagesWithoutSwitching() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.openDrawer()
            coordinator.toggleTab(ALL_SECTIONS_TAB_ID)
            val expanded = coordinator.state.value
            assertEquals(ALL_SECTIONS_TAB_ID, expanded.expandedTabId, "点击多页页签只展开页面行")
            assertEquals(null, expanded.currentTabId, "点击多页页签不切换编辑域")
            assertEquals(null, expanded.scope, "点击多页页签不创建编辑域")
            assertTrue(expanded.drawerOpen, "页签展开不关闭抽屉")

            coordinator.toggleTab(ALL_SECTIONS_TAB_ID)
            assertEquals(null, coordinator.state.value.expandedTabId, "再次点击收起页面行")
            assertEquals(null, coordinator.state.value.currentTabId)
        }

    @Test
    fun composedTabClickEntersScopeAndClosesDrawer() {
        ComposedPages.all.forEach { page ->
            coordinatorTest { _, coordinator ->
                await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
                coordinator.openDrawer()
                coordinator.selectTab(page.tabId)
                val state =
                    await("进入 ${page.pageId} 组合页") {
                        coordinator.state.value.takeIf { current ->
                            current.currentTabId == page.tabId && current.scope?.load is ContentState.Content
                        }
                    }
                assertFalse(state.drawerOpen, "组合页签点击关闭抽屉")
                val content = assertIs<EditScopeContent.Composed>(state.scope?.content)
                assertEquals(page.pageId, content.pageId)
                assertEquals(page.pageId.value, state.selectedPageId)
                assertEquals(
                    listOf<SettingsLabel>(SettingsLabel.Fixed(fixedLabelOf(page.tabId))),
                    state.breadcrumb,
                    "面包屑只显示页签，不再显示组标签，也没有页面段",
                )
            }
        }
    }

    @Test
    fun overviewClickOnComposedTabOpensItsPage() {
        ComposedPages.all.forEach { page ->
            coordinatorTest { _, coordinator ->
                await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
                coordinator.selectOverviewTab(page.tabId)
                val state =
                    await("从概览进入 ${page.pageId}") {
                        coordinator.state.value.takeIf { current ->
                            current.currentTabId == page.tabId && current.scope?.load is ContentState.Content
                        }
                    }
                assertEquals(page.pageId.value, state.selectedPageId)
            }
        }
    }

    @Test
    fun composedFailedSaveSelectsItsPageAndFocusesOnce() =
        coordinatorTest { environment, coordinator ->
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            }
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
            coordinator.save()

            val failed = await("保存失败") { coordinator.state.value.takeIf { it.scope?.failures?.isNotEmpty() == true } }
            assertEquals("identity", failed.selectedPageId)
            assertEquals(1L, failed.focusFieldToken, "失败块定位令牌只加一次")
            assertEquals(setOf("identity"), failed.scope?.failedPageIds)
            assertTrue(failed.scope?.hasDraft == true)

            coordinator.dismissFeedback()
            assertEquals(1L, coordinator.state.value.focusFieldToken, "关闭提示不再跳转")
        }

    @Test
    fun pageClickActivatesItsScopeAndClosesDrawer() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.openDrawer()
            coordinator.toggleGroup(ALL_GROUP_ID)
            assertTrue(coordinator.state.value.scope == null, "展开组不创建编辑域")

            coordinator.selectPage(ALL_SECTIONS_TAB_ID, "bot.root")
            val state =
                await("读取全部设置") {
                    coordinator.state.value.takeIf { current ->
                        current.currentGroupId == ALL_GROUP_ID &&
                            current.selectedPageId == "bot.root" &&
                            current.scope?.load is ContentState.Content
                    }
                }
            assertEquals(ALL_SECTIONS_TAB_ID, state.currentTabId)
            assertEquals(ALL_GROUP_ID, state.expandedGroupId, "切换页面时展开所在组")
            assertEquals(ALL_SECTIONS_TAB_ID, state.expandedTabId)
            assertFalse(state.drawerOpen, "页面点击关闭紧凑宽度抽屉")
            assertIs<EditScopeContent.Graphical>(state.scope?.content)
            assertEquals(
                listOf<SettingsLabel>(
                    SettingsLabel.Schema("基础"),
                    SettingsLabel.Schema("基础"),
                ),
                state.breadcrumb,
                "面包屑只显示页面路径，不再显示组标签",
            )
            assertTrue(
                state.breadcrumb.none { label -> label == SettingsLabel.Fixed(FixedLabel.AllSettings) },
                "全部组的面包屑不含组标签",
            )
        }

    @Test
    fun allSectionsBreadcrumbShowsOnlyPagePath() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectPage(ALL_SECTIONS_TAB_ID, "experimental.root")
            val state =
                await("进入实验性功能根页面") {
                    coordinator.state.value.takeIf { current ->
                        current.selectedPageId == "experimental.root" && current.scope?.load is ContentState.Content
                    }
                }
            assertEquals(
                listOf<SettingsLabel>(
                    SettingsLabel.Schema("实验性功能"),
                    SettingsLabel.Schema("实验性功能"),
                ),
                state.breadcrumb,
                "全部组的面包屑只显示页面路径",
            )
            assertTrue(
                state.breadcrumb.none { label -> label == SettingsLabel.Fixed(FixedLabel.AllSettings) },
                "面包屑不含全部组标签",
            )
        }

    @Test
    fun singlePageTabClickEntersScopeAndClosesDrawer() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.openDrawer()
            coordinator.selectTab(SOURCE_TAB_ID)
            val state =
                await("读取源文件页签") {
                    coordinator.state.value.takeIf { it.currentTabId == SOURCE_TAB_ID && it.scope?.load is ContentState.Content }
                }
            assertFalse(state.drawerOpen, "单页页签点击关闭抽屉")
            assertIs<EditScopeContent.Source>(state.scope?.content)
            assertEquals(
                listOf<SettingsLabel>(SettingsLabel.Fixed(FixedLabel.Source)),
                state.breadcrumb,
                "高级组的面包屑只显示源文件编辑，不含组标签",
            )
        }

    @Test
    fun dirtyDraftRequiresConfirmationAndIsDiscardedAfterSwitch() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
            assertEquals(
                CapsuleState.Unsaved,
                coordinator.state.value.scope
                    ?.capsule,
            )

            coordinator.selectTab(ALL_SECTIONS_TAB_ID)
            assertTrue(coordinator.state.value.confirmLoss, "有草稿时切换先确认")
            assertEquals("common.identity", coordinator.state.value.currentTabId, "确认前留在当前域")
            assertEquals(FixedLabel.Identity, coordinator.state.value.confirmLossTarget)

            coordinator.cancelLoss()
            assertFalse(coordinator.state.value.confirmLoss)
            assertTrue(
                coordinator.state.value.scope
                    ?.hasDraft == true,
                "取消后保留修改",
            )

            coordinator.selectTab(ALL_SECTIONS_TAB_ID)
            coordinator.confirmLoss()
            await("切到全部设置") {
                coordinator.state.value.takeIf { it.currentTabId == ALL_SECTIONS_TAB_ID && it.scope?.load is ContentState.Content }
            }
            assertIs<EditScopeContent.Graphical>(
                coordinator.state.value.scope
                    ?.content,
            )

            coordinator.selectTab("common.identity")
            val back =
                await("重新加载身份页签") {
                    coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
                }
            assertFalse(back.scope?.hasDraft == true, "离开编辑域后草稿丢弃，返回时重新加载")
            assertIs<EditScopeContent.Composed>(back.scope?.content)
        }

    @Test
    fun failedSaveJumpsOnceToFirstFailedPage() =
        coordinatorTest { environment, coordinator ->
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            }
            environment.server.on("POST", "/api/webui/config/bot/section/chat") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab(ALL_SECTIONS_TAB_ID)
            await("读取全部设置") {
                coordinator.state.value.takeIf { it.selectedPageId == "bot.root" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
            coordinator.updateField(field("chat.max_context_size"), JsonPrimitive(12))
            coordinator.save()

            val failed = await("保存失败") { coordinator.state.value.takeIf { it.scope?.failures?.isNotEmpty() == true } }
            assertEquals("bot.root", failed.selectedPageId)
            assertEquals(1L, failed.focusFieldToken, "失败页面内有修改项时加强高亮一次")
            assertEquals(setOf("bot.root"), failed.scope?.failedPageIds)
            assertTrue(failed.scope?.hasDraft == true)

            coordinator.dismissFeedback()
            assertEquals(1L, coordinator.state.value.focusFieldToken, "关闭提示不再跳转")
            assertEquals("bot.root", coordinator.state.value.selectedPageId)
            assertTrue(
                coordinator.state.value.scope
                    ?.failures
                    ?.isNotEmpty() == true,
                "关闭提示不清除失败",
            )
        }

    @Test
    fun switchRequestDuringSaveIsQueuedUntilSubmitFinishes() =
        coordinatorTest { environment, coordinator ->
            val gate = CountDownLatch(1)
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                gate.await(5, TimeUnit.SECONDS)
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
            coordinator.save()
            await("保存请求") {
                environment.requests().firstOrNull { request -> request.method == "POST" }
            }

            coordinator.selectOverview()
            assertEquals("common.identity", coordinator.state.value.currentTabId, "提交期间切换排队")

            gate.countDown()
            val state =
                await("提交结束后执行排队切换") {
                    coordinator.state.value.takeIf { current -> current.currentTabId == null && current.scope == null }
                }
            assertFalse(state.confirmLoss)
            assertTrue(state.overview != null)
        }

    @Test
    fun backgroundConfirmationExecutesReturnAction() =
        coordinatorTest { _, coordinator ->
            val exited = booleanArrayOf(false)
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.identity")
            await("读取身份页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.identity" && it.scope?.load is ContentState.Content }
            }
            coordinator.updateField(field("bot.nickname"), JsonPrimitive("麦子"))

            coordinator.requestBackgroundLossCheck(onExit = { exited[0] = true })
            assertTrue(coordinator.state.value.confirmLoss)
            assertFalse(exited[0], "确认前不执行返回动作")

            coordinator.cancelLoss()
            assertFalse(coordinator.state.value.confirmLoss)
            assertEquals("common.identity", coordinator.state.value.currentTabId, "取消后留在当前页面")
            assertTrue(
                coordinator.state.value.scope
                    ?.hasDraft == true,
                "取消后保留草稿",
            )

            coordinator.requestBackgroundLossCheck(onExit = { exited[0] = true })
            coordinator.confirmLoss()
            assertTrue(exited[0], "确认后执行返回动作")
            assertFalse(coordinator.state.value.confirmLoss)
            assertFalse(
                coordinator.state.value.scope
                    ?.hasDraft == true,
                "确认后丢弃草稿",
            )
        }

    @Test
    fun overviewShowsOpenedTabsAsSyncedAndOthersNotOpened() =
        coordinatorTest { _, coordinator ->
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }
            coordinator.selectTab("common.chat")
            await("读取聊天页签") {
                coordinator.state.value.takeIf { it.currentTabId == "common.chat" && it.scope?.load is ContentState.Content }
            }
            coordinator.selectOverview()
            val overview =
                requireNotNull(
                    await("概览") { coordinator.state.value.takeIf { it.overview != null } }.overview,
                )
            assertEquals(ScopeStatus.Synced, overview.tabs.single { tab -> tab.tabId == "common.chat" }.status)
            assertEquals(ScopeStatus.NotOpened, overview.tabs.single { tab -> tab.tabId == "common.identity" }.status)
            assertEquals("chat", overview.tabs.single { tab -> tab.tabId == "common.chat" }.targetPageId)

            coordinator.selectOverviewTab("common.memory")
            val jumped =
                await("概览跳转到记忆页签") {
                    coordinator.state.value.takeIf { it.currentTabId == "common.memory" && it.scope?.load is ContentState.Content }
                }
            assertEquals("memory", jumped.selectedPageId)
        }

    @Test
    fun overviewLoadsSnapshotAndAccurateSectionTargets() =
        coordinatorTest { _, coordinator ->
            val state =
                await("等待概览摘要加载完成") {
                    coordinator.state.value.takeIf { current ->
                        current.overview?.snapshot?.loadState == OverviewSnapshotState.Ready
                    }
                }
            val overview = requireNotNull(state.overview)
            assertEquals("麦麦", overview.snapshot.nickname)
            assertEquals(listOf("小麦", "麦子"), overview.snapshot.aliasesPreview)
            assertEquals(2, overview.snapshot.aliasCount)
            assertEquals("默认人设", overview.snapshot.selectedProfile)
            assertEquals(1, overview.snapshot.profileCount)
            assertEquals(true, overview.snapshot.memoryEnabled)
            assertEquals(1, overview.snapshot.expressionGroupCount)
            assertEquals(1, overview.snapshot.jargonGroupCount)
            assertEquals(1, overview.snapshot.memoryGroupCount)
            assertEquals(3, overview.snapshot.totalSharedGroupCount)
            assertEquals(ALL_SECTIONS_TAB_ID, overview.allSectionsTarget?.tabId)
            assertEquals(SOURCE_TAB_ID, overview.sourceTarget?.tabId)

            val sharedRow = overview.tabs.single { tab -> tab.tabId == SHARED_GROUPS_TAB_ID }
            assertEquals(
                listOf(SharedGroupKind.Expression, SharedGroupKind.Jargon, SharedGroupKind.Memory),
                sharedRow.pages.map { shortcut -> shortcut.sharedKind },
            )
            assertTrue(overview.sections.all { row -> row.label.isNotBlank() && row.targetPageId != null })
            assertEquals(
                "identity",
                overview.sections.single { row -> row.section == "personality" }.targetPageId,
            )
            assertEquals(
                "messages",
                overview.sections.single { row -> row.section == "visual" }.targetPageId,
            )
            assertTrue(
                overview.sections.none { row -> row.section == "desktop_pet" },
                "消息页移出的分区不再出现在概览索引",
            )
            assertEquals(
                "messages",
                overview.sections.single { row -> row.section == "voice" }.targetPageId,
            )
            assertEquals(
                "messages",
                overview.sections.single { row -> row.section == "chinese_typo" }.targetPageId,
            )
            assertEquals(
                "chat",
                overview.sections.single { row -> row.section == "chat" }.targetPageId,
            )
            assertEquals(
                "memory",
                overview.sections.single { row -> row.section == "a_memorix" }.targetPageId,
            )
        }

    @Test
    fun overviewTargetJumpsToComposedPageSharedKindAndOtherGroups() =
        coordinatorTest { environment, coordinator ->
            environment.routeChatSessions()
            await("读取目录") { coordinator.state.value.takeIf { it.content is ContentState.Content } }

            coordinator.selectOverviewTarget(tabId = "common.identity", pageId = "identity")
            val identity =
                await("直达身份组合页") {
                    coordinator.state.value.takeIf { current ->
                        current.currentTabId == "common.identity" && current.scope?.load is ContentState.Content
                    }
                }
            assertEquals("identity", identity.selectedPageId)
            assertIs<EditScopeContent.Composed>(identity.scope?.content)

            coordinator.selectOverview()
            await("回到概览") { coordinator.state.value.takeIf { it.overview != null } }

            coordinator.selectOverviewTarget(tabId = "common.messages", pageId = "messages", blockId = "visual")
            val messages =
                await("直达消息组合页") {
                    coordinator.state.value.takeIf { current ->
                        current.currentTabId == "common.messages" && current.scope?.load is ContentState.Content
                    }
                }
            assertEquals("messages", messages.selectedPageId)
            assertEquals("visual", messages.focusBlockId)
            assertTrue(messages.focusFieldToken > 0L)
            assertTrue(messages.expandedPageIds.isEmpty(), "组合页没有页面展开集合")

            coordinator.selectOverview()
            await("第二次回到概览") { coordinator.state.value.takeIf { it.overview != null } }

            coordinator.selectOverviewTarget(
                tabId = SHARED_GROUPS_TAB_ID,
                pageId = SHARED_GROUPS_PAGE_ID,
                sharedKind = SharedGroupKind.Jargon,
            )
            val shared =
                await("直达共享组黑话分类") {
                    coordinator.state.value.takeIf { current ->
                        current.currentTabId == SHARED_GROUPS_TAB_ID &&
                            (current.scope?.content as? EditScopeContent.SharedGroups)?.kind == SharedGroupKind.Jargon
                    }
                }
            assertEquals(SHARED_GROUPS_PAGE_ID, shared.selectedPageId)

            coordinator.selectOverview()
            await("第三次回到概览") { coordinator.state.value.takeIf { it.overview != null } }

            coordinator.selectOverviewTarget(tabId = ALL_SECTIONS_TAB_ID)
            val all =
                await("跳转全部设置") {
                    coordinator.state.value.takeIf { current ->
                        current.currentTabId == ALL_SECTIONS_TAB_ID && current.scope?.load is ContentState.Content
                    }
                }
            assertEquals(ALL_GROUP_ID, all.currentGroupId)

            coordinator.selectOverview()
            await("第四次回到概览") { coordinator.state.value.takeIf { it.overview != null } }

            coordinator.selectOverviewTarget(tabId = SOURCE_TAB_ID)
            val source =
                await("跳转源文件编辑") {
                    coordinator.state.value.takeIf { current ->
                        current.currentTabId == SOURCE_TAB_ID && current.scope?.load is ContentState.Content
                    }
                }
            assertEquals(ADVANCED_GROUP_ID, source.currentGroupId)
        }

    @Test
    fun overviewRefreshRecoversSnapshotAfterFailure() =
        runBlocking {
            val environment = TestSessionEnvironment()
            val scope = testScope()
            val coordinator = EditScopeCoordinator(repository = repositoryOf(environment), coroutineScope = scope)
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                environment.routeBotSchema(body = Fixtures.read("config", "bot-schema-real"))
                val failBotConfig = AtomicBoolean(true)
                environment.server.on("GET", "/api/webui/config/bot") {
                    if (failBotConfig.get()) {
                        FakeResponse(status = 500, body = """{"detail": "暂不可用"}""")
                    } else {
                        FakeResponse(body = Fixtures.read("config", "bot-config-full"))
                    }
                }
                environment.routeBotRaw(body = Fixtures.read("config", "bot-raw"))

                coordinator.load()
                val unavailable =
                    await("概览摘要读取失败后降级") {
                        coordinator.state.value.takeIf { current ->
                            current.overview?.snapshot?.loadState == OverviewSnapshotState.Unavailable
                        }
                    }
                assertEquals(5, unavailable.overview?.tabs?.size)
                assertTrue(unavailable.content is ContentState.Content)

                failBotConfig.set(false)
                coordinator.refresh()

                val recovered =
                    await("刷新恢复概览摘要") {
                        coordinator.state.value.takeIf { current ->
                            current.overview?.snapshot?.loadState == OverviewSnapshotState.Ready && !current.refreshing
                        }
                    }
                assertEquals("麦麦", recovered.overview?.snapshot?.nickname)
            } finally {
                coordinator.dispose()
                scope.cancel()
                environment.close()
            }
        }

    @Test
    fun launchTargetBeforeLoadJumpsAndRefocusesSameTab() =
        runBlocking {
            val environment = TestSessionEnvironment()
            val scope = testScope()
            val coordinator = EditScopeCoordinator(repository = repositoryOf(environment), coroutineScope = scope)
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                environment.routeBotSchema(body = Fixtures.read("config", "bot-schema-real"))
                environment.routeBotConfig(body = Fixtures.read("config", "bot-config-full"))
                environment.routeBotRaw(body = Fixtures.read("config", "bot-raw"))

                coordinator.applyLaunchTarget(
                    tabId = "common.memory",
                    pageId = "memory",
                    blockId = "memory-switches",
                )
                coordinator.load()

                val focused =
                    await("加载后定位记忆开关区块") {
                        coordinator.state.value.takeIf { current ->
                            current.currentTabId == "common.memory" &&
                                current.selectedPageId == "memory" &&
                                current.focusBlockId == "memory-switches" &&
                                current.focusFieldToken == 1L
                        }
                    }
                assertEquals("memory-switches", focused.focusBlockId)

                coordinator.applyLaunchTarget(
                    tabId = "common.memory",
                    pageId = "memory",
                    blockId = "memory-switches",
                )
                assertEquals(2L, coordinator.state.value.focusFieldToken, "同页签重复定位应递增高亮令牌")
                assertEquals("memory-switches", coordinator.state.value.focusBlockId)
            } finally {
                coordinator.dispose()
                scope.cancel()
                environment.close()
            }
        }

    private fun fixedLabelOf(tabId: String): FixedLabel =
        when (tabId) {
            "common.identity" -> FixedLabel.Identity
            "common.chat" -> FixedLabel.Chat
            "common.memory" -> FixedLabel.Memory
            "common.messages" -> FixedLabel.Messages
            else -> error("没有这个组合页签：$tabId")
        }

    private fun coordinatorTest(block: suspend (TestSessionEnvironment, EditScopeCoordinator) -> Unit) {
        runBlocking {
            val environment = TestSessionEnvironment()
            val scope = testScope()
            val coordinator = EditScopeCoordinator(repository = repositoryOf(environment), coroutineScope = scope)
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                environment.routeBotSchema(body = Fixtures.read("config", "bot-schema-real"))
                environment.routeBotConfig(body = Fixtures.read("config", "bot-config-full"))
                environment.routeBotRaw(body = Fixtures.read("config", "bot-raw"))
                coordinator.load()
                block(environment, coordinator)
            } finally {
                coordinator.dispose()
                scope.cancel()
                environment.close()
            }
        }
    }
}
