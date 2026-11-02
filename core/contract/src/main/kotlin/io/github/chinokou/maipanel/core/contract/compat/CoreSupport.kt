package io.github.chinokou.maipanel.core.contract.compat

/** 会话对服务端 Core 版本的兼容结论（docs/ARCHITECTURE.md §3 第 2 条）。 */
public enum class CoreSupport {
    /** 低于支持下限：会话进入 `Incompatible`（docs/ARCHITECTURE.md §6.2）。 */
    BelowMinimum,

    /** 处于支持范围内：会话正常就绪（`Ready`）。 */
    Supported,

    /** 高于已验证上限或版本无法解析：会话就绪并显示"版本未经验证"提示（`Ready` 加全局提示）。 */
    Unverified,
}

/**
 * 按下限与上限分类（docs/ARCHITECTURE.md §3 第 2 条）。
 *
 * 纯函数，不读常量；版本无法解析（null）时为 `Unverified`，不阻断使用。
 */
public fun classifyCoreVersion(
    version: CoreVersion?,
    min: CoreVersion,
    max: CoreVersion,
): CoreSupport =
    when {
        version == null -> CoreSupport.Unverified
        version < min -> CoreSupport.BelowMinimum
        version > max -> CoreSupport.Unverified
        else -> CoreSupport.Supported
    }

/** 用三个兼容常量分类（docs/ARCHITECTURE.md §3）。 */
public fun CoreCompatibility.classify(version: CoreVersion?): CoreSupport =
    classifyCoreVersion(version = version, min = MIN_SUPPORTED, max = MAX_SUPPORTED)
