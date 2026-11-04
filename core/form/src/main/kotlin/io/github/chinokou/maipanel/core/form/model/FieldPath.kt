package io.github.chinokou.maipanel.core.form.model

/**
 * 相对表单根的字段路径（docs/ARCHITECTURE.md §11.8）。
 *
 * [toString] 以 `.` 连接各段，草稿的 `values` 以这个字符串为键。
 */
public data class FieldPath(
    public val segments: List<String>,
) {
    init {
        require(segments.isNotEmpty()) { "字段路径不能为空" }
        require(segments.none { segment -> segment.isEmpty() }) { "字段路径的段不能为空串" }
    }

    override fun toString(): String = segments.joinToString(separator = ".")

    /** 追加一段，得到子字段的路径。 */
    public fun child(segment: String): FieldPath = FieldPath(segments + segment)

    public companion object {
        /** 按 `.` 拆分一个路径；空串按编程错误抛出。 */
        public fun parse(value: String): FieldPath {
            require(value.isNotEmpty()) { "字段路径不能为空串" }
            return FieldPath(value.split('.'))
        }
    }
}
