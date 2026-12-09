package io.github.chinokou.maipanel.core.contract.compat

import java.math.BigInteger

/**
 * PEP 440 版本（docs/ARCHITECTURE.md §3）。
 *
 * 解析与比较覆盖 epoch、release、pre、post、dev 与 local 段；全部编号用 [BigInteger]，
 * 规范中编号没有位数上限。相等的两个版本 `toString` 可以不同（`1.0` 与 `1.0.0`），
 * 相等判定与排序都由同一组比较键得出。
 */
public class CoreVersion private constructor(
    private val epoch: BigInteger,
    private val release: List<BigInteger>,
    private val pre: PreRelease?,
    private val post: BigInteger?,
    private val dev: BigInteger?,
    private val local: List<LocalSegment>?,
) : Comparable<CoreVersion> {
    private val key: ComparisonKey =
        ComparisonKey(
            epoch = epoch,
            release = release.dropLastWhile { segment -> segment.signum() == 0 },
            suffix = Suffix.of(pre = pre, post = post, dev = dev),
            local = local,
        )

    override fun compareTo(other: CoreVersion): Int = key.compareTo(other.key)

    override fun equals(other: Any?): Boolean = other is CoreVersion && key == other.key

    override fun hashCode(): Int = key.hashCode()

    override fun toString(): String =
        buildString {
            if (epoch.signum() != 0) {
                append(epoch).append('!')
            }
            append(release.joinToString(separator = ".") { segment -> segment.toString() })
            pre?.let { value -> append(value.label).append(value.number) }
            post?.let { value -> append(".post").append(value) }
            dev?.let { value -> append(".dev").append(value) }
            local?.let { segments -> append('+').append(segments.joinToString(separator = ".") { it.text }) }
        }

    public companion object {
        /**
         * 解析版本串：合法时返回对象，非法时返回 null，不抛出。
         *
         * 先去除首尾空白并做 ASCII 判定，再转小写解析；ASCII 判定必须在转小写之前，
         * 否则 Unicode 折叠会把非 ASCII 字母当作 ASCII 字母。
         */
        public fun parse(text: String): CoreVersion? {
            val trimmed: String = text.trim()
            if (trimmed.isEmpty() || !trimmed.all { character -> isAsciiVersionCharacter(character) }) {
                return null
            }
            val body: String =
                if (trimmed.startsWith("v") || trimmed.startsWith("V")) trimmed.substring(1) else trimmed
            if (body.isEmpty()) {
                return null
            }
            val match: MatchResult = VERSION_PATTERN.matchEntire(body.lowercase()) ?: return null

            val epoch: BigInteger = match.groups[1]?.value?.toBigInteger() ?: BigInteger.ZERO
            val release: List<BigInteger> =
                match.groupValues[2].split('.').map { segment -> segment.toBigInteger() }
            val preLabel: String? = match.groups[3]?.value
            val pre: PreRelease? =
                preLabel?.let { label ->
                    PreRelease(
                        label = canonicalPreLabel(label),
                        number = match.groups[4]?.value?.toBigInteger() ?: BigInteger.ZERO,
                    )
                }
            val implicitPost: BigInteger? = match.groups[5]?.value?.toBigInteger()
            val postLabel: String? = match.groups[6]?.value
            val post: BigInteger? =
                when {
                    implicitPost != null -> implicitPost
                    postLabel != null -> match.groups[7]?.value?.toBigInteger() ?: BigInteger.ZERO
                    else -> null
                }
            val dev: BigInteger? =
                if (match.groups[8] != null) {
                    match.groups[9]?.value?.toBigInteger() ?: BigInteger.ZERO
                } else {
                    null
                }
            val local: List<LocalSegment>? =
                match.groups[10]
                    ?.value
                    ?.split('-', '_', '.')
                    ?.map { segment -> LocalSegment.of(segment) }

            return CoreVersion(
                epoch = epoch,
                release = release,
                pre = pre,
                post = post,
                dev = dev,
                local = local,
            )
        }

        private const val ASCII_PUNCTUATION: String = ".-_+!"

        private val VERSION_PATTERN: Regex =
            Regex(
                """^(?:(\d+)!)?(\d+(?:\.\d+)*)""" +
                    """(?:[-_.]?(alpha|beta|preview|pre|rc|a|b|c)[-_.]?(\d+)?)?""" +
                    """(?:-(\d+)|[-_.]?(post|rev|r)[-_.]?(\d+)?)?""" +
                    """(?:[-_.]?(dev)[-_.]?(\d+)?)?""" +
                    """(?:\+([a-z0-9]+(?:[-_.][a-z0-9]+)*))?${'$'}""",
            )

        private fun isAsciiVersionCharacter(character: Char): Boolean =
            character in '0'..'9' ||
                character in 'A'..'Z' ||
                character in 'a'..'z' ||
                character in ASCII_PUNCTUATION

        /** `alpha` 写作 `a`，`beta` 写作 `b`，`c`、`pre`、`preview` 写作 `rc`。 */
        private fun canonicalPreLabel(label: String): String =
            when (label) {
                "alpha", "a" -> "a"
                "beta", "b" -> "b"
                else -> "rc"
            }
    }
}

