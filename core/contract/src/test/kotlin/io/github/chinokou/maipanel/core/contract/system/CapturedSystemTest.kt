package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CapturedSystemTest {
    @Test
    fun systemStatusDecodesRealResponse() {
        val status = ContractJson.decodeFromString<SystemStatusDto>(Fixtures.read("system", "system-status-real"))
        assertTrue(status.running, "运行中实例 status.running 应为 true")
        assertTrue(status.version.isNotBlank(), "实例版本不能为空")
        assertTrue(status.startTime.isNotBlank(), "启动时间不能为空")
    }

    @Test
    fun localCacheAndUpdateNoticeDecodeRealResponses() {
        val cache = ContractJson.decodeFromString<LocalCacheStatsDto>(Fixtures.read("system", "local-cache-real"))
        assertTrue(cache.directories.isNotEmpty(), "本地缓存应包含目录统计项")
        assertTrue(cache.database.files.isNotEmpty(), "数据库文件统计应非空")

        val notice = ContractJson.decodeFromString<UpdateNoticeDto>(Fixtures.read("system", "update-notice-real"))
        assertTrue(notice.currentVersion.isNotBlank(), "更新提示应返回当前版本")

        assertEquals(
            "/api/webui/system/maisaka-monitor/media/image/abc123",
            MaisakaMonitorMediaEndpoint.resolvePath("image", "abc123"),
        )
    }
}
