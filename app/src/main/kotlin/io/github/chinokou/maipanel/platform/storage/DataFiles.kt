package io.github.chinokou.maipanel.platform.storage

import android.content.Context
import java.io.File

/**
 * 本机数据文件的位置（docs/ARCHITECTURE.md §8 第 7 条）。
 *
 * 实例档案与设置参与备份，放在 `filesDir/datastore/`；草稿与 vault 不参与备份，放在
 * `noBackupFilesDir`（系统默认排除，备份规则不需要再写排除项）。
 */
internal object DataFiles {
    /** 实例档案文件。 */
    fun profiles(context: Context): File = File(context.filesDir, "datastore/profiles.json")

    /** 应用设置文件。 */
    fun preferences(context: Context): File = File(context.filesDir, "datastore/preferences.json")

    /** 编辑器草稿文件。 */
    fun drafts(context: Context): File = File(context.noBackupFilesDir, "drafts.json")

    /** TokenVault 文件。 */
    fun vault(context: Context): File = File(context.noBackupFilesDir, "vault.bin")

    /** 本机历史记录根目录（不参与云备份）。 */
    fun historyDir(context: Context): File = File(context.noBackupFilesDir, "history")
}
