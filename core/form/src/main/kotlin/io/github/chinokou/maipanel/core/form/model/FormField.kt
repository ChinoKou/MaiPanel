package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.contract.config.FieldPresentation
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import kotlin.math.roundToInt

/**
 * 由 schema 得到的字段描述（docs/ARCHITECTURE.md §11.8）。
 *
 * @param path 相对表单根的字段路径。
 * @param label 按当前界面语言取好的标签。
 * @param description 说明文字。
 * @param control 使用的控件。
 * @param required 是否必填。
 * @param readOnly 是否只读。
 * @param advanced 是否属于“更多”分组。
 * @param options 选择类控件的选项。
 * @param schemaType schema 声明的字段类型（`string`、`boolean`、`integer`、`number`、`array` 等），
 *   提交形状按它判定；没有 schema 时为空。
 * @param itemsType 数组元素的 schema 类型；不是数组时为空。
 * @param range 滑块的取值区间。
 * @param minValue 数值下限；为空表示没有下限。
 * @param maxValue 数值上限；为空表示没有上限。
 * @param step 数值步长；滑块按它换算停顿数。
 * @param format 文本的格式校验。
 * @param section 所属分组；为空表示表单顶层。
 * @param presentation 契约层的呈现描述；没有 schema 时为空。
 */
public data class FormField(
    public val path: FieldPath,
    public val label: String,
    public val description: String? = null,
    public val control: FormControl,
    public val required: Boolean = false,
    public val readOnly: Boolean = false,
    public val advanced: Boolean = false,
    public val options: List<MaiSelectOption> = emptyList(),
    public val schemaType: String? = null,
    public val itemsType: String? = null,
    public val range: ClosedFloatingPointRange<Double>? = null,
    public val minValue: Double? = null,
    public val maxValue: Double? = null,
    public val step: Double? = null,
    public val format: FieldFormat = FieldFormat.Plain,
    public val section: String? = null,
    public val presentation: FieldPresentation? = null,
)

/**
 * 滑块两端之间的停顿数，由步长换算（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 没有步长或步长非正时返回 0（连续取值）；区间与步长不整除时取最接近的间隔数。
 */
public fun FormField.sliderSteps(): Int {
    val sliderRange: ClosedFloatingPointRange<Double> = range ?: return 0
    val stepValue: Double = step ?: return 0
    if (stepValue <= 0.0) {
        return 0
    }
    val intervals: Int = ((sliderRange.endInclusive - sliderRange.start) / stepValue).roundToInt()
    return (intervals - 1).coerceAtLeast(0)
}
