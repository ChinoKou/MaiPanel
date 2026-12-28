package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 源文件编辑器文本双向同步协调器测试。 */
class BotSourceTextSyncTest {
    @Test
    fun rapidLocalEditsAreNotOverwrittenByEarlierEchoes() {
        val syncState = SourceTextSyncState(initialText = "initial")

        assertTrue(syncState.recordLocalEdit("initial1"))
        assertTrue(syncState.recordLocalEdit("initial12"))
        // 相同内容不重复上报。
        assertFalse(syncState.recordLocalEdit("initial12"))

        // 早期上报的回流到达时不回填编辑器。
        assertFalse(syncState.consumeExternal("initial1"))
        assertFalse(syncState.consumeExternal("initial12"))

        // 服务端刷新或丢弃草稿给出新文本时回填编辑器，且回填后不再次上报。
        assertTrue(syncState.consumeExternal("server-refreshed"))
        assertFalse(syncState.recordLocalEdit("server-refreshed"))
    }

    @Test
    fun initialEmptyToLoadedExternalTextDoesNotTriggerLocalEdit() {
        val syncState = SourceTextSyncState(initialText = "")

        assertTrue(syncState.consumeExternal("[bot]\nnickname = \"Mai\""))
        assertFalse(syncState.recordLocalEdit("[bot]\nnickname = \"Mai\""))
    }
}
