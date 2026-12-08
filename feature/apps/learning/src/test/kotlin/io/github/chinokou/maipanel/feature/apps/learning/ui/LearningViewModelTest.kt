package io.github.chinokou.maipanel.feature.apps.learning.ui

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.InMemoryAppLearningConfigStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionModifierKind
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCompleteFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningSection
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningTargetKind
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.resolveEmojiPreviewSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LearningViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var configStore: InMemoryAppLearningConfigStore
    private lateinit var viewModel: LearningViewModel

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        configStore = InMemoryAppLearningConfigStore()
        environment.routeHandshake()

        environment.server.on("GET", "/api/webui/expression/chats") {
            FakeResponse(body = """{"success":true,"data":[{"chat_id":"qq_g1","chat_name":"开发群","expression_count":2}]}""")
        }
        environment.server.on("GET", "/api/webui/expression/chat-targets") {
            FakeResponse(body = """{"success":true,"data":[{"chat_id":"qq_g1","chat_name":"开发群"}]}""")
        }
        environment.server.on("GET", "/api/webui/expression/groups") {
            FakeResponse(body = """{"success":true,"data":[]}""")
        }
        environment.server.on("GET", "/api/webui/expression/stats/summary") {
            FakeResponse(body = """{"success":true,"data":{"total":2,"recent_7days":1,"chat_count":1,"top_chats":{}}}""")
        }
        environment.server.on("GET", "/api/webui/expression/review/stats") {
            FakeResponse(body = """{"total":2,"unchecked":2,"passed":0,"ai_checked":0,"user_checked":0}""")
        }
        environment.server.on("GET", "/api/webui/expression/vector-build-progress") {
            FakeResponse(body = """{"status":"completed","completed":2,"total":2,"percent":100.0}""")
        }
        environment.server.on("GET", "/api/webui/expression/list") {
            val req = environment.server.requests().last { it.url.encodedPath == "/api/webui/expression/list" }
            val page = req.url.queryParameter("page")?.toIntOrNull() ?: 1
            if (page == 2) {
                FakeResponse(body = """{"success":true,"total":1,"page":2,"page_size":20,"data":[]}""")
            } else {
                FakeResponse(
                    body =
                        """{"success":true,"total":1,"page":1,"page_size":20,"data":[""" +
                            """{"id":1,"situation":"开会前","style":"提醒大家准备","chat_id":"qq_g1","chat_name":"开发群","checked":false}]}""",
                )
            }
        }
        environment.server.on("GET", "/api/webui/jargon/chats") {
            FakeResponse(body = """{"success":true,"data":[{"session_id":"qq_g1","chat_name":"开发群","jargon_count":1}]}""")
        }
        environment.server.on("GET", "/api/webui/jargon/groups") {
            FakeResponse(body = """{"success":true,"data":[]}""")
        }
        environment.server.on("GET", "/api/webui/jargon/stats/summary") {
            FakeResponse(body = """{"success":true,"data":{"total":1,"confirmed_jargon":1}}""")
        }
        environment.server.on("GET", "/api/webui/jargon/list") {
            FakeResponse(
                body =
                    """{"success":true,"total":1,"page":1,"page_size":20,""" +
                        """"data":[{"id":7,"content":"摸鱼","meaning":"休息","is_jargon":true}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/emoji/stats/summary") {
            FakeResponse(body = """{"success":true,"data":{"total":1,"adopted":1,"formats":{"png":1}}}""")
        }
        environment.server.on("GET", "/api/webui/emoji/list") {
            FakeResponse(
                body =
                    """{"success":true,"total":1,"page":1,"page_size":24,""" +
                        """"data":[{"id":3,"description":"点赞","status":"adopted","format":"png"}]}""",
            )
        }

        viewModel =
            LearningViewModel(
                expressionRepository = ExpressionRepository(environment.controller),
                jargonRepository = JargonRepository(environment.controller),
                textLearningRepository = TextLearningRepository(environment.controller),
                emojiRepository = EmojiRepository(environment.controller),
                configStore = configStore,
                sessionController = environment.controller,
            )
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun fallsBackToPreviousPageWhenRequestedPageExceedsTotalPagesAndPersistsSection() =
        runBlocking {
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            // 默认停留在扁平一级三 Tab 工作台（默认表达方式 Tab），并自动加载表达方式工作台数据
            await("expression workbench loaded") {
                viewModel.state.value.takeIf {
                    it.subPage == LearningSubPage.Workbench &&
                        it.section == LearningSection.Expression &&
                        it.isAtTopLevel &&
                        !it.isInSubWorkbench &&
                        it.expression.stats.total == 2 &&
                        it.expression.items.size == 1 &&
                        !it.expression.loading
                }
            }

            // 从工作台进入二级查看表达方式页
            viewModel.openExpressionBrowser()
            assertEquals(LearningSubPage.ExpressionBrowser, viewModel.state.value.subPage)
            assertTrue(viewModel.state.value.isInSubWorkbench)

            // 弹窗式新建表达不切换页面，返回操作优先关闭弹窗
            viewModel.openNewExpressionEditor()
            assertTrue(viewModel.state.value.expressionEditor.sheetOpen)
            assertEquals(LearningSubPage.ExpressionBrowser, viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertFalse(viewModel.state.value.expressionEditor.sheetOpen)
            assertEquals(LearningSubPage.ExpressionBrowser, viewModel.state.value.subPage)

            // 筛选组合后一键重置
            viewModel.selectExpressionScope(LearningScopeMode.Chat, chatId = "qq_g1")
            viewModel.updateExpressionReviewFilter(ExpressionReviewFilter.UserChecked)
            viewModel.updateExpressionSort(ExpressionSortBy.Created)
            assertTrue(viewModel.state.value.expression.hasActiveFilters)
            viewModel.resetExpressionFilters()
            assertFalse(viewModel.state.value.expression.hasActiveFilters)
            assertEquals(LearningScopeMode.All, viewModel.state.value.expression.scopeMode)
            assertEquals(ExpressionReviewFilter.All, viewModel.state.value.expression.reviewFilter)
            assertEquals(ExpressionSortBy.Time, viewModel.state.value.expression.sortBy)

            // 请求第 2 页时服务端总条数为 1，ViewModel 自动回退到第 1 页并加载数据
            viewModel.loadExpressionList(page = 2)
            await("fallback to page 1") {
                viewModel.state.value.takeIf { it.expression.page == 1 && !it.expression.loading && it.expression.items.size == 1 }
            }
            assertEquals(1, viewModel.state.value.expression.page)

            // 从二级查看页直接返回一级工作台（仍停留在表达方式 Tab）
            viewModel.closeSubPage()
            assertEquals(LearningSubPage.Workbench, viewModel.state.value.subPage)
            assertEquals(LearningSection.Expression, viewModel.state.value.section)

            // 切换到黑话 Tab 并持久化 lastSection，再进入二级查看黑话词库页
            viewModel.selectSection(LearningSection.Jargon)
            await("jargon workbench loaded") {
                viewModel.state.value.takeIf {
                    it.subPage == LearningSubPage.Workbench &&
                        it.section == LearningSection.Jargon &&
                        it.jargon.stats.total == 1 &&
                        it.jargon.items.size == 1
                }
            }
            assertEquals("jargon", configStore.config.first().lastSection)

            viewModel.openJargonBrowser()
            assertEquals(LearningSubPage.JargonBrowser, viewModel.state.value.subPage)

            // 组合筛选：指定聊天流 + 有效黑话 + 推断中，互不覆盖且完整发送查询参数
            viewModel.selectJargonScope(LearningScopeMode.Chat, sessionId = "qq_g1")
            viewModel.updateJargonStatusFilter(JargonStatusFilter.ConfirmedJargon)
            viewModel.updateJargonCompleteFilter(JargonCompleteFilter.Incomplete)
            val combinedJargonReq =
                await("jargon combined filters loaded") {
                    if (viewModel.state.value.jargon.loading) return@await null
                    environment.server
                        .requests()
                        .lastOrNull {
                            it.url.encodedPath == "/api/webui/jargon/list" &&
                                it.url.queryParameter("session_id") == "qq_g1" &&
                                it.url.queryParameter("jargon_status") == "confirmed_jargon" &&
                                it.url.queryParameter("is_complete") == "false"
                        }
                }
            assertEquals("qq_g1", combinedJargonReq.url.queryParameter("session_id"))
            assertEquals("confirmed_jargon", combinedJargonReq.url.queryParameter("jargon_status"))
            assertEquals("false", combinedJargonReq.url.queryParameter("is_complete"))
            assertTrue(viewModel.state.value.jargon.hasActiveFilters)

            // 切换到仅全局范围时保留判定与推断筛选
            viewModel.selectJargonScope(LearningScopeMode.All, globalOnly = true)
            val globalJargonReq =
                await("jargon global scope loaded") {
                    if (viewModel.state.value.jargon.loading || !viewModel.state.value.jargon.globalOnly) return@await null
                    environment.server
                        .requests()
                        .lastOrNull {
                            it.url.encodedPath == "/api/webui/jargon/list" &&
                                it.url.queryParameter("is_global") == "true"
                        }
                }
            assertEquals(null, globalJargonReq.url.queryParameter("session_id"))
            assertEquals("true", globalJargonReq.url.queryParameter("is_global"))
            assertEquals("confirmed_jargon", globalJargonReq.url.queryParameter("jargon_status"))
            assertEquals("false", globalJargonReq.url.queryParameter("is_complete"))

            // 一键重置清空所有筛选条件
            viewModel.resetJargonFilters()
            assertFalse(viewModel.state.value.jargon.hasActiveFilters)
            assertEquals(JargonStatusFilter.All, viewModel.state.value.jargon.statusFilter)
            assertEquals(JargonCompleteFilter.All, viewModel.state.value.jargon.completeFilter)
            assertFalse(viewModel.state.value.jargon.globalOnly)

            // 弹窗式新建黑话不切换页面，返回操作优先关闭弹窗
            viewModel.openNewJargonEditor()
            assertTrue(viewModel.state.value.jargonEditor.sheetOpen)
            assertEquals(LearningSubPage.JargonBrowser, viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertFalse(viewModel.state.value.jargonEditor.sheetOpen)
            assertEquals(LearningSubPage.JargonBrowser, viewModel.state.value.subPage)

            viewModel.closeSubPage()
            assertEquals(LearningSubPage.Workbench, viewModel.state.value.subPage)
            assertEquals(LearningSection.Jargon, viewModel.state.value.section)

            // 切换到表情包 Tab，再进入二级查看表情包页并验证排版、动图开关与弹窗详情编辑
            environment.server.on("GET", "/api/webui/emoji/3") {
                FakeResponse(
                    body =
                        """{"success":true,"data":{"id":3,"description":"点赞","emotion":"点赞",""" +
                            """"status":"adopted","is_registered":true,"is_banned":false,"format":"gif"}}""",
                )
            }
            environment.server.on("PATCH", "/api/webui/emoji/3") {
                FakeResponse(
                    body =
                        """{"success":true,"data":{"id":3,"description":"点赞,开心","emotion":"点赞,开心",""" +
                            """"status":"known","is_registered":false,"is_banned":false,"format":"gif"}}""",
                )
            }
            viewModel.selectSection(LearningSection.Emoji)
            await("emoji workbench loaded") {
                viewModel.state.value.takeIf {
                    it.subPage == LearningSubPage.Workbench &&
                        it.section == LearningSection.Emoji &&
                        it.emoji.stats.total == 1L &&
                        it.emoji.items.size == 1
                }
            }
            viewModel.openEmojiGallery()
            assertEquals(LearningSubPage.EmojiGallery, viewModel.state.value.subPage)
            assertEquals(EmojiViewLayout.StandardGrid, viewModel.state.value.emoji.viewLayout)
            assertTrue(viewModel.state.value.emoji.autoPlayAnimated)

            viewModel.updateEmojiViewLayout(EmojiViewLayout.DetailList)
            assertEquals(EmojiViewLayout.DetailList, viewModel.state.value.emoji.viewLayout)
            viewModel.updateEmojiAutoPlayAnimated(false)
            assertFalse(viewModel.state.value.emoji.autoPlayAnimated)

            // 筛选组合后一键重置
            viewModel.selectEmojiStatus(EmojiStatusFilter.Known)
            viewModel.updateEmojiFormatFilter("gif")
            viewModel.updateEmojiSortBy(EmojiSortBy.UsageCount)
            assertTrue(viewModel.state.value.emoji.hasActiveFilters)
            viewModel.resetEmojiFilters()
            assertFalse(viewModel.state.value.emoji.hasActiveFilters)
            assertEquals(EmojiStatusFilter.Adopted, viewModel.state.value.emoji.statusFilter)
            assertEquals(null, viewModel.state.value.emoji.formatFilter)
            assertEquals(EmojiSortBy.RegisterTime, viewModel.state.value.emoji.sortBy)

            // 弹窗式详情编辑：打开不切换页面，返回优先关闭弹窗；保存一次提交状态与情绪并自动收起弹窗
            val emojiItem =
                viewModel.state.value.emoji.items
                    .first()
            viewModel.openEmojiDetail(emojiItem)
            await("emoji detail sheet loaded") {
                viewModel.state.value.emojiDetail
                    .takeIf { it.sheetOpen && !it.loading }
            }
            assertEquals(LearningSubPage.EmojiGallery, viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertFalse(viewModel.state.value.emojiDetail.sheetOpen)
            assertEquals(LearningSubPage.EmojiGallery, viewModel.state.value.subPage)

            viewModel.openEmojiDetail(emojiItem)
            await("emoji detail reopened") {
                viewModel.state.value.emojiDetail
                    .takeIf { it.sheetOpen && !it.loading }
            }
            viewModel.updateEmojiDetailDraft(
                emotions = listOf("点赞", "开心"),
                status = EmojiItemStatus.Known,
            )
            viewModel.saveEmojiDetail()
            await("emoji detail saved") {
                viewModel.state.value.emojiDetail.takeIf {
                    !it.sheetOpen && !it.saving && !it.dirty && it.statusDraft == EmojiItemStatus.Known
                }
            }
            assertEquals(LearningSubPage.EmojiGallery, viewModel.state.value.subPage)

            viewModel.openEmojiGalleryViewer(0)
            assertEquals(0, viewModel.state.value.emoji.galleryViewerIndex)
            viewModel.closeEmojiGalleryViewer()
            assertEquals(null, viewModel.state.value.emoji.galleryViewerIndex)

            // 从二级查看页直接返回一级工作台（仍停留在表情包 Tab）
            viewModel.closeSubPage()
            assertEquals(LearningSubPage.Workbench, viewModel.state.value.subPage)
            assertEquals(LearningSection.Emoji, viewModel.state.value.section)
        }

    @Test
    fun runsTextLearningWithChunkFailureRecoveryDeduplicationAndScopedImport() =
        runBlocking {
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
            viewModel.openSection(LearningSection.Expression)
            await("chat targets ready") {
                viewModel.state.value.takeIf { it.expression.chatTargets.isNotEmpty() }
            }

            val extractAttempt = AtomicInteger(0)
            environment.server.on("POST", "/api/webui/learning/text/prepare") {
                FakeResponse(body = """{"chunks":["第一段语料","第二段语料"]}""")
            }
            environment.server.on("POST", "/api/webui/learning/text/extract") {
                val n = extractAttempt.incrementAndGet()
                when (n) {
                    1 -> {
                        FakeResponse(
                            body = """{"candidates":[{"title":"夸奖","description":"开心回应","evidence":"谢谢啦"}]}""",
                        )
                    }

                    2 -> {
                        FakeResponse(status = 502, body = """{"detail":"模型临时超载"}""")
                    }

                    else -> {
                        FakeResponse(
                            body =
                                """{"candidates":[""" +
                                    """{"title":"夸奖","description":"开心回应","evidence":"重复候选"},""" +
                                    """{"title":"道别","description":"温柔再见","evidence":"拜拜"}]}""",
                        )
                    }
                }
            }
            environment.server.on("POST", "/api/webui/expression/import") {
                FakeResponse(body = """{"success":true,"imported_count":2,"skipped_count":0,"failed_count":0}""")
            }

            viewModel.openTextLearning(TextLearningTargetKind.Expression)
            viewModel.updateTextLearningSource("第一段语料\n第二段语料")
            viewModel.startOrResumeTextLearning()

            // 等待两段都处理结束：第 1 段成功，第 2 段进入失败区
            await("two chunks processed") {
                viewModel.state.value.takeIf { !it.textLearning.running && it.textLearning.processedChunks == 2 }
            }
            assertEquals(1, viewModel.state.value.textLearning.succeededChunks)
            assertEquals(1, viewModel.state.value.textLearning.failedChunks.size)
            assertEquals(1, viewModel.state.value.textLearning.candidates.size)

            // 单段重试失败段：合并去重后候选数为 2，失败段清空
            viewModel.retryFailedTextChunk(1)
            await("chunk retried") {
                viewModel.state.value.takeIf { it.textLearning.failedChunks.isEmpty() && it.textLearning.candidates.size == 2 }
            }

            // 导入所选候选项后全部标记已导入当前作用域
            viewModel.importSelectedTextLearningCandidates()
            await("candidates imported") {
                viewModel.state.value.takeIf { !it.textLearning.importing && it.textLearning.selectedImportableCandidates.isEmpty() }
            }
            assertFalse(viewModel.state.value.textLearning.hasUnimportedCandidates)
            assertTrue(
                viewModel.state.value.textLearning.lastImportMessage
                    .orEmpty()
                    .contains("新增 2"),
            )
        }

    @Test
    fun loadsClusterOverviewNavigatesToDetailAndDecodesNumericVectorSpaceTimestamp() =
        runBlocking {
            environment.server.on("GET", "/api/webui/expression/clusters") {
                FakeResponse(
                    body =
                        """{"success":true,"index_exists":true,"index_path":"data/vec.json",""" +
                            """"embedding_model":"demo/text-embedding","embedding_dimension":1536,"sample_count":120,""" +
                            """"clusters":[{"embedding_profile_marker":"space-0001","cluster_id":12,"size":2,""" +
                            """"members":[{"id":10,"situation":"开会前","style":"催大家上号","count":3}]}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/expression/clusters/12/members") {
                FakeResponse(
                    body =
                        """{"success":true,"data":[""" +
                            """{"id":10,"situation":"开会前","style":"催大家上号","count":3,"chat_name":"开发群","checked":true},""" +
                            """{"id":11,"situation":"摸鱼时","style":"发表情包","count":1,"chat_name":"水群","checked":false}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/expression/runtime/vectors/spaces") {
                FakeResponse(
                    body =
                        """{"success":true,"state":"ready","target_space_id":"space-0001","items":[""" +
                            """{"space_id":"space-0001","embedding_fingerprint":{"model_identifier":"demo/text-embedding",""" +
                            """"provider":"demo","dimension":1536},"state":"active","can_delete":false,""" +
                            """"vector_count":120,"counts":{"expression":120},"size_bytes":409600,"last_used_at":1730000000.5}]}""",
                )
            }

            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            viewModel.openSection(LearningSection.Expression)
            viewModel.openExpressionClusters()
            await("clusters and vector spaces loaded together") {
                viewModel.state.value.takeIf {
                    it.subPage == LearningSubPage.ExpressionClusters &&
                        it.clusters.snapshot.clusters.size == 1 &&
                        !it.clusters.loading &&
                        it.expression.vectorSpaces.items.size == 1 &&
                        !it.expression.vectorSpacesLoading
                }
            }
            val cluster =
                viewModel.state.value.clusters.snapshot.clusters
                    .first()
            assertEquals("demo/text-embedding", viewModel.state.value.clusters.snapshot.embeddingModel)
            val space =
                viewModel.state.value.expression.vectorSpaces.items
                    .first()
            assertEquals("demo/text-embedding", space.model)
            assertEquals(1730000000_500L, space.lastUsedEpochMillis)

            // 点击聚类进入四级详情页并加载全部成员
            viewModel.openClusterDetail(cluster)
            await("cluster detail members loaded") {
                viewModel.state.value.takeIf {
                    it.subPage == LearningSubPage.ExpressionClusterDetail &&
                        it.clusters.selectedMembers.size == 2 &&
                        !it.clusters.loadingSelectedMembers
                }
            }
            environment.server.on("PATCH", "/api/webui/expression/11/review-status") {
                FakeResponse(
                    body =
                        """{"success":true,"data":{"id":11,"situation":"摸鱼时","style":"发表情包",""" +
                            """"chat_id":"qq_g2","chat_name":"水群","checked":true,"modified_by":"user"}}""",
                )
            }
            val uncuratedMember =
                viewModel.state.value.clusters.selectedMembers
                    .first { it.id == 11L }
            assertFalse(uncuratedMember.isUserCurated)
            viewModel.toggleClusterMemberStar(uncuratedMember)
            await("cluster member curated") {
                viewModel.state.value.clusters.selectedMembers
                    .firstOrNull { it.id == 11L }
                    ?.takeIf { it.isUserCurated }
            }

            viewModel.updateClusterDetailSearch("摸鱼")
            assertEquals(1, viewModel.state.value.clusters.filteredSelectedMembers.size)

            // 退回三级聚类概览页
            viewModel.closeSubPage()
            assertEquals(LearningSubPage.ExpressionClusters, viewModel.state.value.subPage)

            // AI 审核记录默认筛选为全部（passedFilter == null）
            assertEquals(null, viewModel.state.value.reviewLogs.passedFilter)

            // 校验 MaiBotCore 三态语义：AI 审核通过入库时 checked=false 且 modified_by=ai
            val aiPassedItem =
                ExpressionItem(
                    id = 1L,
                    situation = "困惑时",
                    style = "发问号",
                    lastActiveEpochMillis = null,
                    createdEpochMillis = null,
                    chatId = "qq_g1",
                    chatName = "开发群",
                    isGlobal = false,
                    checked = false,
                    modifier = ExpressionModifierKind.Ai,
                )
            assertTrue(aiPassedItem.isAiApproved)
            assertFalse(aiPassedItem.isUserCurated)

            val userCuratedItem = aiPassedItem.copy(checked = true, modifier = ExpressionModifierKind.User)
            assertTrue(userCuratedItem.isUserCurated)
            assertFalse(userCuratedItem.isAiApproved)
        }

    @Test
    fun quickReviewSupportsPreviousNextAndRemovesDecidedItem() =
        runBlocking {
            environment.server.on("GET", "/api/webui/expression/review/list") {
                FakeResponse(
                    body =
                        """{"success":true,"total":3,"page":1,"page_size":20,"data":[""" +
                            """{"id":101,"situation":"情景一","style":"风格一","chat_id":"qq_1","chat_name":"群一","checked":false},""" +
                            """{"id":102,"situation":"情景二","style":"风格二","chat_id":"qq_1","chat_name":"群一","checked":false},""" +
                            """{"id":103,"situation":"情景三","style":"风格三","chat_id":"qq_1","chat_name":"群一","checked":false}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/expression/review/batch") {
                FakeResponse(
                    body = """{"success":true,"succeeded":1,"failed":0,"results":[{"id":102,"success":true,"message":"ok"}]}""",
                )
            }

            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            viewModel.openExpressionQuickReview()
            await("quick review loaded") {
                viewModel.state.value.quickReview
                    .takeIf { !it.loading && it.queue.size == 3 }
            }
            assertEquals(
                101L,
                viewModel.state.value.quickReview.currentItem
                    ?.id,
            )
            assertFalse(viewModel.state.value.quickReview.canGoPrevious)
            assertTrue(viewModel.state.value.quickReview.canGoNext)

            // 下一条并回退上一条，不丢失卡片
            viewModel.nextQuickReviewCard()
            assertEquals(
                102L,
                viewModel.state.value.quickReview.currentItem
                    ?.id,
            )
            assertTrue(viewModel.state.value.quickReview.canGoPrevious)
            viewModel.previousQuickReviewCard()
            assertEquals(
                101L,
                viewModel.state.value.quickReview.currentItem
                    ?.id,
            )

            // 切到第 2 张执行精选，仅移除 #102，当前游标无缝指向 #103，同时仍可回看 #101
            viewModel.nextQuickReviewCard()
            viewModel.submitQuickReviewDecision(approved = true)
            await("quick review decided") {
                viewModel.state.value.quickReview
                    .takeIf { !it.submitting && it.queue.size == 2 }
            }
            assertEquals(
                103L,
                viewModel.state.value.quickReview.currentItem
                    ?.id,
            )
            assertTrue(viewModel.state.value.quickReview.canGoPrevious)
            viewModel.previousQuickReviewCard()
            assertEquals(
                101L,
                viewModel.state.value.quickReview.currentItem
                    ?.id,
            )
        }

    @Test
    fun resolvesAnimatedEmojiPreviewToOriginalWhenAutoPlayEnabled() {
        val base =
            EmojiItem(
                id = 7L,
                fullPath = "/data/emoji/7.gif",
                format = "gif",
                emojiHash = "abc",
                description = "摇奶茶",
                queryCount = 2L,
                usageCount = 2L,
                isRegistered = true,
                isBanned = false,
                status = EmojiItemStatus.Adopted,
                emotions = listOf("摇奶茶"),
                recordEpochMillis = null,
                registerEpochMillis = null,
                lastUsedEpochMillis = null,
                thumbnailPath = "/api/webui/emoji/7/thumbnail",
                thumbnailQuery = listOf("size" to "256"),
                originalQuery = listOf("original" to "true"),
            )

        assertEquals(listOf("original" to "true"), resolveEmojiPreviewSource(base, autoPlayAnimated = true).query)
        assertEquals(listOf("size" to "256"), resolveEmojiPreviewSource(base, autoPlayAnimated = false).query)
        assertEquals(
            listOf("original" to "true"),
            resolveEmojiPreviewSource(base.copy(format = "WEBP"), autoPlayAnimated = true).query,
        )
        assertEquals(
            listOf("size" to "256"),
            resolveEmojiPreviewSource(base.copy(format = "png"), autoPlayAnimated = true).query,
        )
    }
}