/**
 * Core 版本兼容规则（docs/ARCHITECTURE.md §3）。
 *
 * 使用最低版本（含）、已验证最高版本（含）与显式排除集合共同判定服务端版本兼容性，
 * 可在不提升最低支持版本的前提下精确排除存在已知破坏性问题的中间版本。
 */
public data class CoreCompatibilityRule(
    public val minSupported: CoreVersion,
    public val maxSupported: CoreVersion,
    public val excludedVersions: Set<CoreVersion> = emptySet(),
) {
    init {
        require(minSupported <= maxSupported) {
            "CoreCompatibilityRule 的最低版本 $minSupported 不能高于最高版本 $maxSupported"
        }
    }

    /** 按本规则对服务端 Core 版本分类。 */
    public fun classify(version: CoreVersion?): CoreSupport =
        classifyCoreVersion(
            version = version,
            min = minSupported,
            max = maxSupported,
            excluded = excludedVersions,
        )

    /** 判定给定版本是否处于已验证兼容集合内。 */
    public fun isSupported(version: CoreVersion): Boolean = classify(version) == CoreSupport.Supported

    /** 格式化区间文本（如 `1.3.19` 或 `1.3.19 – 1.4.5`）。 */
    public fun rangeText(): String =
        if (minSupported == maxSupported) {
            minSupported.toString()
        } else {
            "$minSupported – $maxSupported"
        }

    /** 按版本升序排列的排除版本文本列表。 */
    public fun sortedExcludedTexts(): List<String> = excludedVersions.sorted().map(CoreVersion::toString)
}

/**
 * Core 版本兼容配置（docs/ARCHITECTURE.md §3）。
 *
 * 边界与排除列表用于产品握手（R9）；支持范围或已知不兼容中间版本变化时修改对应常量，
 * 并在同一次改动里更新受影响的 fixtures。
 */
public object CoreCompatibility {
    /** 支持的最低 Core 版本（含），用于会话握手。 */
    public val MIN_SUPPORTED: CoreVersion = constant("MIN_SUPPORTED", "1.3.19")

    /** 已验证的最高 Core 版本（含），用于会话握手。 */
    public val MAX_SUPPORTED: CoreVersion = constant("MAX_SUPPORTED", "1.3.19")

    /** 区间内确认存在破坏性不兼容的中间 Core 版本集合。 */
    public val EXCLUDED_VERSIONS: Set<CoreVersion> = emptySet()

    /** 当前构建的完整兼容规则。 */
    public val RULE: CoreCompatibilityRule =
        CoreCompatibilityRule(
            minSupported = MIN_SUPPORTED,
            maxSupported = MAX_SUPPORTED,
            excludedVersions = EXCLUDED_VERSIONS,
        )

