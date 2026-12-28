package io.github.chinokou.maipanel.core.form.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

/** JSON 值的文本表示；缺失与 null 为空串。 */
public fun JsonElement?.textValue(): String =
    when (this) {
        null, is JsonNull -> ""
        is JsonPrimitive -> content
        else -> toString()
    }

/** JSON 值的布尔表示；缺失与非布尔值时取 [fallback]。 */
public fun JsonElement?.booleanValue(fallback: Boolean = false): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: fallback

/** JSON 值的数值表示；缺失与不是数值时取 [fallback]。 */
public fun JsonElement?.numberValue(fallback: Double = 0.0): Double = (this as? JsonPrimitive)?.doubleOrNull ?: fallback

/** JSON 数组的字符串列表；缺失、非数组与非字符串元素都跳过。 */
public fun JsonElement?.stringList(): List<String> =
    (this as? JsonArray)
        .orEmpty()
        .mapNotNull { element ->
            val primitive: JsonPrimitive = element as? JsonPrimitive ?: return@mapNotNull null
            if (primitive.isString) primitive.content else null
        }

/**
 * 将单精度滑块值规整为干净的十进制双精度值，避免 `0.03f.toDouble()` 展开为 `0.029999999329447746`。
 *
 * 提供了正步长 [step] 时优先匹配到以区间起点（或 0）为基准的步长网格并按步长小数位数舍入；
 * 未提供步长时通过单精度最短十进制表示回转为 [Double]。
 */
public fun Float.toCleanDecimalDouble(
    step: Double? = null,
    range: ClosedFloatingPointRange<Double>? = null,
): Double {
    if (!isFinite()) return 0.0
    val baseDecimal: BigDecimal = BigDecimal(toString())
    val normalized: BigDecimal =
        if (step != null && step > 0.0 && step.isFinite()) {
            val stepDecimal: BigDecimal = BigDecimal.valueOf(step).stripTrailingZeros()
            val startDecimal: BigDecimal = BigDecimal.valueOf(range?.start ?: 0.0).stripTrailingZeros()
            val stepsFromStart: Long =
                ((baseDecimal.toDouble() - startDecimal.toDouble()) / step).roundToLong()
            val snapped: BigDecimal =
                startDecimal.add(stepDecimal.multiply(BigDecimal.valueOf(stepsFromStart)))
            val targetScale: Int = maxOf(stepDecimal.scale(), startDecimal.scale()).coerceIn(0, MAX_DECIMAL_SCALE)
            snapped.setScale(targetScale, RoundingMode.HALF_UP)
        } else {
            baseDecimal
        }
    val bounded: Double =
        if (range != null) {
            normalized.toDouble().coerceIn(range.start, range.endInclusive)
        } else {
            normalized.toDouble()
        }
    return if (bounded == 0.0) 0.0 else bounded
}

/** 数值的显示文字：整数不带小数点，小数输出干净的十进制串。 */
public fun Double.displayText(): String {
    if (!isFinite()) return toString()
    if (this == 0.0) return "0"
    if (this % 1.0 == 0.0 && this in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) {
        return toInt().toString()
    }
    return BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
}

private const val MAX_DECIMAL_SCALE: Int = 6
