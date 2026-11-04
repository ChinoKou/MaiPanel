package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 模型列表中的一项（契约快照 `models.md` 的 `models` 元素）。 */
@Serializable
public data class ModelEntryDto(
    @SerialName("id") public val id: String,
    @SerialName("name") public val name: String,
    @SerialName("owned_by") public val ownedBy: String? = null,
)

/** `GET /api/webui/models/list-by-url` 的响应。 */
@Serializable
public data class ModelListDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("models") public val models: List<ModelEntryDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
) : SuccessEnvelope
