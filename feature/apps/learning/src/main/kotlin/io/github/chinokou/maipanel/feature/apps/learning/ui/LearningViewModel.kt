package io.github.chinokou.maipanel.feature.apps.learning.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfig
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfigStore
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.apps.learning.data.LearningConstants
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortOrder
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiUploadDraftFile
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterMemberItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionExportDocument
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionImportDraft
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionModifierKind
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionQuickReviewMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorBuildState
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpaceStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCompleteFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonConflictMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonExportDocument
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonImportDraft
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningSection
import io.github.chinokou.maipanel.feature.apps.learning.domain.LegacyExpressionPreview
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningFailedChunk
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningRepository
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningTargetKind
import io.github.chinokou.maipanel.feature.apps.learning.domain.normalizeEmojiPageSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

/** 学习应用主协调 ViewModel（表达、黑话、长文学习与表情包四域全流程管理）。 */
@HiltViewModel
public class LearningViewModel
    @Inject
    constructor(
        private val expressionRepository: ExpressionRepository,
        private val jargonRepository: JargonRepository,
        private val textLearningRepository: TextLearningRepository,
        private val emojiRepository: EmojiRepository,
        private val configStore: AppLearningConfigStore,
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<LearningUiState> = MutableStateFlow(LearningUiState())
        public val state: StateFlow<LearningUiState> = mutableState.asStateFlow()

        private val expressionListGen: AtomicLong = AtomicLong(0L)
        private val jargonListGen: AtomicLong = AtomicLong(0L)
        private val emojiListGen: AtomicLong = AtomicLong(0L)

        private var expressionSearchJob: Job? = null
        private var jargonSearchJob: Job? = null
        private var emojiSearchJob: Job? = null
        private var textLearningJob: Job? = null
        private var emojiPollingJob: Job? = null
        private var vectorBuildPollingJob: Job? = null
        private var vectorSpacePollingJob: Job? = null

        private val loadedSections: MutableSet<LearningSection> = HashSet()

        init {
            viewModelScope.launch {
                val cfg = configStore.config.first()
                val initialSection = LearningSection.fromStorageKey(cfg.lastSection)
                mutableState.update { current ->
                    current.copy(
                        section = initialSection,
                        expression =
                            current.expression.copy(
                                sortBy = ExpressionSortBy.fromWireValue(cfg.expressionSortBy),
                                pageSize = cfg.expressionPageSize.coerceIn(10, 100),
                                includeLegacy = cfg.expressionIncludeLegacy,
                            ),
                        jargon =
                            current.jargon.copy(
                                sortBy = JargonSortBy.fromWireValue(cfg.jargonSortBy),
                                pageSize = cfg.jargonPageSize.coerceIn(10, 100),
                            ),
                        emoji =
                            current.emoji.copy(
                                statusFilter = EmojiStatusFilter.fromStorageKey(cfg.emojiStatusFilter),
                                sortBy = EmojiSortBy.fromWireValue(cfg.emojiSortBy),
                                sortOrder = EmojiSortOrder.fromWireValue(cfg.emojiSortOrder),
                                pageSize = cfg.emojiPageSize.coerceIn(12, LearningConstants.MAX_EMOJI_PAGE_SIZE),
                            ),
                    )
                }
                sessionController.readyProfileId
                    .collect { readyId ->
                        if (readyId != null) {
                            loadedSections.clear()
                            loadSectionIfNeeded(mutableState.value.section, force = true)
                        }
                    }
            }
        }

        // ---------------------------------------------------------------- 公共导航与反馈

        private fun pushSubPage(
            current: LearningUiState,
            target: LearningSubPage,
        ): LearningUiState {
            if (current.subPage == target) return current
            val nextHistory =
                if (target == LearningSubPage.Workbench) {
                    emptyList()
                } else {
                    (current.subPageHistory + current.subPage).takeLast(16)
                }
            return current.copy(subPage = target, subPageHistory = nextHistory)
        }

        private fun popSubPage(current: LearningUiState): LearningUiState {
            val prev = current.subPageHistory.lastOrNull() ?: LearningSubPage.Workbench
            val rest =
                if (current.subPageHistory.isNotEmpty()) {
                    current.subPageHistory.dropLast(1)
                } else {
                    emptyList()
                }
            val nextSection =
                when (prev) {
                    LearningSubPage.ExpressionBrowser -> LearningSection.Expression
                    LearningSubPage.JargonBrowser -> LearningSection.Jargon
                    LearningSubPage.EmojiGallery -> LearningSection.Emoji
                    else -> current.section
                }
            return current.copy(section = nextSection, subPage = prev, subPageHistory = rest)
        }

        public fun dismissFeedback() {
            mutableState.update { it.copy(feedback = null) }
        }

        public fun showFeedback(
            message: String,
            isError: Boolean = false,
        ) {
            mutableState.update { it.copy(feedback = LearningFeedbackBanner(message = message, isError = isError)) }
        }

        /** 切换一级工作台当前激活的领域 Tab，并按需加载该领域数据。 */
        public fun selectSection(section: LearningSection) {
            mutableState.update { current ->
                current.copy(
                    section = section,
                    subPage = LearningSubPage.Workbench,
                    subPageHistory = emptyList(),
                )
            }
            persistConfig { it.copy(lastSection = section.storageKey) }
            loadSectionIfNeeded(section, force = false)
        }

        /** 进入指定领域一级工作台 Tab（与 [selectSection] 等价）。 */
        public fun openSection(section: LearningSection) {
            selectSection(section)
        }

        /** 从表达方式工作台进入二级查看表达方式列表页。 */
        public fun openExpressionBrowser() {
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.ExpressionBrowser).copy(section = LearningSection.Expression)
            }
            loadSectionIfNeeded(LearningSection.Expression, force = false)
            val exp = mutableState.value.expression
            if (exp.items.isEmpty() && !exp.loading && sessionController.activeSession.value != null) {
                loadExpressionList(page = exp.page)
            }
        }

        /** 从黑话工作台进入二级查看黑话词库页。 */
        public fun openJargonBrowser() {
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.JargonBrowser).copy(section = LearningSection.Jargon)
            }
            loadSectionIfNeeded(LearningSection.Jargon, force = false)
            val jargon = mutableState.value.jargon
            if (jargon.items.isEmpty() && !jargon.loading && sessionController.activeSession.value != null) {
                loadJargonList(page = jargon.page)
            }
        }

        /** 从表情包工作台进入二级查看表情包页。 */
        public fun openEmojiGallery() {
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.EmojiGallery).copy(section = LearningSection.Emoji)
            }
            loadSectionIfNeeded(LearningSection.Emoji, force = false)
            val emoji = mutableState.value.emoji
            if (emoji.items.isEmpty() && !emoji.loading && sessionController.activeSession.value != null) {
                loadEmojiList(page = emoji.page, silent = false)
            }
        }

        public fun closeSubPage() {
            val current = mutableState.value
            if (current.expressionEditor.sheetOpen) {
                closeExpressionEditor()
                return
            }
            if (current.jargonEditor.sheetOpen) {
                closeJargonEditor()
                return
            }
            if (current.emojiDetail.sheetOpen) {
                closeEmojiDetail()
                return
            }
            val currentSub = current.subPage
            if (currentSub == LearningSubPage.Workbench) return
            if (currentSub == LearningSubPage.ExpressionEditor) {
                val returnTo = current.expressionEditor.returnToSubPage
                val trimmedHistory =
                    if (current.subPageHistory.lastOrNull() == returnTo) {
                        current.subPageHistory.dropLast(1)
                    } else {
                        current.subPageHistory
                    }
                mutableState.update { it.copy(subPage = returnTo, subPageHistory = trimmedHistory) }
                return
            }
            if (currentSub == LearningSubPage.TextLearning) {
                textLearningJob?.cancel()
                textLearningJob = null
                mutableState.update { stateNow ->
                    popSubPage(stateNow).copy(
                        textLearning = stateNow.textLearning.copy(running = false, pauseRequested = false),
                    )
                }
                return
            }
            mutableState.update { stateNow -> popSubPage(stateNow) }
        }

        public fun refreshCurrentSection() {
            when (mutableState.value.subPage) {
                LearningSubPage.ExpressionBrowser -> {
                    loadExpressionAll(resetPage = false)
                }

                LearningSubPage.JargonBrowser -> {
                    loadJargonAll(resetPage = false)
                }

                LearningSubPage.EmojiGallery -> {
                    loadEmojiAll(resetPage = false, silent = false)
                }

                else -> {
                    when (mutableState.value.section) {
                        LearningSection.Expression -> loadExpressionAll(resetPage = false)
                        LearningSection.Jargon -> loadJargonAll(resetPage = false)
                        LearningSection.Emoji -> loadEmojiAll(resetPage = false, silent = false)
                    }
                }
            }
        }

        private fun loadSectionIfNeeded(
            section: LearningSection,
            force: Boolean,
        ) {
            if (sessionController.activeSession.value == null) return
            if (!force && section in loadedSections) return
            loadedSections += section
            when (section) {
                LearningSection.Expression -> loadExpressionAll(resetPage = false)
                LearningSection.Jargon -> loadJargonAll(resetPage = false)
                LearningSection.Emoji -> loadEmojiAll(resetPage = false, silent = false)
            }
        }

        private fun persistConfig(transform: (AppLearningConfig) -> AppLearningConfig) {
            viewModelScope.launch {
                configStore.update(transform)
            }
        }

        // ---------------------------------------------------------------- 域 A：表达方式

        public fun loadExpressionAll(resetPage: Boolean = false) {
            val exp = mutableState.value.expression
            val targetPage = if (resetPage) 1 else exp.page
            val includeLegacy = exp.includeLegacy
            viewModelScope.launch {
                val chatsDeferred = async { expressionRepository.loadChats(includeLegacy) }
                val targetsDeferred = async { expressionRepository.loadChatTargets(includeLegacy) }
                val groupsDeferred = async { expressionRepository.loadGroups(includeLegacy) }
                val statsDeferred = async { expressionRepository.loadStats(includeLegacy) }
                val reviewStatsDeferred = async { expressionRepository.loadReviewStats() }
                val vectorDeferred = async { expressionRepository.loadVectorBuildProgress() }

                val chats = (chatsDeferred.await() as? ApiResult.Success)?.value
                val targets = (targetsDeferred.await() as? ApiResult.Success)?.value
                val groups = (groupsDeferred.await() as? ApiResult.Success)?.value
                val stats = (statsDeferred.await() as? ApiResult.Success)?.value
                val reviewStats = (reviewStatsDeferred.await() as? ApiResult.Success)?.value
                val vectorProgress = (vectorDeferred.await() as? ApiResult.Success)?.value

                mutableState.update { current ->
                    current.copy(
                        expression =
                            current.expression.copy(
                                chats = chats ?: current.expression.chats,
                                chatTargets = targets ?: current.expression.chatTargets,
                                groups = groups ?: current.expression.groups,
                                stats = stats ?: current.expression.stats,
                                reviewStats = reviewStats ?: current.expression.reviewStats,
                                vectorBuildProgress = vectorProgress ?: current.expression.vectorBuildProgress,
                            ),
                    )
                }
                val isVectorBuilding =
                    vectorProgress != null &&
                        (
                            vectorProgress.state == ExpressionVectorBuildState.Pending ||
                                vectorProgress.state == ExpressionVectorBuildState.Running
                        )
                if (isVectorBuilding) {
                    ensureVectorBuildPolling()
                }
            }
            loadExpressionList(page = targetPage)
        }

        public fun loadExpressionList(page: Int = mutableState.value.expression.page) {
            val gen = expressionListGen.incrementAndGet()
            val exp = mutableState.value.expression
            val chatId: String? =
                if (exp.scopeMode == LearningScopeMode.Chat) exp.selectedChatId else null
            val chatIds: List<String>? =
                if (exp.scopeMode == LearningScopeMode.Group) {
                    val group = exp.selectedGroup
                    if (group == null || group.isGlobal) null else group.chatIds
                } else {
                    null
                }
            mutableState.update {
                it.copy(
                    expression =
                        it.expression.copy(
                            loading = true,
                            errorMessage = null,
                            page = page.coerceAtLeast(1),
                        ),
                )
            }
            viewModelScope.launch {
                val result =
                    expressionRepository.loadList(
                        page = page.coerceAtLeast(1),
                        pageSize = exp.pageSize,
                        search = exp.searchQuery,
                        chatId = chatId,
                        chatIds = chatIds,
                        reviewFilter = exp.reviewFilter,
                        sortBy = exp.sortBy,
                        includeLegacy = exp.includeLegacy,
                    )
                if (gen != expressionListGen.get()) return@launch
                when (result) {
                    is ApiResult.Success -> {
                        val data = result.value
                        val totalPages = ((data.total + data.pageSize - 1) / data.pageSize).coerceAtLeast(1)
                        if (data.items.isEmpty() && page > totalPages && data.total > 0) {
                            loadExpressionList(page = totalPages)
                            return@launch
                        }
                        mutableState.update { current ->
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        loading = false,
                                        errorMessage = null,
                                        items = data.items,
                                        total = data.total,
                                        page = data.page,
                                        pageSize = data.pageSize,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updateExpressionSearch(query: String) {
            mutableState.update { it.copy(expression = it.expression.copy(searchQuery = query)) }
            expressionSearchJob?.cancel()
            expressionSearchJob =
                viewModelScope.launch {
                    delay(LearningConstants.SEARCH_DEBOUNCE_MILLIS)
                    loadExpressionList(page = 1)
                }
        }

        public fun updateExpressionSort(sortBy: ExpressionSortBy) {
            mutableState.update { it.copy(expression = it.expression.copy(sortBy = sortBy)) }
            persistConfig { it.copy(expressionSortBy = sortBy.wireValue) }
            loadExpressionList(page = 1)
        }

        public fun updateExpressionReviewFilter(filter: ExpressionReviewFilter) {
            mutableState.update { it.copy(expression = it.expression.copy(reviewFilter = filter)) }
            loadExpressionList(page = 1)
        }

        public fun updateExpressionIncludeLegacy(includeLegacy: Boolean) {
            mutableState.update { it.copy(expression = it.expression.copy(includeLegacy = includeLegacy)) }
            persistConfig { it.copy(expressionIncludeLegacy = includeLegacy) }
            loadExpressionAll(resetPage = true)
        }

        public fun updateExpressionPageSize(pageSize: Int) {
            val safeSize = pageSize.coerceIn(10, 100)
            mutableState.update { it.copy(expression = it.expression.copy(pageSize = safeSize)) }
            persistConfig { it.copy(expressionPageSize = safeSize) }
            loadExpressionList(page = 1)
        }

        public fun selectExpressionScope(
            mode: LearningScopeMode,
            chatId: String? = null,
            groupIndex: Int? = null,
        ) {
            mutableState.update { current ->
                current.copy(
                    expression =
                        current.expression.copy(
                            scopeMode = mode,
                            selectedChatId = if (mode == LearningScopeMode.Chat) chatId else null,
                            selectedGroupIndex = if (mode == LearningScopeMode.Group) groupIndex else null,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            loadExpressionList(page = 1)
        }

        /** 一键重置表达方式的范围、审核状态、排序与旧格式筛选条件。 */
        public fun resetExpressionFilters() {
            val needReloadMeta = !mutableState.value.expression.includeLegacy
            mutableState.update { current ->
                current.copy(
                    expression =
                        current.expression.copy(
                            scopeMode = LearningScopeMode.All,
                            selectedChatId = null,
                            selectedGroupIndex = null,
                            reviewFilter = ExpressionReviewFilter.All,
                            sortBy = ExpressionSortBy.Time,
                            includeLegacy = true,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            persistConfig {
                it.copy(
                    expressionSortBy = ExpressionSortBy.Time.wireValue,
                    expressionIncludeLegacy = true,
                )
            }
            if (needReloadMeta) {
                loadExpressionAll(resetPage = true)
            } else {
                loadExpressionList(page = 1)
            }
        }

        public fun toggleExpressionSelection(id: Long) {
            mutableState.update { current ->
                val next =
                    if (id in current.expression.selectedIds) {
                        current.expression.selectedIds - id
                    } else {
                        current.expression.selectedIds + id
                    }
                current.copy(
                    expression =
                        current.expression.copy(
                            selectedIds = next,
                            selectionMode = next.isNotEmpty(),
                        ),
                )
            }
        }

        public fun selectAllExpressionsOnPage() {
            mutableState.update { current ->
                val pageIds =
                    current.expression.items
                        .map(ExpressionItem::id)
                        .toSet()
                current.copy(
                    expression =
                        current.expression.copy(
                            selectedIds = current.expression.selectedIds + pageIds,
                            selectionMode = pageIds.isNotEmpty() || current.expression.selectedIds.isNotEmpty(),
                        ),
                )
            }
        }

        public fun clearExpressionSelection() {
            mutableState.update {
                it.copy(expression = it.expression.copy(selectedIds = emptySet(), selectionMode = false))
            }
        }

        public fun toggleExpressionStar(item: ExpressionItem) {
            toggleExpressionCuratedById(
                expressionId = item.id,
                targetApproved = !item.isUserCurated,
            )
        }

        public fun toggleClusterMemberStar(member: ExpressionClusterMemberItem) {
            toggleExpressionCuratedById(
                expressionId = member.id,
                targetApproved = !member.isUserCurated,
            )
        }

        private fun toggleExpressionCuratedById(
            expressionId: Long,
            targetApproved: Boolean,
        ) {
            viewModelScope.launch {
                when (val result = expressionRepository.updateReviewStatus(expressionId, targetApproved)) {
                    is ApiResult.Success -> {
                        val updated = result.value
                        val resolvedChecked = updated?.checked ?: targetApproved
                        val resolvedModifier =
                            updated?.modifier ?: if (targetApproved) ExpressionModifierKind.User else null
                        mutableState.update { current ->
                            val updatedClusterMap =
                                current.clusters.membersByClusterKey.mapValues { (_, members) ->
                                    members.map { member ->
                                        if (member.id == expressionId) {
                                            member.copy(
                                                checked = resolvedChecked,
                                                modifier = resolvedModifier,
                                            )
                                        } else {
                                            member
                                        }
                                    }
                                }
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        items =
                                            current.expression.items.map { existing ->
                                                if (existing.id == expressionId) {
                                                    updated ?: existing.copy(
                                                        checked = resolvedChecked,
                                                        modifier = resolvedModifier,
                                                    )
                                                } else {
                                                    existing
                                                }
                                            },
                                    ),
                                clusters = current.clusters.copy(membersByClusterKey = updatedClusterMap),
                            )
                        }
                        refreshExpressionStatsOnly()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun deleteExpression(id: Long) {
            mutableState.update { it.copy(expression = it.expression.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = expressionRepository.deleteExpression(id)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            val closingEditor =
                                if (current.expressionEditor.expressionId == id) {
                                    current.expressionEditor.copy(sheetOpen = false, dirty = false, saving = false)
                                } else {
                                    current.expressionEditor
                                }
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        busyAction = false,
                                        selectedIds = current.expression.selectedIds - id,
                                    ),
                                expressionEditor = closingEditor,
                            )
                        }
                        showFeedback(result.value.ifBlank { "表达方式已删除" })
                        loadExpressionAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(expression = it.expression.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun batchDeleteSelectedExpressions() {
            val ids =
                mutableState.value.expression.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(expression = it.expression.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = expressionRepository.batchDeleteExpressions(ids)) {
                    is ApiResult.Success -> {
                        mutableState.update {
                            it.copy(
                                expression =
                                    it.expression.copy(
                                        busyAction = false,
                                        selectedIds = emptySet(),
                                        selectionMode = false,
                                    ),
                            )
                        }
                        showFeedback(result.value.ifBlank { "已批量删除 ${ids.size} 条表达方式" })
                        loadExpressionAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(expression = it.expression.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun batchReviewSelectedExpressions(approved: Boolean) {
            val ids =
                mutableState.value.expression.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(expression = it.expression.copy(busyAction = true)) }
            viewModelScope.launch {
                val decisions = ids.map { id -> Triple(id, approved, false) }
                when (val result = expressionRepository.batchReviewExpressions(decisions)) {
                    is ApiResult.Success -> {
                        val outcome = result.value
                        mutableState.update {
                            it.copy(
                                expression =
                                    it.expression.copy(
                                        busyAction = false,
                                        selectedIds = emptySet(),
                                        selectionMode = false,
                                    ),
                            )
                        }
                        val label = if (approved) "精选" else "拒绝并移除"
                        val summary =
                            if (outcome.failed > 0) {
                                "批量$label 完成：成功 ${outcome.succeeded}，失败 ${outcome.failed}"
                            } else {
                                "已$label ${outcome.succeeded} 条表达方式"
                            }
                        showFeedback(summary, isError = outcome.failed > 0)
                        loadExpressionAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(expression = it.expression.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun clearSelectedChatExpressions() {
            val chatId = mutableState.value.expression.selectedChatId ?: return
            mutableState.update { it.copy(expression = it.expression.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = expressionRepository.clearChatExpressions(chatId)) {
                    is ApiResult.Success -> {
                        mutableState.update { it.copy(expression = it.expression.copy(busyAction = false)) }
                        showFeedback("已清空 ${result.value} 条表达方式")
                        loadExpressionAll(resetPage = true)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(expression = it.expression.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public suspend fun prepareExpressionExport(
            exportMode: String,
            chatId: String?,
            groupIndex: Int?,
        ): ApiResult<ExpressionExportDocument> {
            val exp = mutableState.value.expression
            return when (exportMode) {
                "selected" -> {
                    expressionRepository.exportExpressions(
                        chatId = null,
                        chatIds = null,
                        ids = exp.selectedIds.toList(),
                    )
                }

                "chat" -> {
                    expressionRepository.exportExpressions(
                        chatId = chatId,
                        chatIds = null,
                        ids = null,
                    )
                }

                "group" -> {
                    val group = exp.groups.firstOrNull { it.index == groupIndex }
                    expressionRepository.exportExpressions(
                        chatId = null,
                        chatIds = if (group == null || group.isGlobal) null else group.chatIds,
                        ids = null,
                    )
                }

                else -> {
                    expressionRepository.exportExpressions(chatId = null, chatIds = null, ids = null)
                }
            }
        }

        private fun refreshExpressionStatsOnly() {
            val includeLegacy = mutableState.value.expression.includeLegacy
            viewModelScope.launch {
                val stats = (expressionRepository.loadStats(includeLegacy) as? ApiResult.Success)?.value
                val reviewStats = (expressionRepository.loadReviewStats() as? ApiResult.Success)?.value
                mutableState.update { current ->
                    current.copy(
                        expression =
                            current.expression.copy(
                                stats = stats ?: current.expression.stats,
                                reviewStats = reviewStats ?: current.expression.reviewStats,
                            ),
                    )
                }
            }
        }

        private fun ensureVectorBuildPolling() {
            if (vectorBuildPollingJob?.isActive == true) return
            vectorBuildPollingJob =
                viewModelScope.launch {
                    while (isActive) {
                        delay(LearningConstants.VECTOR_POLL_INTERVAL_MILLIS)
                        val result = expressionRepository.loadVectorBuildProgress()
                        if (result is ApiResult.Success) {
                            mutableState.update { current ->
                                current.copy(expression = current.expression.copy(vectorBuildProgress = result.value))
                            }
                            if (result.value.state != ExpressionVectorBuildState.Pending &&
                                result.value.state != ExpressionVectorBuildState.Running
                            ) {
                                break
                            }
                        } else {
                            break
                        }
                    }
                }
        }

        // ---------------------------------------------------------------- 表达：快速审核工作台

        public fun openExpressionQuickReview(mode: ExpressionQuickReviewMode = ExpressionQuickReviewMode.UncheckedRandom) {
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.ExpressionQuickReview).copy(
                    quickReview =
                        ExpressionQuickReviewUiState(
                            mode = mode,
                            loading = true,
                            stats = current.expression.reviewStats,
                        ),
                )
            }
            fetchQuickReviewBatch(initial = true)
        }

        public fun switchQuickReviewMode(mode: ExpressionQuickReviewMode) {
            if (mutableState.value.quickReview.mode == mode) return
            openExpressionQuickReview(mode)
        }

        private fun fetchQuickReviewBatch(initial: Boolean) {
            val qr = mutableState.value.quickReview
            if (!initial && (qr.prefetching || !qr.hasMore)) return
            mutableState.update { current ->
                current.copy(
                    quickReview =
                        current.quickReview.copy(
                            loading = initial,
                            prefetching = !initial,
                            errorMessage = null,
                        ),
                )
            }
            viewModelScope.launch {
                val statsDeferred = async { expressionRepository.loadReviewStats() }
                val excludeIds =
                    if (qr.mode == ExpressionQuickReviewMode.UncheckedRandom) {
                        qr.seenIds.toList()
                    } else {
                        emptyList()
                    }
                val pageToRequest =
                    if (qr.mode == ExpressionQuickReviewMode.UncheckedRandom) 1 else qr.nextPage
                val listResult =
                    expressionRepository.loadReviewList(
                        mode = qr.mode,
                        page = pageToRequest,
                        pageSize = LearningConstants.QUICK_REVIEW_BATCH_SIZE,
                        excludeIds = excludeIds,
                    )
                val latestStats = (statsDeferred.await() as? ApiResult.Success)?.value
                when (listResult) {
                    is ApiResult.Success -> {
                        val incoming = listResult.value.items
                        mutableState.update { current ->
                            val existingIds =
                                current.quickReview.queue
                                    .map(ExpressionItem::id)
                                    .toSet()
                            val uniqueIncoming = incoming.filter { item -> item.id !in existingIds }
                            val mergedQueue =
                                if (initial) uniqueIncoming else current.quickReview.queue + uniqueIncoming
                            val nextSeen = current.quickReview.seenIds + uniqueIncoming.map(ExpressionItem::id)
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        reviewStats = latestStats ?: current.expression.reviewStats,
                                    ),
                                quickReview =
                                    current.quickReview.copy(
                                        loading = false,
                                        prefetching = false,
                                        errorMessage = null,
                                        queue = mergedQueue,
                                        currentIndex =
                                            if (initial) {
                                                0
                                            } else if (mergedQueue.isEmpty()) {
                                                0
                                            } else {
                                                current.quickReview.currentIndex.coerceIn(0, mergedQueue.lastIndex)
                                            },
                                        seenIds = nextSeen,
                                        nextPage = pageToRequest + 1,
                                        hasMore = incoming.size >= LearningConstants.QUICK_REVIEW_BATCH_SIZE,
                                        stats = latestStats ?: current.quickReview.stats,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                quickReview =
                                    current.quickReview.copy(
                                        loading = false,
                                        prefetching = false,
                                        errorMessage = formatApiError(listResult.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun submitQuickReviewDecision(approved: Boolean) {
            val qr = mutableState.value.quickReview
            val item = qr.currentItem ?: return
            if (qr.submitting) return
            mutableState.update { it.copy(quickReview = it.quickReview.copy(submitting = true, errorMessage = null)) }
            viewModelScope.launch {
                val requireUnchecked = qr.mode == ExpressionQuickReviewMode.UncheckedRandom
                when (
                    val result =
                        expressionRepository.batchReviewExpressions(
                            listOf(Triple(item.id, approved, requireUnchecked)),
                        )
                ) {
                    is ApiResult.Success -> {
                        val outcome = result.value
                        val itemResult = outcome.results.firstOrNull()
                        val conflict = outcome.failed > 0 && itemResult != null && !itemResult.success
                        mutableState.update { current ->
                            val curQr = current.quickReview
                            val nextQueue = curQr.queue.filterNot { it.id == item.id }
                            val nextIndex =
                                if (nextQueue.isEmpty()) {
                                    0
                                } else {
                                    curQr.safeIndex.coerceIn(0, nextQueue.lastIndex)
                                }
                            current.copy(
                                quickReview =
                                    curQr.copy(
                                        submitting = false,
                                        queue = nextQueue,
                                        currentIndex = nextIndex,
                                        sessionApprovedCount =
                                            curQr.sessionApprovedCount + if (!conflict && approved) 1 else 0,
                                        sessionRejectedCount =
                                            curQr.sessionRejectedCount + if (!conflict && !approved) 1 else 0,
                                    ),
                            )
                        }
                        if (conflict) {
                            showFeedback("条目已变更：${itemResult.message}", isError = true)
                        }
                        refreshQuickReviewAfterAdvance()
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(quickReview = it.quickReview.copy(submitting = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun previousQuickReviewCard() {
            val qr = mutableState.value.quickReview
            if (!qr.canGoPrevious || qr.submitting) return
            mutableState.update { current ->
                current.copy(
                    quickReview =
                        current.quickReview.copy(
                            currentIndex = (current.quickReview.safeIndex - 1).coerceAtLeast(0),
                        ),
                )
            }
        }

        public fun nextQuickReviewCard() {
            val qr = mutableState.value.quickReview
            if (qr.queue.isEmpty() || qr.submitting) return
            if (!qr.canGoNext) {
                if (qr.hasMore && !qr.prefetching) {
                    fetchQuickReviewBatch(initial = false)
                }
                return
            }
            mutableState.update { current ->
                val curQr = current.quickReview
                current.copy(
                    quickReview =
                        curQr.copy(
                            currentIndex = (curQr.safeIndex + 1).coerceAtMost(curQr.queue.lastIndex),
                            sessionSkippedCount = curQr.sessionSkippedCount + 1,
                        ),
                )
            }
            maybePrefetchQuickReview()
        }

        public fun skipQuickReviewCard() {
            nextQuickReviewCard()
        }

        private fun maybePrefetchQuickReview() {
            val qr = mutableState.value.quickReview
            val remainingAfterCurrent = (qr.queue.lastIndex - qr.safeIndex).coerceAtLeast(0)
            if (remainingAfterCurrent < LearningConstants.QUICK_REVIEW_PREFETCH_THRESHOLD && qr.hasMore) {
                fetchQuickReviewBatch(initial = false)
            }
        }

        private fun refreshQuickReviewAfterAdvance() {
            val qr = mutableState.value.quickReview
            val remainingAfterCurrent = (qr.queue.lastIndex - qr.safeIndex).coerceAtLeast(0)
            if (remainingAfterCurrent < LearningConstants.QUICK_REVIEW_PREFETCH_THRESHOLD && qr.hasMore) {
                fetchQuickReviewBatch(initial = false)
            } else {
                viewModelScope.launch {
                    val stats = (expressionRepository.loadReviewStats() as? ApiResult.Success)?.value
                    if (stats != null) {
                        mutableState.update { current ->
                            current.copy(
                                expression = current.expression.copy(reviewStats = stats),
                                quickReview = current.quickReview.copy(stats = stats),
                            )
                        }
                    }
                }
            }
            loadExpressionList(page = mutableState.value.expression.page)
        }

        // ---------------------------------------------------------------- 表达：AI 审核记录与救回

        public fun openExpressionReviewLogs() {
            mutableState.update { pushSubPage(it, LearningSubPage.ExpressionReviewLogs) }
            loadExpressionReviewLogs()
        }

        public fun updateReviewLogsFilter(
            passed: Boolean?,
            chatId: String?,
        ) {
            mutableState.update { current ->
                current.copy(
                    reviewLogs =
                        current.reviewLogs.copy(
                            passedFilter = passed,
                            chatIdFilter = chatId,
                        ),
                )
            }
            loadExpressionReviewLogs()
        }

        public fun loadExpressionReviewLogs() {
            val logsState = mutableState.value.reviewLogs
            mutableState.update { it.copy(reviewLogs = it.reviewLogs.copy(loading = true, errorMessage = null)) }
            viewModelScope.launch {
                when (
                    val result =
                        expressionRepository.loadReviewLogs(
                            limit = LearningConstants.REVIEW_LOGS_DEFAULT_LIMIT,
                            passed = logsState.passedFilter,
                            chatId = logsState.chatIdFilter,
                        )
                ) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                reviewLogs =
                                    current.reviewLogs.copy(
                                        loading = false,
                                        errorMessage = null,
                                        items = result.value,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                reviewLogs =
                                    current.reviewLogs.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun approveReviewLog(reviewLogId: String) {
            mutableState.update { current ->
                current.copy(reviewLogs = current.reviewLogs.copy(rescuingIds = current.reviewLogs.rescuingIds + reviewLogId))
            }
            viewModelScope.launch {
                when (val result = expressionRepository.approveReviewLog(reviewLogId)) {
                    is ApiResult.Success -> {
                        val rescuedId = result.value?.id
                        mutableState.update { current ->
                            current.copy(
                                reviewLogs =
                                    current.reviewLogs.copy(
                                        rescuingIds = current.reviewLogs.rescuingIds - reviewLogId,
                                        items =
                                            current.reviewLogs.items.map { log ->
                                                if (log.id == reviewLogId) {
                                                    log.copy(rescued = true, rescuedExpressionId = rescuedId ?: log.rescuedExpressionId)
                                                } else {
                                                    log
                                                }
                                            },
                                    ),
                            )
                        }
                        showFeedback(if (rescuedId != null) "已人工通过（#$rescuedId）" else "已人工通过")
                        loadExpressionAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(reviewLogs = current.reviewLogs.copy(rescuingIds = current.reviewLogs.rescuingIds - reviewLogId))
                        }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 表达：聚类与向量库管理

        public fun openExpressionClusters() {
            mutableState.update { pushSubPage(it, LearningSubPage.ExpressionClusters) }
            loadExpressionClusters()
            loadVectorSpaces()
        }

        public fun loadExpressionClusters() {
            mutableState.update { it.copy(clusters = it.clusters.copy(loading = true, errorMessage = null)) }
            viewModelScope.launch {
                when (val result = expressionRepository.loadClusters()) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                clusters =
                                    current.clusters.copy(
                                        loading = false,
                                        errorMessage = null,
                                        snapshot = result.value,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                clusters =
                                    current.clusters.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun refreshExpressionClustersAndVectors() {
            loadExpressionClusters()
            loadVectorSpaces()
        }

        public fun updateClustersSearch(query: String) {
            mutableState.update { it.copy(clusters = it.clusters.copy(searchQuery = query)) }
        }

        /** 打开指定聚类的四级成员详情页并按需加载全部成员。 */
        public fun openClusterDetail(cluster: ExpressionClusterInfo) {
            val key = "${cluster.embeddingProfileMarker}#${cluster.clusterId}"
            val alreadyLoaded = key in mutableState.value.clusters.membersByClusterKey
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.ExpressionClusterDetail).copy(
                    clusters =
                        current.clusters.copy(
                            selectedCluster = cluster,
                            detailSearchQuery = "",
                        ),
                )
            }
            if (!alreadyLoaded) {
                loadClusterMembersFor(cluster)
            }
        }

        public fun refreshSelectedClusterMembers() {
            val cluster = mutableState.value.clusters.selectedCluster ?: return
            loadClusterMembersFor(cluster)
        }

        public fun updateClusterDetailSearch(query: String) {
            mutableState.update { it.copy(clusters = it.clusters.copy(detailSearchQuery = query)) }
        }

        private fun loadClusterMembersFor(cluster: ExpressionClusterInfo) {
            val key = "${cluster.embeddingProfileMarker}#${cluster.clusterId}"
            mutableState.update { it.copy(clusters = it.clusters.copy(loadingMembersKey = key)) }
            viewModelScope.launch {
                when (val result = expressionRepository.loadClusterMembers(cluster.clusterId, cluster.embeddingProfileMarker)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                clusters =
                                    current.clusters.copy(
                                        loadingMembersKey = null,
                                        membersByClusterKey = current.clusters.membersByClusterKey + (key to result.value),
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(clusters = current.clusters.copy(loadingMembersKey = null))
                        }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun openVectorSpacesSheet() {
            mutableState.update { it.copy(expression = it.expression.copy(vectorSpacesSheetOpen = true)) }
            loadVectorSpaces()
        }

        public fun closeVectorSpacesSheet() {
            vectorSpacePollingJob?.cancel()
            vectorSpacePollingJob = null
            mutableState.update { it.copy(expression = it.expression.copy(vectorSpacesSheetOpen = false)) }
        }

        public fun loadVectorSpaces() {
            mutableState.update {
                it.copy(expression = it.expression.copy(vectorSpacesLoading = true, vectorSpacesError = null))
            }
            viewModelScope.launch {
                when (val result = expressionRepository.loadVectorSpaces()) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        vectorSpacesLoading = false,
                                        vectorSpacesError = null,
                                        vectorSpaces = result.value,
                                    ),
                            )
                        }
                        val hasSyncing =
                            result.value.items.any { it.status == ExpressionVectorSpaceStatus.Syncing }
                        val onClustersPage =
                            mutableState.value.subPage == LearningSubPage.ExpressionClusters ||
                                mutableState.value.expression.vectorSpacesSheetOpen
                        if (hasSyncing && onClustersPage) {
                            ensureVectorSpacePolling()
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                expression =
                                    current.expression.copy(
                                        vectorSpacesLoading = false,
                                        vectorSpacesError = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun deleteVectorSpace(spaceId: String) {
            viewModelScope.launch {
                when (val result = expressionRepository.deleteVectorSpace(spaceId)) {
                    is ApiResult.Success -> {
                        showFeedback(result.value.ifBlank { "向量库分组已删除" })
                        loadVectorSpaces()
                        loadExpressionClusters()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        private fun ensureVectorSpacePolling() {
            if (vectorSpacePollingJob?.isActive == true) return
            vectorSpacePollingJob =
                viewModelScope.launch {
                    while (isActive &&
                        (
                            mutableState.value.subPage == LearningSubPage.ExpressionClusters ||
                                mutableState.value.expression.vectorSpacesSheetOpen
                        )
                    ) {
                        delay(LearningConstants.VECTOR_POLL_INTERVAL_MILLIS)
                        val result = expressionRepository.loadVectorSpaces()
                        if (result is ApiResult.Success) {
                            mutableState.update { current ->
                                current.copy(expression = current.expression.copy(vectorSpaces = result.value))
                            }
                            if (result.value.items.none { it.status == ExpressionVectorSpaceStatus.Syncing }) {
                                break
                            }
                        } else {
                            break
                        }
                    }
                }
        }

        // ---------------------------------------------------------------- 表达：新建与编辑（弹窗表单）

        public fun openNewExpressionEditor() {
            val exp = mutableState.value.expression
            val defaultChatId =
                exp.selectedChatId
                    ?: exp.orderedChatTargets
                        .firstOrNull()
                        ?.chatId
                        .orEmpty()
            mutableState.update { current ->
                current.copy(
                    expressionEditor =
                        ExpressionEditorUiState(
                            sheetOpen = true,
                            expressionId = null,
                            isGlobal = defaultChatId.isBlank(),
                            chatId = defaultChatId,
                            checked = true,
                            originalChecked = true,
                            returnToSubPage = current.subPage,
                        ),
                )
            }
            ensureExpressionChatTargetsLoaded()
        }

        public fun openEditExpressionEditor(
            item: ExpressionItem,
            returnToSubPage: LearningSubPage = mutableState.value.subPage,
        ) {
            mutableState.update { current ->
                current.copy(
                    expressionEditor =
                        ExpressionEditorUiState(
                            sheetOpen = true,
                            expressionId = item.id,
                            loadingDetail = true,
                            isGlobal = item.isGlobal,
                            chatId = item.chatId,
                            situation = item.situation,
                            style = item.style,
                            checked = item.isUserCurated,
                            originalChecked = item.isUserCurated,
                            returnToSubPage = returnToSubPage,
                            dirty = false,
                        ),
                )
            }
            ensureExpressionChatTargetsLoaded()
            loadExpressionDetailIntoEditor(item.id)
        }

        public fun openEditExpressionById(
            expressionId: Long,
            returnToSubPage: LearningSubPage = mutableState.value.subPage,
        ) {
            mutableState.update { current ->
                current.copy(
                    expressionEditor =
                        ExpressionEditorUiState(
                            sheetOpen = true,
                            expressionId = expressionId,
                            loadingDetail = true,
                            returnToSubPage = returnToSubPage,
                        ),
                )
            }
            ensureExpressionChatTargetsLoaded()
            loadExpressionDetailIntoEditor(expressionId)
        }

        public fun closeExpressionEditor() {
            mutableState.update { current ->
                current.copy(
                    expressionEditor =
                        current.expressionEditor.copy(
                            sheetOpen = false,
                            dirty = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        private fun ensureExpressionChatTargetsLoaded() {
            if (mutableState.value.expression.chatTargets
                    .isNotEmpty() || sessionController.activeSession.value == null
            ) {
                return
            }
            val includeLegacy = mutableState.value.expression.includeLegacy
            viewModelScope.launch {
                val targets = (expressionRepository.loadChatTargets(includeLegacy) as? ApiResult.Success)?.value
                if (!targets.isNullOrEmpty()) {
                    mutableState.update { current ->
                        current.copy(expression = current.expression.copy(chatTargets = targets))
                    }
                }
            }
        }

        private fun loadExpressionDetailIntoEditor(expressionId: Long) {
            viewModelScope.launch {
                when (val result = expressionRepository.loadDetail(expressionId)) {
                    is ApiResult.Success -> {
                        val detail = result.value
                        if (detail != null) {
                            mutableState.update { current ->
                                if (current.expressionEditor.expressionId != expressionId) return@update current
                                current.copy(
                                    expressionEditor =
                                        current.expressionEditor.copy(
                                            loadingDetail = false,
                                            isGlobal = detail.isGlobal,
                                            chatId = detail.chatId,
                                            situation = detail.situation,
                                            style = detail.style,
                                            checked = detail.isUserCurated,
                                            originalChecked = detail.isUserCurated,
                                            dirty = false,
                                            errorMessage = null,
                                        ),
                                )
                            }
                        } else {
                            mutableState.update {
                                it.copy(expressionEditor = it.expressionEditor.copy(loadingDetail = false))
                            }
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                expressionEditor =
                                    current.expressionEditor.copy(
                                        loadingDetail = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updateExpressionEditorDraft(
            isGlobal: Boolean = mutableState.value.expressionEditor.isGlobal,
            chatId: String = mutableState.value.expressionEditor.chatId,
            situation: String = mutableState.value.expressionEditor.situation,
            style: String = mutableState.value.expressionEditor.style,
            checked: Boolean = mutableState.value.expressionEditor.checked,
        ) {
            mutableState.update { current ->
                current.copy(
                    expressionEditor =
                        current.expressionEditor.copy(
                            isGlobal = isGlobal,
                            chatId = chatId,
                            situation = situation,
                            style = style,
                            checked = checked,
                            dirty = true,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun saveExpressionEditor() {
            val editor = mutableState.value.expressionEditor
            if (editor.saving) return
            if (editor.situation.isBlank() || editor.style.isBlank()) {
                mutableState.update {
                    it.copy(expressionEditor = it.expressionEditor.copy(errorMessage = "情境与风格均不能为空"))
                }
                return
            }
            if (!editor.isEditMode && !editor.isGlobal && editor.chatId.isBlank()) {
                mutableState.update {
                    it.copy(expressionEditor = it.expressionEditor.copy(errorMessage = "非全局表达必须选择归属聊天"))
                }
                return
            }
            mutableState.update { it.copy(expressionEditor = it.expressionEditor.copy(saving = true, errorMessage = null)) }
            viewModelScope.launch {
                val id = editor.expressionId
                val saveResult =
                    if (id == null) {
                        expressionRepository.createExpression(
                            situation = editor.situation,
                            style = editor.style,
                            chatId = editor.chatId,
                            isGlobal = editor.isGlobal,
                        )
                    } else {
                        val updated =
                            expressionRepository.updateExpression(
                                expressionId = id,
                                situation = editor.situation,
                                style = editor.style,
                                chatId = if (editor.isGlobal) null else editor.chatId,
                            )
                        if (updated is ApiResult.Success && editor.checked != editor.originalChecked) {
                            expressionRepository.updateReviewStatus(id, editor.checked)
                        } else {
                            updated
                        }
                    }
                when (saveResult) {
                    is ApiResult.Success -> {
                        val savedItem = saveResult.value
                        val returnTo = editor.returnToSubPage
                        mutableState.update { current ->
                            val updatedQueue =
                                if (savedItem != null && returnTo == LearningSubPage.ExpressionQuickReview) {
                                    current.quickReview.queue.map { q -> if (q.id == savedItem.id) savedItem else q }
                                } else {
                                    current.quickReview.queue
                                }
                            val nextSubPage =
                                if (current.subPage == LearningSubPage.ExpressionEditor) returnTo else current.subPage
                            current.copy(
                                subPage = nextSubPage,
                                expressionEditor =
                                    current.expressionEditor.copy(
                                        sheetOpen = false,
                                        saving = false,
                                        dirty = false,
                                    ),
                                quickReview = current.quickReview.copy(queue = updatedQueue),
                            )
                        }
                        showFeedback(if (id == null) "表达方式已创建" else "表达方式已保存")
                        loadExpressionAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                expressionEditor =
                                    current.expressionEditor.copy(
                                        saving = false,
                                        errorMessage = formatApiError(saveResult.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 表达：JSON 导入与旧版 SQLite 导入

        public fun openExpressionJsonImport() {
            val defaultChatId =
                mutableState.value.expression.selectedChatId
                    ?: mutableState.value.expression.chatTargets
                        .firstOrNull()
                        ?.chatId
                        .orEmpty()
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.ExpressionJsonImport).copy(
                    expressionImport =
                        ExpressionJsonImportUiState(
                            isGlobal = defaultChatId.isBlank(),
                            targetChatId = defaultChatId,
                        ),
                )
            }
        }

        public fun loadExpressionImportFile(
            fileName: String,
            rawJson: String,
        ) {
            val parsed: List<ExpressionImportDraft>? = expressionRepository.parseImportJson(rawJson)
            mutableState.update { current ->
                if (parsed == null) {
                    current.copy(
                        expressionImport =
                            current.expressionImport.copy(
                                fileName = fileName,
                                items = emptyList(),
                                parseError = "JSON 格式不合法或缺少 expressions 字段",
                                resultMessage = null,
                            ),
                    )
                } else {
                    current.copy(
                        expressionImport =
                            current.expressionImport.copy(
                                fileName = fileName,
                                items = parsed,
                                parseError = null,
                                resultMessage = null,
                            ),
                    )
                }
            }
        }

        public fun updateExpressionImportTarget(
            isGlobal: Boolean,
            targetChatId: String,
        ) {
            mutableState.update { current ->
                current.copy(
                    expressionImport =
                        current.expressionImport.copy(
                            isGlobal = isGlobal,
                            targetChatId = targetChatId,
                        ),
                )
            }
        }

        public fun executeExpressionJsonImport() {
            val imp = mutableState.value.expressionImport
            if (imp.importing || imp.items.isEmpty()) return
            if (!imp.isGlobal && imp.targetChatId.isBlank()) {
                mutableState.update { it.copy(expressionImport = it.expressionImport.copy(parseError = "请选择目标聊天或切换为全局导入")) }
                return
            }
            mutableState.update { it.copy(expressionImport = it.expressionImport.copy(importing = true, parseError = null)) }
            viewModelScope.launch {
                when (
                    val result =
                        expressionRepository.importExpressions(
                            chatId = imp.targetChatId,
                            isGlobal = imp.isGlobal,
                            items = imp.items,
                        )
                ) {
                    is ApiResult.Success -> {
                        val outcome = result.value
                        val summary =
                            "导入完成：新增 ${outcome.importedCount}，跳过 ${outcome.skippedCount}，失败 ${outcome.failedCount}"
                        mutableState.update {
                            it.copy(
                                expressionImport =
                                    it.expressionImport.copy(
                                        importing = false,
                                        resultMessage = summary,
                                    ),
                            )
                        }
                        showFeedback(summary, isError = outcome.failedCount > 0)
                        loadExpressionAll(resetPage = true)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                expressionImport =
                                    it.expressionImport.copy(
                                        importing = false,
                                        parseError = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun openLegacyExpressionImport() {
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.LegacyExpressionImport).copy(
                    legacyImport = LegacyExpressionImportUiState(),
                )
            }
        }

        public fun updateLegacyDbPathInput(path: String) {
            mutableState.update { it.copy(legacyImport = it.legacyImport.copy(dbPathInput = path, errorMessage = null)) }
        }

        public fun previewLegacyByPath() {
            val path =
                mutableState.value.legacyImport.dbPathInput
                    .trim()
            if (path.isEmpty()) {
                mutableState.update { it.copy(legacyImport = it.legacyImport.copy(errorMessage = "请输入服务端旧版数据库路径")) }
                return
            }
            mutableState.update { it.copy(legacyImport = it.legacyImport.copy(previewLoading = true, errorMessage = null)) }
            viewModelScope.launch {
                applyLegacyPreviewResult(expressionRepository.previewLegacyImportByPath(path))
            }
        }

        public fun previewLegacyByFile(
            file: File,
            displayName: String,
        ) {
            mutableState.update {
                it.copy(
                    legacyImport =
                        it.legacyImport.copy(
                            uploadingFile = true,
                            uploadProgress = 0f,
                            errorMessage = null,
                        ),
                )
            }
            viewModelScope.launch {
                try {
                    val result =
                        expressionRepository.previewLegacyImportByFile(
                            file = file,
                            displayName = displayName,
                            onProgress = { transferred, total ->
                                val progress = if (total > 0L) (transferred.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                mutableState.update { current ->
                                    current.copy(legacyImport = current.legacyImport.copy(uploadProgress = progress))
                                }
                            },
                        )
                    applyLegacyPreviewResult(result)
                } finally {
                    runCatching { file.delete() }
                }
            }
        }

        private fun applyLegacyPreviewResult(result: ApiResult<LegacyExpressionPreview>) {
            when (result) {
                is ApiResult.Success -> {
                    val preview = result.value
                    val initialMappings =
                        preview.groups.associate { group ->
                            val preselected =
                                group.matchedSessionId?.let(::listOf)
                                    ?: if (group.matchedSessions.size == 1) {
                                        listOf(group.matchedSessions.first().sessionId)
                                    } else {
                                        emptyList()
                                    }
                            group.oldChatId to preselected
                        }
                    mutableState.update { current ->
                        current.copy(
                            legacyImport =
                                current.legacyImport.copy(
                                    uploadingFile = false,
                                    previewLoading = false,
                                    preview = preview,
                                    mappings = initialMappings,
                                    errorMessage = null,
                                    resultMessage = null,
                                ),
                        )
                    }
                }

                is ApiResult.Failure -> {
                    mutableState.update { current ->
                        current.copy(
                            legacyImport =
                                current.legacyImport.copy(
                                    uploadingFile = false,
                                    previewLoading = false,
                                    errorMessage = formatApiError(result.error),
                                ),
                        )
                    }
                }
            }
        }

        public fun toggleLegacyGroupMapping(
            oldChatId: String,
            targetChatId: String,
        ) {
            mutableState.update { current ->
                val existing = current.legacyImport.mappings[oldChatId].orEmpty()
                val next =
                    if (targetChatId in existing) existing - targetChatId else existing + targetChatId
                current.copy(
                    legacyImport =
                        current.legacyImport.copy(
                            mappings = current.legacyImport.mappings + (oldChatId to next),
                        ),
                )
            }
        }

        public fun executeLegacyImport() {
            val legacy = mutableState.value.legacyImport
            val preview = legacy.preview ?: return
            if (legacy.importing) return
            val validMappings = legacy.mappings.filterValues { it.isNotEmpty() }
            if (validMappings.isEmpty()) {
                mutableState.update { it.copy(legacyImport = it.legacyImport.copy(errorMessage = "请至少为一个旧聊天分组选择目标聊天")) }
                return
            }
            mutableState.update { it.copy(legacyImport = it.legacyImport.copy(importing = true, errorMessage = null)) }
            viewModelScope.launch {
                when (val result = expressionRepository.executeLegacyImport(preview.dbPath, validMappings)) {
                    is ApiResult.Success -> {
                        val out = result.value
                        val summary =
                            "迁移完成：导入 ${out.importedCount}，跳过 ${out.skippedCount}，失败 ${out.failedCount}，忽略分组 ${out.ignoredGroupCount}"
                        mutableState.update {
                            it.copy(
                                legacyImport =
                                    it.legacyImport.copy(
                                        importing = false,
                                        resultMessage = summary,
                                    ),
                            )
                        }
                        showFeedback(summary, isError = out.failedCount > 0)
                        loadExpressionAll(resetPage = true)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                legacyImport =
                                    it.legacyImport.copy(
                                        importing = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 域 B：黑话

        public fun loadJargonAll(resetPage: Boolean = false) {
            val targetPage = if (resetPage) 1 else mutableState.value.jargon.page
            viewModelScope.launch {
                val chatsDeferred = async { jargonRepository.loadChats(includeEmpty = false) }
                val allTargetsDeferred = async { jargonRepository.loadChats(includeEmpty = true) }
                val groupsDeferred = async { jargonRepository.loadGroups() }
                val statsDeferred = async { jargonRepository.loadStats() }

                val chats = (chatsDeferred.await() as? ApiResult.Success)?.value
                val targets = (allTargetsDeferred.await() as? ApiResult.Success)?.value
                val groups = (groupsDeferred.await() as? ApiResult.Success)?.value
                val stats = (statsDeferred.await() as? ApiResult.Success)?.value

                mutableState.update { current ->
                    current.copy(
                        jargon =
                            current.jargon.copy(
                                chats = chats ?: current.jargon.chats,
                                allChatTargets = targets ?: current.jargon.allChatTargets,
                                groups = groups ?: current.jargon.groups,
                                stats = stats ?: current.jargon.stats,
                            ),
                    )
                }
            }
            loadJargonList(page = targetPage)
        }

        public fun loadJargonList(page: Int = mutableState.value.jargon.page) {
            val gen = jargonListGen.incrementAndGet()
            val jar = mutableState.value.jargon
            val sessionId: String? =
                if (!jar.globalOnly && jar.scopeMode == LearningScopeMode.Chat) jar.selectedSessionId else null
            val selectedGroup = if (!jar.globalOnly && jar.scopeMode == LearningScopeMode.Group) jar.selectedGroup else null
            if (!jar.globalOnly && jar.scopeMode == LearningScopeMode.Group &&
                (selectedGroup == null || (!selectedGroup.isGlobal && selectedGroup.sessionIds.isEmpty()))
            ) {
                mutableState.update { current ->
                    current.copy(
                        jargon =
                            current.jargon.copy(
                                loading = false,
                                errorMessage = null,
                                items = emptyList(),
                                total = 0,
                                page = 1,
                            ),
                    )
                }
                return
            }
            val sessionIds: List<String>? =
                if (selectedGroup != null && !selectedGroup.isGlobal) {
                    selectedGroup.sessionIds
                } else {
                    null
                }
            mutableState.update {
                it.copy(jargon = it.jargon.copy(loading = true, errorMessage = null, page = page.coerceAtLeast(1)))
            }
            viewModelScope.launch {
                val result =
                    jargonRepository.loadList(
                        page = page.coerceAtLeast(1),
                        pageSize = jar.pageSize,
                        search = jar.searchQuery,
                        sessionId = sessionId,
                        sessionIds = sessionIds,
                        statusFilter = jar.statusFilter,
                        completeFilter = jar.completeFilter,
                        isGlobal = if (jar.globalOnly) true else null,
                        sortBy = jar.sortBy,
                    )
                if (gen != jargonListGen.get()) return@launch
                when (result) {
                    is ApiResult.Success -> {
                        val data = result.value
                        val totalPages = ((data.total + data.pageSize - 1) / data.pageSize).coerceAtLeast(1)
                        if (data.items.isEmpty() && page > totalPages && data.total > 0) {
                            loadJargonList(page = totalPages)
                            return@launch
                        }
                        mutableState.update { current ->
                            current.copy(
                                jargon =
                                    current.jargon.copy(
                                        loading = false,
                                        errorMessage = null,
                                        items = data.items,
                                        total = data.total,
                                        page = data.page,
                                        pageSize = data.pageSize,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                jargon =
                                    current.jargon.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updateJargonSearch(query: String) {
            mutableState.update { it.copy(jargon = it.jargon.copy(searchQuery = query)) }
            jargonSearchJob?.cancel()
            jargonSearchJob =
                viewModelScope.launch {
                    delay(LearningConstants.SEARCH_DEBOUNCE_MILLIS)
                    loadJargonList(page = 1)
                }
        }

        public fun updateJargonSort(sortBy: JargonSortBy) {
            mutableState.update { it.copy(jargon = it.jargon.copy(sortBy = sortBy)) }
            persistConfig { it.copy(jargonSortBy = sortBy.wireValue) }
            loadJargonList(page = 1)
        }

        public fun updateJargonPageSize(pageSize: Int) {
            val safeSize = pageSize.coerceIn(10, 100)
            mutableState.update { it.copy(jargon = it.jargon.copy(pageSize = safeSize)) }
            persistConfig { it.copy(jargonPageSize = safeSize) }
            loadJargonList(page = 1)
        }

        public fun updateJargonStatusFilter(statusFilter: JargonStatusFilter) {
            mutableState.update { current ->
                current.copy(
                    jargon =
                        current.jargon.copy(
                            statusFilter = statusFilter,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            loadJargonList(page = 1)
        }

        public fun updateJargonCompleteFilter(completeFilter: JargonCompleteFilter) {
            mutableState.update { current ->
                current.copy(
                    jargon =
                        current.jargon.copy(
                            completeFilter = completeFilter,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            loadJargonList(page = 1)
        }

        public fun selectJargonScope(
            mode: LearningScopeMode,
            sessionId: String? = null,
            groupIndex: Int? = null,
            globalOnly: Boolean = false,
        ) {
            val normalizedGlobalOnly = mode == LearningScopeMode.All && globalOnly
            mutableState.update { current ->
                current.copy(
                    jargon =
                        current.jargon.copy(
                            scopeMode = mode,
                            globalOnly = normalizedGlobalOnly,
                            selectedSessionId = if (mode == LearningScopeMode.Chat) sessionId else null,
                            selectedGroupIndex = if (mode == LearningScopeMode.Group) groupIndex else null,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            loadJargonList(page = 1)
        }

        public fun resetJargonFilters() {
            mutableState.update {
                it.copy(
                    jargon =
                        it.jargon.copy(
                            scopeMode = LearningScopeMode.All,
                            globalOnly = false,
                            selectedSessionId = null,
                            selectedGroupIndex = null,
                            statusFilter = JargonStatusFilter.All,
                            completeFilter = JargonCompleteFilter.All,
                            sortBy = JargonSortBy.Time,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            persistConfig {
                it.copy(
                    jargonSortBy = JargonSortBy.Time.wireValue,
                )
            }
            loadJargonList(page = 1)
        }

        public fun toggleJargonSelection(id: Long) {
            mutableState.update { current ->
                val next =
                    if (id in current.jargon.selectedIds) {
                        current.jargon.selectedIds - id
                    } else {
                        current.jargon.selectedIds + id
                    }
                current.copy(
                    jargon =
                        current.jargon.copy(
                            selectedIds = next,
                            selectionMode = next.isNotEmpty(),
                        ),
                )
            }
        }

        public fun selectAllJargonsOnPage() {
            mutableState.update { current ->
                val pageIds =
                    current.jargon.items
                        .map(JargonItem::id)
                        .toSet()
                current.copy(
                    jargon =
                        current.jargon.copy(
                            selectedIds = current.jargon.selectedIds + pageIds,
                            selectionMode = pageIds.isNotEmpty() || current.jargon.selectedIds.isNotEmpty(),
                        ),
                )
            }
        }

        public fun clearJargonSelection() {
            mutableState.update { it.copy(jargon = it.jargon.copy(selectedIds = emptySet(), selectionMode = false)) }
        }

        public fun batchSetSelectedJargons(isJargon: Boolean) {
            val ids =
                mutableState.value.jargon.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = jargonRepository.batchSetJargon(ids, isJargon)) {
                    is ApiResult.Success -> {
                        mutableState.update {
                            it.copy(
                                jargon =
                                    it.jargon.copy(
                                        busyAction = false,
                                        selectedIds = emptySet(),
                                        selectionMode = false,
                                    ),
                            )
                        }
                        showFeedback(result.value.ifBlank { if (isJargon) "已标记为黑话" else "已标记为无黑话" })
                        loadJargonAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun deleteJargon(id: Long) {
            mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = jargonRepository.deleteJargon(id)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            val closingEditor =
                                if (current.jargonEditor.jargonId == id) {
                                    current.jargonEditor.copy(sheetOpen = false, saving = false, dirty = false)
                                } else {
                                    current.jargonEditor
                                }
                            val popped =
                                if (current.subPage == LearningSubPage.JargonEditor && current.jargonEditor.jargonId == id) {
                                    popSubPage(current)
                                } else {
                                    current
                                }
                            popped.copy(
                                jargon =
                                    popped.jargon.copy(
                                        busyAction = false,
                                        selectedIds = popped.jargon.selectedIds - id,
                                    ),
                                jargonEditor = closingEditor,
                            )
                        }
                        showFeedback("黑话词条已删除")
                        loadJargonAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun batchDeleteSelectedJargons() {
            val ids =
                mutableState.value.jargon.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = jargonRepository.batchDeleteJargons(ids)) {
                    is ApiResult.Success -> {
                        mutableState.update {
                            it.copy(
                                jargon =
                                    it.jargon.copy(
                                        busyAction = false,
                                        selectedIds = emptySet(),
                                        selectionMode = false,
                                    ),
                            )
                        }
                        showFeedback("已批量删除 ${result.value} 条黑话")
                        loadJargonAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(jargon = it.jargon.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun openNewJargonEditor() {
            val defaultSession =
                mutableState.value.jargon.selectedSessionId
                    ?.let(::listOf)
                    ?: mutableState.value.jargon.orderedChatTargets
                        .firstOrNull()
                        ?.sessionId
                        ?.let(::listOf)
                    ?: emptyList()
            mutableState.update { current ->
                current.copy(
                    jargonEditor =
                        JargonEditorUiState(
                            sheetOpen = true,
                            jargonId = null,
                            isGlobal = defaultSession.isEmpty(),
                            selectedSessionIds = defaultSession,
                            isJargon = true,
                        ),
                )
            }
        }

        public fun openEditJargonEditor(item: JargonItem) {
            mutableState.update { current ->
                current.copy(
                    jargonEditor =
                        JargonEditorUiState(
                            sheetOpen = true,
                            jargonId = item.id,
                            loadingDetail = true,
                            content = item.content,
                            meaning = item.meaning,
                            isGlobal = item.isGlobal,
                            selectedSessionIds = item.sessionIds,
                            isJargon = item.isJargon,
                            count = item.count,
                            isComplete = item.isComplete,
                            createdTimestamp = item.createdTimestamp,
                            updatedTimestamp = item.updatedTimestamp,
                            dirty = false,
                        ),
                )
            }
            viewModelScope.launch {
                when (val result = jargonRepository.loadDetail(item.id)) {
                    is ApiResult.Success -> {
                        val detail = result.value
                        if (detail != null) {
                            mutableState.update { current ->
                                if (current.jargonEditor.jargonId != item.id) return@update current
                                current.copy(
                                    jargonEditor =
                                        current.jargonEditor.copy(
                                            loadingDetail = false,
                                            content = detail.content,
                                            meaning = detail.meaning,
                                            isGlobal = detail.isGlobal,
                                            selectedSessionIds = detail.sessionIds,
                                            isJargon = detail.isJargon,
                                            count = detail.count,
                                            isComplete = detail.isComplete,
                                            createdTimestamp = detail.createdTimestamp,
                                            updatedTimestamp = detail.updatedTimestamp,
                                            dirty = false,
                                            errorMessage = null,
                                        ),
                                )
                            }
                        } else {
                            mutableState.update { it.copy(jargonEditor = it.jargonEditor.copy(loadingDetail = false)) }
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                jargonEditor =
                                    it.jargonEditor.copy(
                                        loadingDetail = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updateJargonEditorDraft(
            content: String = mutableState.value.jargonEditor.content,
            meaning: String = mutableState.value.jargonEditor.meaning,
            isGlobal: Boolean = mutableState.value.jargonEditor.isGlobal,
            selectedSessionIds: List<String> = mutableState.value.jargonEditor.selectedSessionIds,
            isJargon: Boolean = mutableState.value.jargonEditor.isJargon,
        ) {
            mutableState.update { current ->
                current.copy(
                    jargonEditor =
                        current.jargonEditor.copy(
                            content = content,
                            meaning = meaning,
                            isGlobal = isGlobal,
                            selectedSessionIds = selectedSessionIds,
                            isJargon = isJargon,
                            dirty = true,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun closeJargonEditor() {
            mutableState.update { current ->
                current.copy(
                    jargonEditor = current.jargonEditor.copy(sheetOpen = false, saving = false, dirty = false),
                )
            }
        }

        public fun saveJargonEditor() {
            val editor = mutableState.value.jargonEditor
            if (editor.saving) return
            if (editor.content.isBlank()) {
                mutableState.update { it.copy(jargonEditor = it.jargonEditor.copy(errorMessage = "黑话词条不能为空")) }
                return
            }
            if (!editor.isGlobal && editor.selectedSessionIds.isEmpty()) {
                mutableState.update { it.copy(jargonEditor = it.jargonEditor.copy(errorMessage = "非全局黑话至少选择一个归属聊天")) }
                return
            }
            mutableState.update { it.copy(jargonEditor = it.jargonEditor.copy(saving = true, errorMessage = null)) }
            viewModelScope.launch {
                val id = editor.jargonId
                val result =
                    if (id == null) {
                        jargonRepository.createJargon(
                            content = editor.content,
                            meaning = editor.meaning,
                            sessionIds = editor.selectedSessionIds,
                            isGlobal = editor.isGlobal,
                        )
                    } else {
                        jargonRepository.updateJargon(
                            jargonId = id,
                            content = editor.content,
                            meaning = editor.meaning,
                            sessionIds = editor.selectedSessionIds,
                            isGlobal = editor.isGlobal,
                            isJargon = editor.isJargon,
                        )
                    }
                when (result) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            val nextState =
                                if (current.subPage == LearningSubPage.JargonEditor) popSubPage(current) else current
                            nextState.copy(
                                jargonEditor = current.jargonEditor.copy(sheetOpen = false, saving = false, dirty = false),
                            )
                        }
                        showFeedback(if (id == null) "黑话词条已创建" else "黑话词条已保存")
                        loadJargonAll(resetPage = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                jargonEditor =
                                    it.jargonEditor.copy(
                                        saving = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public suspend fun prepareJargonExport(
            exportMode: String,
            sessionId: String?,
            groupIndex: Int?,
            includeChatInfo: Boolean,
        ): ApiResult<JargonExportDocument> {
            val jar = mutableState.value.jargon
            return when (exportMode) {
                "selected" -> {
                    jargonRepository.exportJargons(
                        ids = jar.selectedIds.toList(),
                        sessionIds = null,
                        includeChatInfo = includeChatInfo,
                    )
                }

                "chat" -> {
                    jargonRepository.exportJargons(
                        ids = null,
                        sessionIds = listOfNotNull(sessionId),
                        includeChatInfo = includeChatInfo,
                    )
                }

                "group" -> {
                    val group = jar.groups.firstOrNull { it.index == groupIndex }
                    jargonRepository.exportJargons(
                        ids = null,
                        sessionIds = if (group == null || group.isGlobal) null else group.sessionIds,
                        includeChatInfo = includeChatInfo,
                    )
                }

                else -> {
                    jargonRepository.exportJargons(ids = null, sessionIds = null, includeChatInfo = includeChatInfo)
                }
            }
        }

        public fun openJargonJsonImport() {
            val defaultSession =
                mutableState.value.jargon.selectedSessionId
                    ?.let(::listOf)
                    ?: mutableState.value.jargon.allChatTargets
                        .firstOrNull()
                        ?.sessionId
                        ?.let(::listOf)
                    ?: emptyList()
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.JargonJsonImport).copy(
                    jargonImport =
                        JargonJsonImportUiState(
                            isGlobal = defaultSession.isEmpty(),
                            targetSessionIds = defaultSession,
                        ),
                )
            }
        }

        public fun loadJargonImportFile(
            fileName: String,
            rawJson: String,
        ) {
            val parsed: List<JargonImportDraft>? = jargonRepository.parseImportJson(rawJson)
            mutableState.update { current ->
                if (parsed == null) {
                    current.copy(
                        jargonImport =
                            current.jargonImport.copy(
                                fileName = fileName,
                                items = emptyList(),
                                parseError = "JSON 格式不合法或缺少 jargons 字段",
                                resultMessage = null,
                            ),
                    )
                } else {
                    current.copy(
                        jargonImport =
                            current.jargonImport.copy(
                                fileName = fileName,
                                items = parsed,
                                parseError = null,
                                resultMessage = null,
                            ),
                    )
                }
            }
        }

        public fun updateJargonImportConfig(
            isGlobal: Boolean = mutableState.value.jargonImport.isGlobal,
            targetSessionIds: List<String> = mutableState.value.jargonImport.targetSessionIds,
            conflictMode: JargonConflictMode = mutableState.value.jargonImport.conflictMode,
        ) {
            mutableState.update { current ->
                current.copy(
                    jargonImport =
                        current.jargonImport.copy(
                            isGlobal = isGlobal,
                            targetSessionIds = targetSessionIds,
                            conflictMode = conflictMode,
                        ),
                )
            }
        }

        public fun executeJargonJsonImport() {
            val imp = mutableState.value.jargonImport
            if (imp.importing || imp.items.isEmpty()) return
            if (!imp.isGlobal && imp.targetSessionIds.isEmpty()) {
                mutableState.update { it.copy(jargonImport = it.jargonImport.copy(parseError = "请至少选择一个目标聊天或切换为全局导入")) }
                return
            }
            mutableState.update { it.copy(jargonImport = it.jargonImport.copy(importing = true, parseError = null)) }
            viewModelScope.launch {
                when (
                    val result =
                        jargonRepository.importJargons(
                            targetSessionIds = imp.targetSessionIds,
                            isGlobal = imp.isGlobal,
                            items = imp.items,
                            conflictMode = imp.conflictMode,
                        )
                ) {
                    is ApiResult.Success -> {
                        val out = result.value
                        val summary =
                            "导入完成：新增 ${out.importedCount}，跳过 ${out.skippedCount}，失败 ${out.failedCount}"
                        mutableState.update {
                            it.copy(
                                jargonImport =
                                    it.jargonImport.copy(
                                        importing = false,
                                        resultMessage = summary,
                                    ),
                            )
                        }
                        showFeedback(summary, isError = out.failedCount > 0)
                        loadJargonAll(resetPage = true)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                jargonImport =
                                    it.jargonImport.copy(
                                        importing = false,
                                        parseError = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 域 C：长文自动学习共享工作台

        public fun openTextLearning(kind: TextLearningTargetKind) {
            val defaultExpChat =
                mutableState.value.expression.selectedChatId
                    ?: mutableState.value.expression.chatTargets
                        .firstOrNull()
                        ?.chatId
                        .orEmpty()
            val defaultJargonSessions =
                mutableState.value.jargon.selectedSessionId
                    ?.let(::listOf)
                    ?: mutableState.value.jargon.allChatTargets
                        .firstOrNull()
                        ?.sessionId
                        ?.let(::listOf)
                    ?: emptyList()
            val isGlobalDefault =
                when (kind) {
                    TextLearningTargetKind.Expression -> defaultExpChat.isBlank()
                    TextLearningTargetKind.Jargon -> defaultJargonSessions.isEmpty()
                }
            textLearningJob?.cancel()
            textLearningJob = null
            mutableState.update { current ->
                pushSubPage(current, LearningSubPage.TextLearning).copy(
                    textLearning =
                        TextLearningUiState(
                            kind = kind,
                            isGlobal = isGlobalDefault,
                            selectedExpressionChatId = defaultExpChat,
                            selectedJargonSessionIds = defaultJargonSessions,
                        ),
                )
            }
            // 确保目标聊天列表已就绪
            viewModelScope.launch {
                if (kind == TextLearningTargetKind.Expression &&
                    mutableState.value.expression.chatTargets
                        .isEmpty()
                ) {
                    val includeLegacy = mutableState.value.expression.includeLegacy
                    val targets = (expressionRepository.loadChatTargets(includeLegacy) as? ApiResult.Success)?.value
                    if (targets != null) {
                        mutableState.update { current ->
                            current.copy(
                                expression = current.expression.copy(chatTargets = targets),
                                textLearning =
                                    if (current.textLearning.selectedExpressionChatId.isBlank() && targets.isNotEmpty()) {
                                        current.textLearning.copy(
                                            selectedExpressionChatId = targets.first().chatId,
                                            isGlobal = false,
                                        )
                                    } else {
                                        current.textLearning
                                    },
                            )
                        }
                    }
                } else if (kind == TextLearningTargetKind.Jargon &&
                    mutableState.value.jargon.allChatTargets
                        .isEmpty()
                ) {
                    val targets = (jargonRepository.loadChats(includeEmpty = true) as? ApiResult.Success)?.value
                    if (targets != null) {
                        mutableState.update { current ->
                            current.copy(
                                jargon = current.jargon.copy(allChatTargets = targets),
                                textLearning =
                                    if (current.textLearning.selectedJargonSessionIds.isEmpty() && targets.isNotEmpty()) {
                                        current.textLearning.copy(
                                            selectedJargonSessionIds = listOf(targets.first().sessionId),
                                            isGlobal = false,
                                        )
                                    } else {
                                        current.textLearning
                                    },
                            )
                        }
                    }
                }
            }
        }

        public fun updateTextLearningSource(text: String) {
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            sourceText = text,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun resetTextLearningForNewText() {
            if (mutableState.value.textLearning.running || mutableState.value.textLearning.importing) return
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            chunks = emptyList(),
                            nextChunkIndex = 0,
                            succeededChunks = 0,
                            failedChunks = emptyList(),
                            pauseRequested = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun startOrResumeTextLearning() {
            val tl = mutableState.value.textLearning
            if (tl.running || tl.preparing || tl.importing) return
            val trimmed = tl.sourceText.trim()
            if (trimmed.isEmpty()) {
                mutableState.update { it.copy(textLearning = it.textLearning.copy(errorMessage = "请先粘贴待学习的正文")) }
                return
            }
            if (trimmed.length > LearningConstants.MAX_TEXT_LEARNING_LENGTH) {
                mutableState.update {
                    it.copy(
                        textLearning =
                            it.textLearning.copy(
                                errorMessage = "正文长度超过 ${LearningConstants.MAX_TEXT_LEARNING_LENGTH} 字上限",
                            ),
                    )
                }
                return
            }
            textLearningJob?.cancel()
            textLearningJob =
                viewModelScope.launch {
                    val chunks: List<String> =
                        if (tl.chunks.isNotEmpty() && tl.nextChunkIndex < tl.chunks.size) {
                            tl.chunks
                        } else {
                            mutableState.update { it.copy(textLearning = it.textLearning.copy(preparing = true, errorMessage = null)) }
                            when (val prep = textLearningRepository.prepareChunks(trimmed)) {
                                is ApiResult.Success -> {
                                    mutableState.update { current ->
                                        current.copy(
                                            textLearning =
                                                current.textLearning.copy(
                                                    preparing = false,
                                                    chunks = prep.value,
                                                    nextChunkIndex = 0,
                                                    succeededChunks = 0,
                                                    failedChunks = emptyList(),
                                                ),
                                        )
                                    }
                                    prep.value
                                }

                                is ApiResult.Failure -> {
                                    mutableState.update {
                                        it.copy(
                                            textLearning =
                                                it.textLearning.copy(
                                                    preparing = false,
                                                    errorMessage = formatApiError(prep.error),
                                                ),
                                        )
                                    }
                                    return@launch
                                }
                            }
                        }
                    if (chunks.isEmpty()) {
                        mutableState.update { it.copy(textLearning = it.textLearning.copy(errorMessage = "未切分出有效段落")) }
                        return@launch
                    }
                    mutableState.update {
                        it.copy(textLearning = it.textLearning.copy(running = true, pauseRequested = false, errorMessage = null))
                    }
                    try {
                        while (isActive) {
                            val currentTl = mutableState.value.textLearning
                            val index = currentTl.nextChunkIndex
                            if (index >= currentTl.chunks.size) break
                            val chunkText = currentTl.chunks[index]
                            val extractResult = textLearningRepository.extractChunk(currentTl.kind, chunkText)
                            mutableState.update { stateNow ->
                                val nowTl = stateNow.textLearning
                                when (extractResult) {
                                    is ApiResult.Success -> {
                                        val merged =
                                            TextLearningRepository.mergeCandidates(
                                                kind = nowTl.kind,
                                                existing = nowTl.candidates,
                                                incoming = extractResult.value,
                                                idPrefix = "c$index",
                                            )
                                        stateNow.copy(
                                            textLearning =
                                                nowTl.copy(
                                                    nextChunkIndex = index + 1,
                                                    succeededChunks = nowTl.succeededChunks + 1,
                                                    candidates = merged,
                                                ),
                                        )
                                    }

                                    is ApiResult.Failure -> {
                                        stateNow.copy(
                                            textLearning =
                                                nowTl.copy(
                                                    nextChunkIndex = index + 1,
                                                    failedChunks =
                                                        nowTl.failedChunks +
                                                            TextLearningFailedChunk(
                                                                index = index,
                                                                chunkText = chunkText,
                                                                errorMessage = formatApiError(extractResult.error),
                                                            ),
                                                ),
                                        )
                                    }
                                }
                            }
                            if (mutableState.value.textLearning.pauseRequested) {
                                break
                            }
                        }
                    } finally {
                        mutableState.update { current ->
                            current.copy(
                                textLearning = current.textLearning.copy(running = false, pauseRequested = false),
                            )
                        }
                    }
                }
        }

        public fun requestPauseTextLearning() {
            mutableState.update { it.copy(textLearning = it.textLearning.copy(pauseRequested = true)) }
        }

        public fun retryFailedTextChunk(chunkIndex: Int) {
            val tl = mutableState.value.textLearning
            if (tl.running || tl.importing) return
            val target = tl.failedChunks.firstOrNull { it.index == chunkIndex } ?: return
            if (target.retrying) return
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            failedChunks =
                                current.textLearning.failedChunks.map { fc ->
                                    if (fc.index == chunkIndex) fc.copy(retrying = true) else fc
                                },
                        ),
                )
            }
            viewModelScope.launch {
                val extractResult = textLearningRepository.extractChunk(tl.kind, target.chunkText)
                mutableState.update { current ->
                    val nowTl = current.textLearning
                    when (extractResult) {
                        is ApiResult.Success -> {
                            val merged =
                                TextLearningRepository.mergeCandidates(
                                    kind = nowTl.kind,
                                    existing = nowTl.candidates,
                                    incoming = extractResult.value,
                                    idPrefix = "r$chunkIndex",
                                )
                            current.copy(
                                textLearning =
                                    nowTl.copy(
                                        succeededChunks = nowTl.succeededChunks + 1,
                                        failedChunks = nowTl.failedChunks.filterNot { it.index == chunkIndex },
                                        candidates = merged,
                                    ),
                            )
                        }

                        is ApiResult.Failure -> {
                            current.copy(
                                textLearning =
                                    nowTl.copy(
                                        failedChunks =
                                            nowTl.failedChunks.map { fc ->
                                                if (fc.index == chunkIndex) {
                                                    fc.copy(retrying = false, errorMessage = formatApiError(extractResult.error))
                                                } else {
                                                    fc
                                                }
                                            },
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun retryAllFailedTextChunks() {
            val tl = mutableState.value.textLearning
            if (tl.running || tl.importing || tl.failedChunks.isEmpty()) return
            val failedList = tl.failedChunks.toList()
            textLearningJob?.cancel()
            textLearningJob =
                viewModelScope.launch {
                    mutableState.update { it.copy(textLearning = it.textLearning.copy(running = true, pauseRequested = false)) }
                    try {
                        for (failed in failedList) {
                            if (!isActive || mutableState.value.textLearning.pauseRequested) break
                            val result = textLearningRepository.extractChunk(tl.kind, failed.chunkText)
                            mutableState.update { current ->
                                val nowTl = current.textLearning
                                when (result) {
                                    is ApiResult.Success -> {
                                        val merged =
                                            TextLearningRepository.mergeCandidates(
                                                kind = nowTl.kind,
                                                existing = nowTl.candidates,
                                                incoming = result.value,
                                                idPrefix = "ra${failed.index}",
                                            )
                                        current.copy(
                                            textLearning =
                                                nowTl.copy(
                                                    succeededChunks = nowTl.succeededChunks + 1,
                                                    failedChunks = nowTl.failedChunks.filterNot { it.index == failed.index },
                                                    candidates = merged,
                                                ),
                                        )
                                    }

                                    is ApiResult.Failure -> {
                                        current.copy(
                                            textLearning =
                                                nowTl.copy(
                                                    failedChunks =
                                                        nowTl.failedChunks.map { fc ->
                                                            if (fc.index == failed.index) {
                                                                fc.copy(errorMessage = formatApiError(result.error))
                                                            } else {
                                                                fc
                                                            }
                                                        },
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    } finally {
                        mutableState.update {
                            it.copy(textLearning = it.textLearning.copy(running = false, pauseRequested = false))
                        }
                    }
                }
        }

        public fun toggleTextLearningCandidate(id: String) {
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            candidates =
                                current.textLearning.candidates.map { item ->
                                    if (item.id == id) item.copy(selected = !item.selected) else item
                                },
                        ),
                )
            }
        }

        public fun toggleAllTextLearningCandidates(selectAll: Boolean) {
            val scope = mutableState.value.textLearning.currentScopeKey
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            candidates =
                                current.textLearning.candidates.map { item ->
                                    if (scope in item.importedScopeKeys) item else item.copy(selected = selectAll)
                                },
                        ),
                )
            }
        }

        public fun updateTextLearningCandidate(
            id: String,
            title: String,
            description: String,
            evidence: String,
        ) {
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            candidates =
                                current.textLearning.candidates.map { item ->
                                    if (item.id == id) {
                                        item.copy(title = title, description = description, evidence = evidence)
                                    } else {
                                        item
                                    }
                                },
                        ),
                )
            }
        }

        public fun updateTextLearningImportTarget(
            isGlobal: Boolean = mutableState.value.textLearning.isGlobal,
            expressionChatId: String = mutableState.value.textLearning.selectedExpressionChatId,
            jargonSessionIds: List<String> = mutableState.value.textLearning.selectedJargonSessionIds,
        ) {
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            isGlobal = isGlobal,
                            selectedExpressionChatId = expressionChatId,
                            selectedJargonSessionIds = jargonSessionIds,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun importSelectedTextLearningCandidates() {
            val tl = mutableState.value.textLearning
            if (tl.importing || tl.running) return
            val toImport = tl.selectedImportableCandidates
            if (toImport.isEmpty()) return
            val scopeKey = tl.currentScopeKey
            when (tl.kind) {
                TextLearningTargetKind.Expression -> {
                    if (!tl.isGlobal && tl.selectedExpressionChatId.isBlank()) {
                        mutableState.update { it.copy(textLearning = it.textLearning.copy(errorMessage = "请选择导入目标聊天或开启全局")) }
                        return
                    }
                }

                TextLearningTargetKind.Jargon -> {
                    if (!tl.isGlobal && tl.selectedJargonSessionIds.isEmpty()) {
                        mutableState.update { it.copy(textLearning = it.textLearning.copy(errorMessage = "请至少选择一个导入目标聊天或开启全局")) }
                        return
                    }
                }
            }
            mutableState.update { it.copy(textLearning = it.textLearning.copy(importing = true, errorMessage = null)) }
            viewModelScope.launch {
                val importedIds = toImport.map { it.id }.toSet()
                when (tl.kind) {
                    TextLearningTargetKind.Expression -> {
                        val drafts =
                            toImport.map { item ->
                                ExpressionImportDraft(
                                    situation = item.title,
                                    style = item.description,
                                    contentList = listOfNotNull(item.evidence.takeIf(String::isNotBlank)),
                                    count = 1,
                                    checked = true,
                                    modifiedBy = "USER",
                                )
                            }
                        when (
                            val result =
                                expressionRepository.importExpressions(
                                    chatId = tl.selectedExpressionChatId,
                                    isGlobal = tl.isGlobal,
                                    items = drafts,
                                )
                        ) {
                            is ApiResult.Success -> {
                                val out = result.value
                                val summary =
                                    "表达导入完成：新增 ${out.importedCount}，跳过 ${out.skippedCount}，失败 ${out.failedCount}"
                                markCandidatesImported(importedIds, scopeKey, summary, out.failedCount > 0)
                                loadExpressionAll(resetPage = true)
                            }

                            is ApiResult.Failure -> {
                                mutableState.update {
                                    it.copy(
                                        textLearning =
                                            it.textLearning.copy(
                                                importing = false,
                                                errorMessage = formatApiError(result.error),
                                            ),
                                    )
                                }
                            }
                        }
                    }

                    TextLearningTargetKind.Jargon -> {
                        val drafts =
                            toImport.map { item ->
                                JargonImportDraft(
                                    content = item.title,
                                    meaning = item.description,
                                    count = 1,
                                    isJargon = true,
                                    isComplete = true,
                                    isGlobal = tl.isGlobal,
                                    createdBy = "MANUAL",
                                )
                            }
                        when (
                            val result =
                                jargonRepository.importJargons(
                                    targetSessionIds = tl.selectedJargonSessionIds,
                                    isGlobal = tl.isGlobal,
                                    items = drafts,
                                    conflictMode = JargonConflictMode.Skip,
                                )
                        ) {
                            is ApiResult.Success -> {
                                val out = result.value
                                val summary =
                                    "黑话导入完成：新增 ${out.importedCount}，跳过 ${out.skippedCount}，失败 ${out.failedCount}"
                                markCandidatesImported(importedIds, scopeKey, summary, out.failedCount > 0)
                                loadJargonAll(resetPage = true)
                            }

                            is ApiResult.Failure -> {
                                mutableState.update {
                                    it.copy(
                                        textLearning =
                                            it.textLearning.copy(
                                                importing = false,
                                                errorMessage = formatApiError(result.error),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        private fun markCandidatesImported(
            importedIds: Set<String>,
            scopeKey: String,
            summary: String,
            hasFailure: Boolean,
        ) {
            mutableState.update { current ->
                current.copy(
                    textLearning =
                        current.textLearning.copy(
                            importing = false,
                            lastImportMessage = summary,
                            candidates =
                                current.textLearning.candidates.map { item ->
                                    if (item.id in importedIds) {
                                        item.copy(
                                            selected = false,
                                            importedScopeKeys = item.importedScopeKeys + scopeKey,
                                        )
                                    } else {
                                        item
                                    }
                                },
                        ),
                )
            }
            showFeedback(summary, isError = hasFailure)
        }

        // ---------------------------------------------------------------- 域 D：表情包库

        public fun updateEmojiViewLayout(layout: EmojiViewLayout) {
            val current = mutableState.value.emoji
            if (current.viewLayout == layout) return
            mutableState.update { stateNow ->
                stateNow.copy(emoji = stateNow.emoji.copy(viewLayout = layout))
            }
        }

        public fun updateEmojiAutoPlayAnimated(enabled: Boolean) {
            mutableState.update { stateNow ->
                stateNow.copy(emoji = stateNow.emoji.copy(autoPlayAnimated = enabled))
            }
        }

        public fun updateEmojiFormatFilter(format: String?) {
            mutableState.update { current ->
                current.copy(
                    emoji =
                        current.emoji.copy(
                            formatFilter = format,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            loadEmojiList(page = 1, silent = false)
        }

        public fun updateEmojiSortBy(sortBy: EmojiSortBy) {
            mutableState.update { current ->
                current.copy(emoji = current.emoji.copy(sortBy = sortBy))
            }
            persistConfig { it.copy(emojiSortBy = sortBy.wireValue) }
            loadEmojiList(page = 1, silent = false)
        }

        public fun updateEmojiSortOrder(sortOrder: EmojiSortOrder) {
            mutableState.update { current ->
                current.copy(emoji = current.emoji.copy(sortOrder = sortOrder))
            }
            persistConfig { it.copy(emojiSortOrder = sortOrder.wireValue) }
            loadEmojiList(page = 1, silent = false)
        }

        public fun updateEmojiPageSize(pageSize: Int) {
            val cols = mutableState.value.emoji.columns
            val alignedSize = normalizeEmojiPageSize(pageSize, cols, LearningConstants.MAX_EMOJI_PAGE_SIZE)
            mutableState.update { current ->
                current.copy(emoji = current.emoji.copy(pageSize = alignedSize))
            }
            persistConfig { it.copy(emojiPageSize = alignedSize) }
            loadEmojiList(page = 1, silent = false)
        }

        public fun resetEmojiFilters() {
            val cols = mutableState.value.emoji.columns
            val defaultSize = normalizeEmojiPageSize(36, cols, LearningConstants.MAX_EMOJI_PAGE_SIZE)
            mutableState.update { current ->
                current.copy(
                    emoji =
                        current.emoji.copy(
                            statusFilter = EmojiStatusFilter.Adopted,
                            formatFilter = null,
                            sortBy = EmojiSortBy.RegisterTime,
                            sortOrder = EmojiSortOrder.Desc,
                            pageSize = defaultSize,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            persistConfig {
                it.copy(
                    emojiStatusFilter = EmojiStatusFilter.Adopted.storageKey,
                    emojiSortBy = EmojiSortBy.RegisterTime.wireValue,
                    emojiSortOrder = EmojiSortOrder.Desc.wireValue,
                    emojiPageSize = defaultSize,
                )
            }
            loadEmojiList(page = 1, silent = false)
        }

        public fun openEmojiGalleryViewer(index: Int) {
            val items = mutableState.value.emoji.items
            if (items.isEmpty()) return
            mutableState.update { stateNow ->
                stateNow.copy(emoji = stateNow.emoji.copy(galleryViewerIndex = index.coerceIn(0, items.lastIndex)))
            }
        }

        public fun setEmojiGalleryViewerIndex(index: Int) {
            val items = mutableState.value.emoji.items
            if (items.isEmpty()) return
            mutableState.update { stateNow ->
                stateNow.copy(emoji = stateNow.emoji.copy(galleryViewerIndex = index.coerceIn(0, items.lastIndex)))
            }
        }

        public fun closeEmojiGalleryViewer() {
            mutableState.update { stateNow ->
                stateNow.copy(emoji = stateNow.emoji.copy(galleryViewerIndex = null))
            }
        }

        public fun registerEmojiById(emojiId: Long) {
            viewModelScope.launch {
                when (val result = emojiRepository.registerEmoji(emojiId)) {
                    is ApiResult.Success -> {
                        showFeedback("表情包已注册（据为己用）")
                        loadEmojiAll(resetPage = false, silent = true)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun banEmojiById(emojiId: Long) {
            viewModelScope.launch {
                when (val result = emojiRepository.banEmoji(emojiId)) {
                    is ApiResult.Success -> {
                        showFeedback("表情包已封禁")
                        loadEmojiAll(resetPage = false, silent = true)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        public fun updateEmojiGridColumns(columns: Int) {
            val safeCols = columns.coerceIn(1, 8)
            val current = mutableState.value.emoji
            if (current.columns == safeCols) return
            val targetBase =
                when {
                    safeCols >= 4 -> 48
                    safeCols == 3 -> 36
                    else -> 30
                }
            val alignedSize =
                normalizeEmojiPageSize(
                    requestedSize = maxOf(current.pageSize, targetBase),
                    columns = safeCols,
                    maxPageSize = LearningConstants.MAX_EMOJI_PAGE_SIZE,
                )
            mutableState.update { stateNow ->
                stateNow.copy(
                    emoji =
                        stateNow.emoji.copy(
                            columns = safeCols,
                            pageSize = alignedSize,
                        ),
                )
            }
            if (alignedSize != current.pageSize && LearningSection.Emoji in loadedSections) {
                loadEmojiList(page = 1, silent = false)
            }
        }

        public fun setEmojiPollingActive(active: Boolean) {
            if (!active) {
                emojiPollingJob?.cancel()
                emojiPollingJob = null
                return
            }
            if (emojiPollingJob?.isActive == true) return
            emojiPollingJob =
                viewModelScope.launch {
                    while (isActive) {
                        delay(LearningConstants.EMOJI_POLL_INTERVAL_MILLIS)
                        val cur = mutableState.value
                        if (cur.subPage == LearningSubPage.EmojiGallery &&
                            cur.emoji.galleryViewerIndex == null &&
                            !cur.emoji.selectionMode &&
                            !cur.emojiDetail.sheetOpen &&
                            sessionController.activeSession.value != null
                        ) {
                            loadEmojiAll(resetPage = false, silent = true)
                        }
                    }
                }
        }

        public fun loadEmojiAll(
            resetPage: Boolean = false,
            silent: Boolean = false,
        ) {
            val targetPage = if (resetPage) 1 else mutableState.value.emoji.page
            viewModelScope.launch {
                val statsResult = emojiRepository.loadStats()
                if (statsResult is ApiResult.Success) {
                    mutableState.update { current ->
                        current.copy(emoji = current.emoji.copy(stats = statsResult.value))
                    }
                }
            }
            loadEmojiList(page = targetPage, silent = silent)
        }

        public fun loadEmojiList(
            page: Int = mutableState.value.emoji.page,
            silent: Boolean = false,
        ) {
            val gen = emojiListGen.incrementAndGet()
            val emo = mutableState.value.emoji
            val alignedPageSize = normalizeEmojiPageSize(emo.pageSize, emo.columns, LearningConstants.MAX_EMOJI_PAGE_SIZE)
            if (!silent) {
                mutableState.update {
                    it.copy(
                        emoji =
                            it.emoji.copy(
                                loading = true,
                                errorMessage = null,
                                page = page.coerceAtLeast(1),
                                pageSize = alignedPageSize,
                            ),
                    )
                }
            }
            viewModelScope.launch {
                val result =
                    emojiRepository.loadList(
                        page = page.coerceAtLeast(1),
                        pageSize = alignedPageSize,
                        search = emo.searchQuery,
                        status = emo.statusFilter,
                        format = emo.formatFilter,
                        sortBy = emo.sortBy,
                        sortOrder = emo.sortOrder,
                    )
                if (gen != emojiListGen.get()) return@launch
                when (result) {
                    is ApiResult.Success -> {
                        val data = result.value
                        val totalPages = ((data.total + data.pageSize - 1L) / data.pageSize.toLong()).toInt().coerceAtLeast(1)
                        if (data.items.isEmpty() && page > totalPages && data.total > 0L) {
                            loadEmojiList(page = totalPages, silent = silent)
                            return@launch
                        }
                        mutableState.update { current ->
                            current.copy(
                                emoji =
                                    current.emoji.copy(
                                        loading = false,
                                        errorMessage = null,
                                        items = data.items,
                                        total = data.total,
                                        page = data.page,
                                        pageSize = data.pageSize,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        if (!silent) {
                            mutableState.update { current ->
                                current.copy(
                                    emoji =
                                        current.emoji.copy(
                                            loading = false,
                                            errorMessage = formatApiError(result.error),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }

        public fun updateEmojiSearch(query: String) {
            mutableState.update { it.copy(emoji = it.emoji.copy(searchQuery = query)) }
            emojiSearchJob?.cancel()
            emojiSearchJob =
                viewModelScope.launch {
                    delay(LearningConstants.SEARCH_DEBOUNCE_MILLIS)
                    loadEmojiList(page = 1, silent = false)
                }
        }

        public fun selectEmojiStatus(status: EmojiStatusFilter) {
            mutableState.update {
                it.copy(
                    emoji =
                        it.emoji.copy(
                            statusFilter = status,
                            selectedIds = emptySet(),
                            selectionMode = false,
                        ),
                )
            }
            persistConfig { it.copy(emojiStatusFilter = status.storageKey) }
            loadEmojiList(page = 1, silent = false)
        }

        public fun updateEmojiFilterOptions(
            sortBy: EmojiSortBy,
            sortOrder: EmojiSortOrder,
            formatFilter: String?,
            pageSize: Int,
            statusFilter: EmojiStatusFilter = mutableState.value.emoji.statusFilter,
        ) {
            val cols = mutableState.value.emoji.columns
            val alignedSize = normalizeEmojiPageSize(pageSize, cols, LearningConstants.MAX_EMOJI_PAGE_SIZE)
            val statusChanged = statusFilter != mutableState.value.emoji.statusFilter
            mutableState.update { current ->
                current.copy(
                    emoji =
                        current.emoji.copy(
                            statusFilter = statusFilter,
                            sortBy = sortBy,
                            sortOrder = sortOrder,
                            formatFilter = formatFilter,
                            pageSize = alignedSize,
                            selectedIds = if (statusChanged) emptySet() else current.emoji.selectedIds,
                            selectionMode = if (statusChanged) false else current.emoji.selectionMode,
                        ),
                )
            }
            persistConfig {
                it.copy(
                    emojiStatusFilter = statusFilter.storageKey,
                    emojiSortBy = sortBy.wireValue,
                    emojiSortOrder = sortOrder.wireValue,
                    emojiPageSize = alignedSize,
                )
            }
            loadEmojiList(page = 1, silent = false)
        }

        public fun toggleEmojiSelection(id: Long) {
            mutableState.update { current ->
                val next =
                    if (id in current.emoji.selectedIds) {
                        current.emoji.selectedIds - id
                    } else {
                        current.emoji.selectedIds + id
                    }
                current.copy(
                    emoji =
                        current.emoji.copy(
                            selectedIds = next,
                            selectionMode = next.isNotEmpty(),
                        ),
                )
            }
        }

        public fun selectAllEmojisOnPage() {
            mutableState.update { current ->
                val pageIds =
                    current.emoji.items
                        .map(EmojiItem::id)
                        .toSet()
                current.copy(
                    emoji =
                        current.emoji.copy(
                            selectedIds = current.emoji.selectedIds + pageIds,
                            selectionMode = pageIds.isNotEmpty() || current.emoji.selectedIds.isNotEmpty(),
                        ),
                )
            }
        }

        public fun clearEmojiSelection() {
            mutableState.update { it.copy(emoji = it.emoji.copy(selectedIds = emptySet(), selectionMode = false)) }
        }

        public fun batchRegisterSelectedEmojis() {
            val ids =
                mutableState.value.emoji.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(emoji = it.emoji.copy(busyAction = true)) }
            viewModelScope.launch {
                var ok = 0
                var failed = 0
                for (id in ids) {
                    when (emojiRepository.registerEmoji(id)) {
                        is ApiResult.Success -> ok++
                        is ApiResult.Failure -> failed++
                    }
                }
                mutableState.update {
                    it.copy(emoji = it.emoji.copy(busyAction = false, selectedIds = emptySet(), selectionMode = false))
                }
                showFeedback(
                    if (failed > 0) "批量注册完成：成功 $ok，失败 $failed" else "已注册 $ok 个表情包",
                    isError = failed > 0,
                )
                loadEmojiAll(resetPage = false, silent = false)
            }
        }

        public fun batchBanSelectedEmojis() {
            val ids =
                mutableState.value.emoji.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(emoji = it.emoji.copy(busyAction = true)) }
            viewModelScope.launch {
                var ok = 0
                var failed = 0
                for (id in ids) {
                    when (emojiRepository.banEmoji(id)) {
                        is ApiResult.Success -> ok++
                        is ApiResult.Failure -> failed++
                    }
                }
                mutableState.update {
                    it.copy(emoji = it.emoji.copy(busyAction = false, selectedIds = emptySet(), selectionMode = false))
                }
                showFeedback(
                    if (failed > 0) "批量封禁完成：成功 $ok，失败 $failed" else "已封禁 $ok 个表情包",
                    isError = failed > 0,
                )
                loadEmojiAll(resetPage = false, silent = false)
            }
        }

        public fun batchDeleteSelectedEmojis() {
            val ids =
                mutableState.value.emoji.selectedIds
                    .toList()
            if (ids.isEmpty()) return
            mutableState.update { it.copy(emoji = it.emoji.copy(busyAction = true)) }
            viewModelScope.launch {
                when (val result = emojiRepository.batchDeleteEmoji(ids)) {
                    is ApiResult.Success -> {
                        val out = result.value
                        mutableState.update {
                            it.copy(emoji = it.emoji.copy(busyAction = false, selectedIds = emptySet(), selectionMode = false))
                        }
                        showFeedback(
                            if (out.failedCount > 0L) {
                                "已删除 ${out.deletedCount} 个，失败 ${out.failedCount} 个"
                            } else {
                                "已删除 ${out.deletedCount} 个表情包"
                            },
                            isError = out.failedCount > 0L,
                        )
                        loadEmojiAll(resetPage = false, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { it.copy(emoji = it.emoji.copy(busyAction = false)) }
                        showFeedback(formatApiError(result.error), isError = true)
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 表情包：详情、编辑与灯箱

        public fun openEmojiDetail(item: EmojiItem) {
            val initialEmotions =
                item.emotions.ifEmpty {
                    listOfNotNull(item.description.trim().takeIf(String::isNotEmpty))
                }
            val initialStatus =
                if (item.status == EmojiItemStatus.Unrecognized) EmojiItemStatus.Known else item.status
            mutableState.update { current ->
                current.copy(
                    emoji = current.emoji.copy(galleryViewerIndex = null),
                    emojiDetail =
                        EmojiDetailUiState(
                            sheetOpen = true,
                            emojiId = item.id,
                            loading = true,
                            item = item,
                            emotionsDraft = initialEmotions,
                            statusDraft = initialStatus,
                            dirty = false,
                        ),
                )
            }
            viewModelScope.launch {
                when (val result = emojiRepository.loadDetail(item.id)) {
                    is ApiResult.Success -> {
                        val detail = result.value ?: item
                        val detailEmotions =
                            detail.emotions.ifEmpty {
                                listOfNotNull(detail.description.trim().takeIf(String::isNotEmpty))
                            }
                        val detailStatus =
                            if (detail.status == EmojiItemStatus.Unrecognized) EmojiItemStatus.Known else detail.status
                        mutableState.update { current ->
                            if (current.emojiDetail.emojiId != item.id) return@update current
                            current.copy(
                                emojiDetail =
                                    current.emojiDetail.copy(
                                        loading = false,
                                        item = detail,
                                        emotionsDraft = detailEmotions,
                                        statusDraft = detailStatus,
                                        dirty = false,
                                        errorMessage = null,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiDetail =
                                    it.emojiDetail.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun closeEmojiDetail() {
            mutableState.update { current ->
                current.copy(
                    emojiDetail =
                        current.emojiDetail.copy(
                            sheetOpen = false,
                            lightboxOpen = false,
                            dirty = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun updateEmojiDetailDraft(
            emotions: List<String> = mutableState.value.emojiDetail.emotionsDraft,
            status: EmojiItemStatus = mutableState.value.emojiDetail.statusDraft,
        ) {
            mutableState.update { current ->
                val cleanedEmotions = if (status == EmojiItemStatus.Unknown) emptyList() else emotions
                current.copy(
                    emojiDetail =
                        current.emojiDetail.copy(
                            emotionsDraft = cleanedEmotions,
                            statusDraft = status,
                            dirty = true,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun setEmojiLightboxOpen(open: Boolean) {
            mutableState.update { it.copy(emojiDetail = it.emojiDetail.copy(lightboxOpen = open)) }
        }

        public fun saveEmojiDetail() {
            val detail = mutableState.value.emojiDetail
            if (detail.saving || detail.emojiId <= 0L) return
            val targetStatus = detail.statusDraft
            val targetEmotions = if (targetStatus == EmojiItemStatus.Unknown) emptyList() else detail.emotionsDraft
            val isRegistered = targetStatus == EmojiItemStatus.Adopted
            val isBanned = targetStatus == EmojiItemStatus.Discarded
            mutableState.update { it.copy(emojiDetail = it.emojiDetail.copy(saving = true, errorMessage = null)) }
            viewModelScope.launch {
                when (
                    val result =
                        emojiRepository.updateEmoji(
                            emojiId = detail.emojiId,
                            emotions = targetEmotions,
                            isRegistered = isRegistered,
                            isBanned = isBanned,
                        )
                ) {
                    is ApiResult.Success -> {
                        val updated = result.value
                        val updatedEmotions =
                            updated?.emotions?.ifEmpty {
                                listOfNotNull(updated.description.trim().takeIf(String::isNotEmpty))
                            } ?: targetEmotions
                        mutableState.update { current ->
                            current.copy(
                                emojiDetail =
                                    current.emojiDetail.copy(
                                        sheetOpen = false,
                                        saving = false,
                                        dirty = false,
                                        item = updated ?: current.emojiDetail.item,
                                        emotionsDraft = updatedEmotions,
                                        statusDraft = updated?.status ?: targetStatus,
                                    ),
                            )
                        }
                        showFeedback("表情包信息已保存")
                        loadEmojiAll(resetPage = false, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiDetail =
                                    it.emojiDetail.copy(
                                        saving = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun registerDetailEmoji() {
            val id = mutableState.value.emojiDetail.emojiId
            if (id <= 0L) return
            mutableState.update { it.copy(emojiDetail = it.emojiDetail.copy(saving = true)) }
            viewModelScope.launch {
                when (val result = emojiRepository.registerEmoji(id)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                emojiDetail =
                                    current.emojiDetail.copy(
                                        saving = false,
                                        item = result.value ?: current.emojiDetail.item,
                                    ),
                            )
                        }
                        showFeedback("表情包已注册")
                        loadEmojiAll(resetPage = false, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(emojiDetail = it.emojiDetail.copy(saving = false, errorMessage = formatApiError(result.error)))
                        }
                    }
                }
            }
        }

        public fun banDetailEmoji() {
            val id = mutableState.value.emojiDetail.emojiId
            if (id <= 0L) return
            mutableState.update { it.copy(emojiDetail = it.emojiDetail.copy(saving = true)) }
            viewModelScope.launch {
                when (val result = emojiRepository.banEmoji(id)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                emojiDetail =
                                    current.emojiDetail.copy(
                                        saving = false,
                                        item = result.value ?: current.emojiDetail.item,
                                    ),
                            )
                        }
                        showFeedback("表情包已封禁")
                        loadEmojiAll(resetPage = false, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(emojiDetail = it.emojiDetail.copy(saving = false, errorMessage = formatApiError(result.error)))
                        }
                    }
                }
            }
        }

        public fun deleteDetailEmoji() {
            val id = mutableState.value.emojiDetail.emojiId
            if (id <= 0L) return
            mutableState.update { it.copy(emojiDetail = it.emojiDetail.copy(saving = true)) }
            viewModelScope.launch {
                when (val result = emojiRepository.deleteEmoji(id)) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            val nextState =
                                if (current.subPage == LearningSubPage.EmojiDetail) {
                                    popSubPage(current)
                                } else {
                                    current
                                }
                            nextState.copy(
                                emojiDetail =
                                    nextState.emojiDetail.copy(
                                        sheetOpen = false,
                                        lightboxOpen = false,
                                        saving = false,
                                        dirty = false,
                                    ),
                            )
                        }
                        showFeedback(result.value.ifBlank { "表情包已删除" })
                        loadEmojiAll(resetPage = false, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(emojiDetail = it.emojiDetail.copy(saving = false, errorMessage = formatApiError(result.error)))
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- 表情包：上传与缩略图缓存维护

        public fun openEmojiUpload() {
            mutableState.update {
                pushSubPage(it, LearningSubPage.EmojiUpload).copy(emojiUpload = EmojiUploadUiState())
            }
        }

        public fun addEmojiUploadFiles(files: List<EmojiUploadDraftFile>) {
            mutableState.update { current ->
                val merged = (current.emojiUpload.files + files).take(LearningConstants.MAX_EMOJI_UPLOAD_COUNT)
                current.copy(
                    emojiUpload =
                        current.emojiUpload.copy(
                            files = merged,
                            outcome = null,
                            errorMessage = null,
                        ),
                )
            }
        }

        public fun removeEmojiUploadFile(localId: String) {
            mutableState.update { current ->
                current.copy(
                    emojiUpload =
                        current.emojiUpload.copy(
                            files = current.emojiUpload.files.filterNot { it.localId == localId },
                        ),
                )
            }
        }

        public fun updateEmojiUploadMeta(
            description: String = mutableState.value.emojiUpload.description,
            emotions: List<String> = mutableState.value.emojiUpload.emotions,
        ) {
            mutableState.update { current ->
                current.copy(
                    emojiUpload =
                        current.emojiUpload.copy(
                            description = description,
                            emotions = emotions,
                        ),
                )
            }
        }

        public fun executeEmojiUpload() {
            val upload = mutableState.value.emojiUpload
            if (upload.uploading || upload.files.isEmpty()) return
            mutableState.update {
                it.copy(
                    emojiUpload =
                        it.emojiUpload.copy(
                            uploading = true,
                            progressFraction = 0f,
                            outcome = null,
                            errorMessage = null,
                        ),
                )
            }
            viewModelScope.launch {
                val onProgress: (Long, Long) -> Unit = { transferred, total ->
                    val frac = if (total > 0L) (transferred.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    mutableState.update { current ->
                        current.copy(emojiUpload = current.emojiUpload.copy(progressFraction = frac))
                    }
                }
                val result =
                    if (upload.files.size == 1) {
                        emojiRepository.uploadSingle(
                            file = upload.files.first(),
                            description = upload.description,
                            emotions = upload.emotions,
                            onProgress = onProgress,
                        )
                    } else {
                        emojiRepository.uploadBatch(
                            files = upload.files,
                            emotions = upload.emotions,
                            onProgress = onProgress,
                        )
                    }
                when (result) {
                    is ApiResult.Success -> {
                        val out = result.value
                        mutableState.update { current ->
                            current.copy(
                                emojiUpload =
                                    current.emojiUpload.copy(
                                        uploading = false,
                                        progressFraction = 1f,
                                        files = if (out.failed == 0L) emptyList() else current.emojiUpload.files,
                                        outcome = out,
                                    ),
                            )
                        }
                        showFeedback(
                            if (out.failed > 0L) {
                                "上传完成：成功 ${out.uploaded}，失败 ${out.failed}"
                            } else {
                                "已上传 ${out.uploaded} 个表情包"
                            },
                            isError = out.failed > 0L,
                        )
                        loadEmojiAll(resetPage = true, silent = false)
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiUpload =
                                    it.emojiUpload.copy(
                                        uploading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun openEmojiCacheMaintenance() {
            mutableState.update {
                pushSubPage(it, LearningSubPage.EmojiCacheMaintenance)
            }
            loadEmojiCacheStats()
        }

        public fun loadEmojiCacheStats() {
            mutableState.update { it.copy(emojiCache = it.emojiCache.copy(loading = true, errorMessage = null)) }
            viewModelScope.launch {
                when (val result = emojiRepository.loadThumbnailCacheStats()) {
                    is ApiResult.Success -> {
                        mutableState.update { current ->
                            current.copy(
                                emojiCache =
                                    current.emojiCache.copy(
                                        loading = false,
                                        stats = result.value,
                                        errorMessage = null,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiCache =
                                    it.emojiCache.copy(
                                        loading = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updatePreheatLimitInput(raw: String) {
            val digits = raw.filter(Char::isDigit).take(4)
            mutableState.update { it.copy(emojiCache = it.emojiCache.copy(preheatLimitInput = digits)) }
        }

        public fun cleanupThumbnailCache() {
            if (mutableState.value.emojiCache.operating) return
            mutableState.update { it.copy(emojiCache = it.emojiCache.copy(operating = true, errorMessage = null)) }
            viewModelScope.launch {
                when (val result = emojiRepository.cleanupThumbnailCache()) {
                    is ApiResult.Success -> {
                        val out = result.value
                        val msg = "已清理 ${out.cleanedCount} 个孤立缓存，保留 ${out.keptCount} 个"
                        mutableState.update {
                            it.copy(emojiCache = it.emojiCache.copy(operating = false, lastOperationMessage = msg))
                        }
                        showFeedback(msg)
                        loadEmojiCacheStats()
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiCache =
                                    it.emojiCache.copy(
                                        operating = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun preheatThumbnailCache() {
            if (mutableState.value.emojiCache.operating) return
            val limit =
                mutableState.value.emojiCache.preheatLimitInput
                    .toIntOrNull()
                    ?.coerceIn(1, LearningConstants.MAX_PREHEAT_LIMIT)
                    ?: LearningConstants.DEFAULT_PREHEAT_LIMIT
            mutableState.update {
                it.copy(
                    emojiCache =
                        it.emojiCache.copy(
                            operating = true,
                            preheatLimitInput = limit.toString(),
                            errorMessage = null,
                        ),
                )
            }
            viewModelScope.launch {
                when (val result = emojiRepository.preheatThumbnailCache(limit)) {
                    is ApiResult.Success -> {
                        val out = result.value
                        val msg =
                            "预热完成：新生成 ${out.generatedCount}，跳过 ${out.skippedCount}，失败 ${out.failedCount}"
                        mutableState.update {
                            it.copy(emojiCache = it.emojiCache.copy(operating = false, lastOperationMessage = msg))
                        }
                        showFeedback(msg, isError = out.failedCount > 0L)
                        loadEmojiCacheStats()
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiCache =
                                    it.emojiCache.copy(
                                        operating = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun clearThumbnailCache() {
            if (mutableState.value.emojiCache.operating) return
            mutableState.update { it.copy(emojiCache = it.emojiCache.copy(operating = true, errorMessage = null)) }
            viewModelScope.launch {
                when (val result = emojiRepository.clearThumbnailCache()) {
                    is ApiResult.Success -> {
                        val msg = "已清空 ${result.value.cleanedCount} 个缩略图缓存文件"
                        mutableState.update {
                            it.copy(emojiCache = it.emojiCache.copy(operating = false, lastOperationMessage = msg))
                        }
                        showFeedback(msg)
                        loadEmojiCacheStats()
                    }

                    is ApiResult.Failure -> {
                        mutableState.update {
                            it.copy(
                                emojiCache =
                                    it.emojiCache.copy(
                                        operating = false,
                                        errorMessage = formatApiError(result.error),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        private fun formatApiError(error: ApiError): String =
            when (error) {
                is ApiError.Business -> error.message?.takeIf(String::isNotBlank) ?: "服务端业务执行失败"
                is ApiError.Http -> error.message?.takeIf(String::isNotBlank) ?: "服务端返回 HTTP ${error.status}"
                is ApiError.Validation -> error.message?.takeIf(String::isNotBlank) ?: "请求参数校验未通过"
                is ApiError.RateLimited -> "请求过于频繁，请稍后重试"
                is ApiError.Unauthorized -> "会话已失效，请重新登录"
                is ApiError.Network -> "网络连接异常，请检查实例状态"
                is ApiError.Contract -> error.reason.ifBlank { "服务端返回格式与契约不符" }
            }
    }
