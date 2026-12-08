package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractPrettyJson
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.PersonBatchDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.PersonInfoDto
import io.github.chinokou.maipanel.core.contract.corpus.PersonUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryPersonsApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryProfileItemDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileAliasesWriteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileEvidenceCorrectRequestDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileOverrideRequestDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileQueryResponseDto
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import javax.inject.Inject
import javax.inject.Singleton

/** 人物画像维护（10 端点）与基础人物档案管理（`CorpusApi` 人物组 6 端点）仓储。 */
@Singleton
public class MemoryProfilesRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("人物画像仓库要求当前存在活跃的 BackendSession")

        private val personsApi: MemoryPersonsApi
            get() = activeSession().api(MemoryPersonsApi::class)

        private val corpusApi: CorpusApi
            get() = activeSession().api(CorpusApi::class)
        // ------------------------------------------------------------------ 长期记忆人物画像

        public suspend fun profiles(limit: Int? = null): ApiResult<List<MemoryProfileSummary>> =
            personsApi.profiles(limit = limit).map { dto -> dto.items.map(MemoryProfileItemDto::toDomain) }

        public suspend fun searchProfiles(
            personId: String? = null,
            personKeyword: String? = null,
            platform: String? = null,
            userId: String? = null,
            limit: Int? = null,
        ): ApiResult<List<MemoryProfileSummary>> =
            personsApi
                .searchProfiles(
                    personId = personId?.trim()?.takeIf { it.isNotEmpty() },
                    personKeyword = personKeyword?.trim()?.takeIf { it.isNotEmpty() },
                    platform = platform?.trim()?.takeIf { it.isNotEmpty() },
                    userId = userId?.trim()?.takeIf { it.isNotEmpty() },
                    limit = limit,
                ).map { dto -> dto.items.map(MemoryProfileItemDto::toDomain) }

        public suspend fun queryProfile(
            personId: String? = null,
            personKeyword: String? = null,
            platform: String? = null,
            userId: String? = null,
            limit: Int? = null,
            forceRefresh: Boolean? = null,
        ): ApiResult<MemoryProfileDetail> =
            personsApi
                .queryProfile(
                    personId = personId?.trim()?.takeIf { it.isNotEmpty() },
                    personKeyword = personKeyword?.trim()?.takeIf { it.isNotEmpty() },
                    platform = platform?.trim()?.takeIf { it.isNotEmpty() },
                    userId = userId?.trim()?.takeIf { it.isNotEmpty() },
                    limit = limit,
                    forceRefresh = forceRefresh,
                ).map { dto ->
                    val rawText = ContractPrettyJson.encodeToString(ProfileQueryResponseDto.serializer(), dto)
                    MemoryProfileDetail(
                        personId = dto.personId,
                        personName = dto.personName,
                        profileVersion = dto.profileVersion,
                        profileText = dto.profileText,
                        autoProfileText = dto.autoProfileText,
                        hasManualOverride = dto.hasManualOverride,
                        manualOverrideText = dto.manualOverrideText,
                        overrideUpdatedBy = dto.overrideUpdatedBy,
                        overrideUpdatedAtMillis = dto.overrideUpdatedAt.toEpochMillisOrNull(),
                        profileSource = dto.profileSource,
                        aliases = dto.aliases,
                        evidenceIds = dto.evidenceIds,
                        factClaimIds = dto.factClaimIds,
                        fromCache = dto.fromCache,
                        evidenceUnchanged = dto.evidenceUnchanged,
                        updatedAtMillis = dto.updatedAt.toEpochMillisOrNull(),
                        expiresAtMillis = dto.expiresAt.toEpochMillisOrNull(),
                        sourceNote = dto.sourceNote,
                        uncertainFactCount = dto.uncertainFactCount,
                        uncertainCandidates =
                            dto.uncertainCandidates.map { candidate ->
                                MemoryProfileUncertainCandidate(
                                    claimId = candidate.claimId,
                                    text = candidate.text,
                                )
                            },
                        rawDocument = parseStructuredJsonDocument(rawText),
                    )
                }

        public suspend fun overrideProfile(
            personId: String,
            overrideText: String,
        ): ApiResult<String> =
            personsApi
                .overrideProfile(
                    ProfileOverrideRequestDto(
                        personId = personId,
                        overrideText = overrideText,
                        updatedBy = "maipanel",
                        source = "maipanel",
                    ),
                ).map { dto -> dto.override?.overrideText ?: overrideText }

        public suspend fun deleteProfileOverride(personId: String): ApiResult<Boolean> =
            personsApi.deleteProfileOverride(personId).map { dto -> dto.deleted }

        public suspend fun profileAliases(personId: String): ApiResult<MemoryProfileAliases> =
            personsApi.profileAliases(personId).map { dto ->
                MemoryProfileAliases(
                    personId = dto.personId.ifBlank { personId },
                    primaryName = dto.primaryName,
                    derivedAliases = dto.derivedAliases,
                    suggestedAliases = dto.suggestedAliases,
                    manualAliases = dto.manualAliases,
                    effectiveAliases = dto.effectiveAliases,
                    hasOverride = dto.hasOverride,
                    memoryTraits = dto.memoryTraits,
                    updatedBy = dto.override?.updatedBy.orEmpty(),
                    updatedAtMillis = dto.override?.updatedAt.toEpochMillisOrNull(),
                )
            }

        public suspend fun writeProfileAliases(
            personId: String,
            aliases: List<String>,
        ): ApiResult<MemoryProfileAliases> =
            personsApi
                .writeProfileAliases(
                    personId = personId,
                    request =
                        ProfileAliasesWriteRequestDto(
                            aliases = aliases.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                            updatedBy = "maipanel",
                            source = "maipanel",
                        ),
                ).map { dto ->
                    MemoryProfileAliases(
                        personId = dto.personId.ifBlank { personId },
                        primaryName = dto.primaryName,
                        derivedAliases = dto.derivedAliases,
                        suggestedAliases = dto.suggestedAliases,
                        manualAliases = dto.manualAliases,
                        effectiveAliases = dto.effectiveAliases,
                        hasOverride = dto.hasOverride,
                        memoryTraits = dto.memoryTraits,
                        updatedBy = dto.override?.updatedBy.orEmpty(),
                        updatedAtMillis = dto.override?.updatedAt.toEpochMillisOrNull(),
                        refreshQueued = dto.refreshQueued,
                    )
                }

        public suspend fun deleteProfileAliases(personId: String): ApiResult<MemoryProfileAliases> =
            personsApi.deleteProfileAliases(personId).map { dto ->
                MemoryProfileAliases(
                    personId = dto.personId.ifBlank { personId },
                    primaryName = dto.primaryName,
                    derivedAliases = dto.derivedAliases,
                    suggestedAliases = dto.suggestedAliases,
                    manualAliases = dto.manualAliases,
                    effectiveAliases = dto.effectiveAliases,
                    hasOverride = dto.hasOverride,
                    memoryTraits = dto.memoryTraits,
                    updatedBy = "",
                    updatedAtMillis = null,
                    refreshQueued = dto.refreshQueued,
                )
            }

        public suspend fun profileEvidence(
            personId: String,
            limit: Int? = null,
            forceRefresh: Boolean? = null,
        ): ApiResult<MemoryProfileEvidencePage> =
            personsApi.profileEvidence(personId = personId, limit = limit, forceRefresh = forceRefresh).map { dto ->
                MemoryProfileEvidencePage(
                    personId = dto.personId.ifBlank { personId },
                    personName = dto.personName,
                    totalCount = dto.evidenceCount,
                    items =
                        dto.evidence.map { item ->
                            MemoryProfileEvidenceItem(
                                evidenceKey = item.evidenceKey,
                                evidenceType = item.evidenceType,
                                hash = item.hash,
                                content = item.content,
                                source = item.source,
                                sourceType = item.sourceType,
                                score = item.score,
                                confidence = item.confidence,
                                correctionMode = item.correctionMode,
                                deletable = item.deletable,
                                notDeletableReason = item.notDeletableReason,
                            )
                        },
                    rawProfileDocument = dto.rawProfile?.let(::parseStructuredJsonFromElement),
                )
            }

        public suspend fun correctProfileEvidence(
            personId: String,
            evidenceType: String,
            hash: String,
            reason: String?,
            refresh: Boolean = true,
        ): ApiResult<String> =
            personsApi
                .correctProfileEvidence(
                    personId = personId,
                    request =
                        ProfileEvidenceCorrectRequestDto(
                            evidenceType = evidenceType,
                            hash = hash,
                            requestedBy = "maipanel",
                            reason = reason?.trim()?.takeIf { it.isNotEmpty() },
                            refresh = refresh,
                        ),
                ).map { dto -> dto.operationId }

        // ------------------------------------------------------------------ 基础人物档案（person/**）

        public suspend fun personStats(): ApiResult<BasicPersonStats> =
            corpusApi.personStats().map { dto ->
                BasicPersonStats(
                    total = dto.data.total,
                    known = dto.data.known,
                    unknown = dto.data.unknown,
                    platforms = dto.data.platforms,
                )
            }

        public suspend fun personList(
            page: Int = 1,
            pageSize: Int = 30,
            search: String? = null,
            isKnown: Boolean? = null,
            platform: String? = null,
            userId: String? = null,
        ): ApiResult<BasicPersonPage> =
            corpusApi
                .personList(
                    page = page,
                    pageSize = pageSize,
                    search = search?.trim()?.takeIf { it.isNotEmpty() },
                    isKnown = isKnown,
                    platform = platform?.trim()?.takeIf { it.isNotEmpty() },
                    userId = userId?.trim()?.takeIf { it.isNotEmpty() },
                ).map { dto ->
                    BasicPersonPage(
                        total = dto.total,
                        page = dto.page,
                        pageSize = dto.pageSize,
                        items = dto.data.map(PersonInfoDto::toDomain),
                    )
                }

        public suspend fun personDetail(personId: String): ApiResult<BasicPersonItem?> =
            corpusApi.personDetail(personId).map { dto -> dto.data?.toDomain() }

        public suspend fun updatePerson(
            personId: String,
            personName: String?,
            nameReason: String?,
            nickname: String?,
            memoryPoints: String?,
            isKnown: Boolean?,
        ): ApiResult<BasicPersonItem?> =
            corpusApi
                .updatePerson(
                    personId = personId,
                    request =
                        PersonUpdateRequestDto(
                            personName = personName,
                            nameReason = nameReason,
                            nickname = nickname,
                            memoryPoints = memoryPoints,
                            isKnown = isKnown,
                        ),
                ).map { dto -> dto.data?.toDomain() }

        public suspend fun deletePerson(personId: String): ApiResult<String> =
            corpusApi.deletePerson(personId).map { dto -> dto.message.orEmpty() }

        public suspend fun batchDeletePersons(personIds: List<String>): ApiResult<BasicPersonBatchDeleteResult> =
            corpusApi.batchDeletePersons(PersonBatchDeleteRequestDto(personIds = personIds)).map { dto ->
                BasicPersonBatchDeleteResult(
                    deletedCount = dto.deletedCount,
                    failedCount = dto.failedCount,
                    failedIds = dto.failedIds,
                    message = dto.message.orEmpty(),
                )
            }
    }

