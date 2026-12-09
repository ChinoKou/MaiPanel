package io.github.chinokou.maipanel.core.data.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors

/**
 * `maipanel.db` 的 Room 3 Schema 版本基线与顺序迁移注册入口（docs/ARCHITECTURE.md §8）。
 *
 * 后续结构演进通过递增 [CURRENT_VERSION] 并在 [ALL_MIGRATIONS] 中顺序追加 [Migration] 推进，不启用破坏性重建。
 */
internal object MaiPanelMigrations {
    const val CURRENT_VERSION: Int = 3

    private val MIGRATION_1_2: Migration =
        object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${DatabaseTables.APP_LEARNING_CONFIG}` (
                        `singleton_id` INTEGER NOT NULL,
                        `last_section` TEXT NOT NULL DEFAULT 'expression',
                        `expression_sort_by` TEXT NOT NULL DEFAULT 'time',
                        `expression_page_size` INTEGER NOT NULL DEFAULT 20,
                        `expression_include_legacy` INTEGER NOT NULL DEFAULT 1,
                        `jargon_sort_by` TEXT NOT NULL DEFAULT 'time',
                        `jargon_page_size` INTEGER NOT NULL DEFAULT 20,
                        `emoji_status_filter` TEXT NOT NULL DEFAULT 'adopted',
                        `emoji_sort_by` TEXT NOT NULL DEFAULT 'register_time',
                        `emoji_sort_order` TEXT NOT NULL DEFAULT 'desc',
                        `emoji_page_size` INTEGER NOT NULL DEFAULT 24,
                        PRIMARY KEY(`singleton_id`)
                    )
                    """.trimIndent(),
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_LEARNING_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${DatabaseTables.APP_MEMORY_CONFIG}` (
                        `singleton_id` INTEGER NOT NULL,
                        `last_section` TEXT NOT NULL DEFAULT 'search',
                        `record_include_inactive` INTEGER NOT NULL DEFAULT 0,
                        `record_search_limit` INTEGER NOT NULL DEFAULT 80,
                        `timeline_quick_range` TEXT NOT NULL DEFAULT '7d',
                        `timeline_page_size` INTEGER NOT NULL DEFAULT 30,
                        `graph_node_limit` INTEGER NOT NULL DEFAULT 120,
                        `graph_view_mode` TEXT NOT NULL DEFAULT 'entity',
                        `image_search_threshold` REAL NOT NULL DEFAULT 0.72,
                        `show_tuning_raw_toml` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`singleton_id`)
                    )
                    """.trimIndent(),
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_MEMORY_CONFIG} (singleton_id) VALUES (1)",
                )
            }
        }

    private val MIGRATION_2_3: Migration =
        object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE `${DatabaseTables.PANEL_SETTINGS_GENERAL}` " +
                        "ADD COLUMN `auto_check_updates_enabled` INTEGER NOT NULL DEFAULT 1",
                )
                connection.execSQL(
                    "ALTER TABLE `${DatabaseTables.PANEL_SETTINGS_GENERAL}` " +
                        "ADD COLUMN `update_channel` TEXT NOT NULL DEFAULT 'Stable'",
                )
                connection.execSQL(
                    "ALTER TABLE `${DatabaseTables.PANEL_SETTINGS_GENERAL}` " +
                        "ADD COLUMN `ignored_update_version` TEXT",
                )
                connection.execSQL(
                    "ALTER TABLE `${DatabaseTables.PANEL_SETTINGS_GENERAL}` " +
                        "ADD COLUMN `last_update_check_epoch_ms` INTEGER NOT NULL DEFAULT 0",
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS}` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `url_prefix` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `sort_order` INTEGER NOT NULL DEFAULT 0,
                        `built_in` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                DefaultUpdateMirrors.seedInto(connection)
            }
        }

    val ALL_MIGRATIONS: List<Migration> = listOf(MIGRATION_1_2, MIGRATION_2_3)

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
