package io.github.chinokou.maipanel.core.data.draft

import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.serialization.json.JsonElement
import java.time.Instant

/**
 * 一份编辑器草稿（docs/ARCHITECTURE.md §11.6 第 7 条、§8）。
 *
 * [values] 的键是 `FieldPath.toString()`，值是字段的提交形态；密码字段与原始配置文本不写入。
 * [baselineFingerprint] 是创建草稿时服务端基线的指纹，再次打开时与服务端当前值比较。
 *
 * @param profileId 所属实例。
 * @param target 编辑目标，如 `setup/bot`。
 * @param baselineFingerprint 基线的 SHA-256。
 * @param values 修改过的字段路径与值。
 * @param updatedAt 最后写入时间。
 */
public data class Draft(
    public val profileId: ProfileId,
    public val target: String,
    public val baselineFingerprint: String,
    public val values: Map<String, JsonElement>,
    public val updatedAt: Instant,
) {
    init {
        require(target.isNotEmpty()) { "草稿目标不能为空" }
        require(baselineFingerprint.isNotEmpty()) { "草稿基线指纹不能为空" }
    }
}

/**
 * 编辑器草稿的保存处（docs/ARCHITECTURE.md §8）。
 *
 * 写入时机由调用方决定：输入停顿、离开页面、应用进入后台；保存成功后删除。
 * 实现方是 DataStore 文件，同一文件只能有一个活动实例，因此本接口继承 [AutoCloseable]。
 */
public interface DraftStore : AutoCloseable {
    /** 读取一份草稿；不存在时返回 null。 */
    public suspend fun read(
        profileId: ProfileId,
        target: String,
    ): Draft?

    /** 写入或替换一份草稿。 */
    public suspend fun write(draft: Draft)

    /** 删除一份草稿。 */
    public suspend fun delete(
        profileId: ProfileId,
        target: String,
    )

    /** 删除一个实例的全部草稿；删除实例时调用。 */
    public suspend fun deleteAll(profileId: ProfileId)
}