private fun MemoryProfileItemDto.toDomain(): MemoryProfileSummary =
    MemoryProfileSummary(
        personId = personId,
        personName = personName,
        userNickname = userNickname,
        groupCardNames = groupCardnameList,
        profileVersion = profileVersion,
        profileText = profileText,
        hasManualOverride = hasManualOverride,
        manualOverrideText = manualOverride?.overrideText.orEmpty(),
        overrideUpdatedBy = manualOverride?.updatedBy.orEmpty(),
        overrideUpdatedAtMillis = manualOverride?.updatedAt.toEpochMillisOrNull(),
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
        sourceNote = sourceNote,
    )

private fun PersonInfoDto.toDomain(): BasicPersonItem =
    BasicPersonItem(
        id = id,
        personId = personId,
        personName = personName.orEmpty(),
        nameReason = nameReason.orEmpty(),
        platform = platform,
        userId = userId,
        nickname = nickname.orEmpty(),
        isKnown = isKnown,
        memoryPoints = memoryPoints.orEmpty(),
        knowTimes = knowTimes ?: 0,
        knowSinceMillis = knowSince.toEpochMillisOrNull(),
        lastKnowMillis = lastKnow.toEpochMillisOrNull(),
        groupCards =
            groupNickNames.orEmpty().map { card ->
                PersonGroupCard(groupId = card.groupId, groupCardName = card.groupCardName)
            },
    )
