package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 头像与表情域的上传端点（docs/ARCHITECTURE.md §6.6 第 2 条）。
 *
 * 四个端点都接收 `multipart/form-data`，由 `core:network` 的 `TransferChannel` 执行：文件从
 * `TransferSource` 读取，文本表单字段按各端点的 KDoc 通过 `fields` 传入，成功响应用
 * `TransferChannel.upload` 的 `decode` 解成对应的响应 DTO。本域没有原始字节上传端点。
 *
 * 服务端按文件魔数判定真实格式，不信任文件名与扩展名。
 */
public object TransferEndpoints {
    /**
     * 上传并保存 WebUI 本地用户头像（`PUT /api/webui/avatar/webui-user`）。
     *
     * 文件字段 `file`，文本字段 `user_id`（必须等于当前身份或匹配 `^webui_[A-Za-z0-9_-]+$`）。
     * 单个文件不超过 5 MB，支持 JPG、PNG、WebP、GIF 与 BMP。成功响应解成
     * [WebuiAvatarUploadResponseDto]。
     */
    public object WebuiAvatarUpload : TransferEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.PUT

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/avatar/webui-user"

        /** multipart 上传，文件字段名 `file`。 */
        override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")
    }

    /**
     * 上传单个表情包并注册（`POST /api/webui/emoji/upload`）。
     *
     * 文件字段 `file`，文本字段 `description`、`emotion` 与 `is_registered`，三个表单项都可省略；
     * `is_registered` 声明存在但服务端不使用，上传即注册。文件内容类型限于 `image/jpeg`、
     * `image/png`、`image/gif` 与 `image/webp`。成功响应解成 [EmojiMutationResponseDto]。
     */
    public object EmojiUpload : TransferEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.POST

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/emoji/upload"

        /** multipart 上传，文件字段名 `file`。 */
        override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")

        override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
    }

    /**
     * 批量上传表情包（`POST /api/webui/emoji/batch/upload`）。
     *
     * 文件字段 `files` 在同一表单里重复多次，文本字段 `emotion` 与 `is_registered`；`emotion` 是
     * 整批共用的情绪标签，`is_registered` 声明存在但服务端不使用。逐文件独立校验，单文件失败不
     * 影响其余文件。成功响应解成 [EmojiBatchUploadResponseDto]。
     */
    public object EmojiBatchUpload : TransferEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.POST

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/emoji/batch/upload"

        /** multipart 上传，文件字段名 `files`。 */
        override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "files")

        override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
    }

    /**
     * 新增一条本地用户表情（`POST /api/webui/user-emojis`）。
     *
     * 文件字段 `file`，文本字段 `user_id`（必须匹配 `^webui_[A-Za-z0-9_-]+$`）。单个文件不超过
     * 2 MB，支持 JPG、PNG、WebP 与 GIF；每用户最多 100 个，超限是 409 而不是静默淘汰。成功响应
     * 解成 [UserEmojiCreateResponseDto]。
     */
    public object UserEmojiUpload : TransferEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.POST

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/user-emojis"

        /** multipart 上传，文件字段名 `file`。 */
        override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")
    }
}
