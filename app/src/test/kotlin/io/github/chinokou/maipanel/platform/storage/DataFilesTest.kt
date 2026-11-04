package io.github.chinokou.maipanel.platform.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 本机数据文件的位置（docs/ARCHITECTURE.md §8 第 7 条）。 */
@RunWith(AndroidJUnit4::class)
class DataFilesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun profilesAndPreferencesParticipateInBackup() {
        val datastore: File = File(context.filesDir, "datastore")
        assertEquals(datastore, DataFiles.profiles(context).parentFile)
        assertEquals(datastore, DataFiles.preferences(context).parentFile)
        assertEquals("profiles.json", DataFiles.profiles(context).name)
        assertEquals("preferences.json", DataFiles.preferences(context).name)
    }

    @Test
    fun draftsAndVaultStayOutOfBackup() {
        assertEquals(context.noBackupFilesDir, DataFiles.drafts(context).parentFile)
        assertEquals(context.noBackupFilesDir, DataFiles.vault(context).parentFile)
        assertEquals("drafts.json", DataFiles.drafts(context).name)
        assertEquals("vault.bin", DataFiles.vault(context).name)
    }
}
