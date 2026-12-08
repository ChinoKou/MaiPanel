package io.github.chinokou.maipanel.core.ui.media

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GalleryImageSaverTest {
    @Test
    fun sniffsGifPngJpegWebpMagicHeadersAndExtensions() {
        val gif89 = byteArrayOf(0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val webp =
            byteArrayOf(
                0x52,
                0x49,
                0x46,
                0x46,
                0x00,
                0x00,
                0x00,
                0x00,
                0x57,
                0x45,
                0x42,
                0x50,
            )

        assertEquals("image/gif", sniffImageMimeType(gif89))
        assertEquals("image/png", sniffImageMimeType(png))
        assertEquals("image/jpeg", sniffImageMimeType(jpeg))
        assertEquals("image/webp", sniffImageMimeType(webp))
        assertNull(sniffImageMimeType(byteArrayOf(0x00, 0x01)))

        assertEquals("gif", extensionForImageMime("image/gif; charset=binary"))
        assertEquals("webp", extensionForImageMime("image/webp"))
        assertEquals("jpg", extensionForImageMime("image/jpeg"))
        assertEquals("png", extensionForImageMime(null))
    }
}