    private fun constant(
        name: String,
        text: String,
    ): CoreVersion =
        CoreVersion.parse(text)
            ?: throw IllegalStateException("CoreCompatibility.$name 的版本串无法解析：$text")
}

/** pre 段：标签与编号。 */
private data class PreRelease(
    val label: String,
    val number: BigInteger,
) {
    /** `a` 为 0、`b` 为 1、`rc` 为 2。 */
    val rank: Int
        get() =
            when (label) {
                "a" -> 0
                "b" -> 1
                else -> 2
            }
}

/** 六元后缀比较键：`(pre_rank, pre_n, post_rank, post_n, dev_rank, dev_n)`。 */
private data class Suffix(
    val preRank: Int,
    val preNumber: BigInteger,
    val postRank: Int,
    val postNumber: BigInteger,
    val devRank: Int,
    val devNumber: BigInteger,
) : Comparable<Suffix> {
    override fun compareTo(other: Suffix): Int =
        compareValuesBy(
            this,
            other,
            Suffix::preRank,
            Suffix::preNumber,
            Suffix::postRank,
            Suffix::postNumber,
            Suffix::devRank,
            Suffix::devNumber,
        )

    companion object {
        fun of(
            pre: PreRelease?,
            post: BigInteger?,
            dev: BigInteger?,
        ): Suffix {
            val preRank: Int =
                when {
                    pre != null -> pre.rank
                    post == null && dev != null -> -1
                    else -> 3
                }
            return Suffix(
                preRank = preRank,
                preNumber = pre?.number ?: BigInteger.ZERO,
                postRank = if (post == null) 0 else 1,
                postNumber = post ?: BigInteger.ZERO,
                devRank = if (dev == null) 1 else 0,
                devNumber = dev ?: BigInteger.ZERO,
            )
        }
    }
}

/** 可直接比较与做相等判定的版本键：epoch、去掉末尾零的 release、六元后缀与 local 段。 */
private data class ComparisonKey(
    val epoch: BigInteger,
    val release: List<BigInteger>,
    val suffix: Suffix,
    val local: List<LocalSegment>?,
) : Comparable<ComparisonKey> {
    override fun compareTo(other: ComparisonKey): Int {
        epoch.compareTo(other.epoch).let { result -> if (result != 0) return result }
        val releaseSize: Int = maxOf(release.size, other.release.size)
        for (index in 0 until releaseSize) {
            val result: Int =
                release
                    .getOrElse(index) { BigInteger.ZERO }
                    .compareTo(other.release.getOrElse(index) { BigInteger.ZERO })
            if (result != 0) return result
        }
        suffix.compareTo(other.suffix).let { result -> if (result != 0) return result }
        val left: List<LocalSegment>? = local
        val right: List<LocalSegment>? = other.local
        if (left == null || right == null) {
            return when {
                left == null && right == null -> 0
                left == null -> -1
                else -> 1
            }
        }
        val localSize: Int = maxOf(left.size, right.size)
        for (index in 0 until localSize) {
            if (index >= left.size) return -1
            if (index >= right.size) return 1
            val result: Int = left[index].compareTo(right[index])
            if (result != 0) return result
        }
        return 0
    }
}

/** local 段的一个片段：数字片段按数值比较，字母片段按小写字典序比较，数字片段大于字母片段。 */
private data class LocalSegment(
    val number: BigInteger?,
    val text: String,
) : Comparable<LocalSegment> {
    override fun compareTo(other: LocalSegment): Int {
        val left: BigInteger? = number
        val right: BigInteger? = other.number
        return when {
            left != null && right != null -> left.compareTo(right)
            left != null -> 1
            right != null -> -1
            else -> text.compareTo(other.text)
        }
    }

    companion object {
        fun of(segment: String): LocalSegment {
            val number: BigInteger? = segment.toBigIntegerOrNull()
            return if (number == null) {
                LocalSegment(number = null, text = segment)
            } else {
                LocalSegment(number = number, text = number.toString())
            }
        }
    }
}
