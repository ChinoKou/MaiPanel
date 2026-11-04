package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.draft.Draft
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.io.IOException

/**
 * 内存实现的 [DraftStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 行为与 DataStore 实现一致：写入按实例与目标替换或追加，删除按实例与目标清除，`deleteAll`
 * 清除一个实例的全部草稿。[close] 不做任何事。
 */
public class InMemoryDraftStore : DraftStore {
    private val drafts: MutableStateFlow<List<Draft>> = MutableStateFlow(emptyList())

    /** 非空时 [write] 抛出该异常且不写入。 */
    public var writeFailure: IOException? = null

    /** 非空时 [deleteAll] 抛出该异常且不删除。 */
    public var deleteAllFailure: IOException? = null

    /** 当前全部草稿，供断言使用。 */
    public suspend fun allDrafts(): List<Draft> = drafts.first()

    override suspend fun read(
        profileId: ProfileId,
        target: String,
    ): Draft? =
        drafts.first().firstOrNull { draft ->
            draft.profileId == profileId && draft.target == target
        }

    override suspend fun write(draft: Draft) {
        writeFailure?.let { failure -> throw failure }
        drafts.update { existing ->
            if (existing.any { candidate -> candidate.profileId == draft.profileId && candidate.target == draft.target }) {
                existing.map { candidate ->
                    if (candidate.profileId == draft.profileId && candidate.target == draft.target) {
                        draft
                    } else {
                        candidate
                    }
                }
            } else {
                existing + draft
            }
        }
    }

    override suspend fun delete(
        profileId: ProfileId,
        target: String,
    ) {
        drafts.update { existing ->
            existing.filterNot { draft -> draft.profileId == profileId && draft.target == target }
        }
    }

    override suspend fun deleteAll(profileId: ProfileId) {
        deleteAllFailure?.let { failure -> throw failure }
        drafts.update { existing -> existing.filterNot { draft -> draft.profileId == profileId } }
    }

    override fun close() {}
}
