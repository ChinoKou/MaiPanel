package io.github.chinokou.maipanel.core.contract.avatarEmoji

/*
 * 头像与表情域的解析规则（docs/ARCHITECTURE.md §2 第 6 条）。
 *
 * 状态：`status` 是服务端按注册与封禁状态派生出的值，DTO 保留原文，解析函数把已知取值归一为
 * [EmojiStatus]，未知取值归为 [EmojiStatus.Unrecognized] 且不抛出异常。
 * 情绪标签：服务端把标签按逗号连接后写入 `emotion`，解析函数还原为去重后的标签列表。
 */

/** 表情包状态（契约快照的 EmojiResponse.status）。 */
public enum class EmojiStatus {
    /** 有描述但未注册。 */
    Known,

    /** 无描述且未注册。 */
    Unknown,

    /** 已注册，机器人可用。 */
    Adopted,

    /** 已封禁，同时不再是注册态。 */
    Discarded,

    /** 服务端取值缺失或无法识别。 */
    Unrecognized,
}

/** 把服务端取值归一为 [EmojiStatus]：忽略 ASCII 大小写，其余（含 null）为 [EmojiStatus.Unrecognized]。 */
public fun parseEmojiStatus(value: String?): EmojiStatus =
    when (value?.lowercase()) {
        "known" -> EmojiStatus.Known
        "unknown" -> EmojiStatus.Unknown
        "adopted" -> EmojiStatus.Adopted
        "discarded" -> EmojiStatus.Discarded
        else -> EmojiStatus.Unrecognized
    }

/** [EmojiResponseDto] 的派生状态。 */
public fun EmojiResponseDto.statusKind(): EmojiStatus = parseEmojiStatus(status)

/** 情绪标签列表；服务端以逗号连接存储，空白项丢弃并去重。 */
public fun EmojiResponseDto.emotionTags(): List<String> =
    emotion
        .orEmpty()
        .split(',')
        .map { tag -> tag.trim() }
        .filter { tag -> tag.isNotEmpty() }
        .distinct()
