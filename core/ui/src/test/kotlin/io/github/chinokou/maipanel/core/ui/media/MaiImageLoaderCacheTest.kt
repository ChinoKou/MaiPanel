package io.github.chinokou.maipanel.core.ui.media

import coil3.decode.DataSource
import coil3.disk.DiskCache
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MaiImageLoaderCacheTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun enforcesEntryAndByteLimitsWithLruAndReleasesAllOnClear() {
        val cache = VolatileRawBytesCache()
        val payloadA = RawMediaBytes(byteArrayOf(1, 2, 3, 4), "image/gif")
        val payloadB = RawMediaBytes(byteArrayOf(5, 6, 7, 8), "image/gif")
        val payloadC = RawMediaBytes(byteArrayOf(9, 10, 11, 12), "image/gif")
        val payloadD = RawMediaBytes(byteArrayOf(13, 14, 15, 16), "image/gif")

        // 默认关闭时不写入任何条目
        cache.put("a", payloadA)
        assertEquals(0, cache.entryCount())
        assertNull(cache.get("a"))

        // 启用条数上限为 3、总字节上限为 12 字节
        cache.configure(maxEntries = 3, maxBytes = 12L)
        cache.put("a", payloadA)
        cache.put("b", payloadB)
        cache.put("c", payloadC)
        assertEquals(3, cache.entryCount())
        assertEquals(12L, cache.byteCount())

        // 访问 a 刷新热点后写入 d，应淘汰最久未访问的 b
        assertNotNull(cache.get("a"))
        cache.put("d", payloadD)
        assertEquals(3, cache.entryCount())
        assertNull(cache.get("b"))
        assertNotNull(cache.get("a"))
        assertNotNull(cache.get("c"))
        assertNotNull(cache.get("d"))

        // 动态缩容到 2 条时立即按最久未访问淘汰
        cache.configure(maxEntries = 2, maxBytes = 12L)
        assertEquals(2, cache.entryCount())
        assertEquals(8L, cache.byteCount())

        // 离开页面调用 clear 彻底释放引用并恢复关闭状态
        cache.clear()
        assertEquals(0, cache.entryCount())
        assertEquals(0L, cache.byteCount())
        cache.put("after-clear", payloadA)
        assertEquals(0, cache.entryCount())
    }

    @Test
    fun hitsMemoryThenDiskWithoutDuplicateNetworkFetches() =
        runBlocking {
            val diskDir = tempFolder.newFolder("emoji_disk_cache")
            val diskCache =
                DiskCache
                    .Builder()
                    .directory(diskDir.toOkioPath())
                    .maxSizeBytes(4L * 1024L * 1024L)
                    .build()
            try {
                val volatileCache = VolatileRawBytesCache()
                volatileCache.configure(maxEntries = 108, maxBytes = 16L * 1024L * 1024L)
                val gifBytes = byteArrayOf(0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x02, 0x00)
                val networkHits = AtomicInteger(0)
                val fetcher =
                    SessionMediaByteFetcher {
                        networkHits.incrementAndGet()
                        SessionMediaFetchResult.Loaded(bytes = gifBytes, contentType = "image/gif")
                    }
                val source =
                    MediaSource.SessionPath(
                        path = "/api/webui/emoji/42/thumbnail",
                        query = listOf("original" to "true"),
                    )

                // 首次请求走网络并同时写入内存与磁盘缓存
                val first =
                    resolveSessionPathBytes(
                        data = source,
                        diskCache = diskCache,
                        fetcher = fetcher,
                        volatileBytesCache = volatileCache,
                    )
                assertEquals(DataSource.NETWORK, first.dataSource)
                assertEquals(1, networkHits.get())
                assertContentEquals(gifBytes, first.raw.bytes)

                // 页面内往回滚动：直接命中内存字节缓存，零网络与零磁盘 I/O
                val second =
                    resolveSessionPathBytes(
                        data = source,
                        diskCache = diskCache,
                        fetcher = fetcher,
                        volatileBytesCache = volatileCache,
                    )
                assertEquals(DataSource.MEMORY, second.dataSource)
                assertEquals(1, networkHits.get())
                assertContentEquals(gifBytes, second.raw.bytes)

                // 离开页面销毁内存字节缓存后再次进入：命中本地磁盘缓存且自动回填，仍不重发网络请求
                volatileCache.clear()
                volatileCache.configure(maxEntries = 108, maxBytes = 16L * 1024L * 1024L)
                val third =
                    resolveSessionPathBytes(
                        data = source,
                        diskCache = diskCache,
                        fetcher = fetcher,
                        volatileBytesCache = volatileCache,
                    )
                assertEquals(DataSource.DISK, third.dataSource)
                assertEquals(1, networkHits.get())
                assertEquals("image/gif", third.raw.contentType)
                assertContentEquals(gifBytes, third.raw.bytes)
                assertEquals(1, volatileCache.entryCount())
            } finally {
                diskCache.shutdown()
            }
        }
}
