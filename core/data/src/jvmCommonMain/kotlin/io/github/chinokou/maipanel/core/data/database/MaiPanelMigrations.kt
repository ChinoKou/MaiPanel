package io.github.chinokou.maipanel.core.data.database

import androidx.room3.migration.Migration

/**
 * `maipanel.db` 的 Room 3 Schema 版本基线与顺序迁移注册入口（docs/ARCHITECTURE.md §8）。
 *
 * 旧架构的持久化结构属于开发期临时形态，无需兼容。
 * 本地持久化统一以当前 Room 3 Schema Version 1 为全新起点，后续结构演进统一通过递增
 * [CURRENT_VERSION] 并在 [ALL_MIGRATIONS] 中顺序追加 [Migration] 推进，不启用破坏性重建。
 */
internal object MaiPanelMigrations {
    const val CURRENT_VERSION: Int = 1

    val ALL_MIGRATIONS: List<Migration> = emptyList()

    /** 校验顺序迁移链覆盖 `1 -> currentVersion` 且无断层、无跳步。 */
    fun validateChain(
        currentVersion: Int = CURRENT_VERSION,
        migrations: List<Migration> = ALL_MIGRATIONS,
    ) {
        require(currentVersion >= 1) { "数据库 Schema 版本必须大于等于 1，收到 $currentVersion" }
        val sorted: List<Migration> = migrations.sortedBy { step -> step.startVersion }
        require(sorted.size == currentVersion - 1) {
            "迁移步数应为 ${currentVersion - 1}，实际为 ${sorted.size}"
        }
        sorted.forEachIndexed { index, step ->
            val expectedFrom: Int = index + 1
            val expectedTo: Int = expectedFrom + 1
            require(step.startVersion == expectedFrom && step.endVersion == expectedTo) {
                "迁移链不连续：期望 $expectedFrom -> $expectedTo，实际为 ${step.startVersion} -> ${step.endVersion}"
            }
        }
    }
}
