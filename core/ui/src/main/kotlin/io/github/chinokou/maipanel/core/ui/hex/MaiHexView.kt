package io.github.chinokou.maipanel.core.ui.hex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import java.util.Locale

/**
 * 十六进制查看（docs/ARCHITECTURE.md §7.4 第 2 条、§11.5）。
 *
 * 每行 16 字节：起始位置、十六进制与 ASCII；按行生成，大响应体不会一次拼成整段文字。
 *
 * @param bytes 原始字节。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiHexView(
    bytes: ByteArray,
    modifier: Modifier = Modifier,
) {
    if (bytes.isEmpty()) {
        MaiText(
            text = stringResource(R.string.mai_hex_empty),
            role = MaiTextRole.Body,
            modifier = modifier,
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = MaiSpacing.inline),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        items(count = rowCount(bytes.size)) { row ->
            MaiText(text = hexDumpRow(bytes = bytes, row = row), role = MaiTextRole.Code)
        }
    }
}

/**
 * 把字节格式化为十六进制文本，每行 16 字节；复制十六进制时由调用方使用。
 *
 * 与 [MaiHexView] 的每行格式相同，页面不需要另写一份格式化规则。
 */
public fun hexDumpText(bytes: ByteArray): String {
    if (bytes.isEmpty()) {
        return ""
    }
    return (0 until rowCount(bytes.size)).joinToString(separator = "\n") { row ->
        hexDumpRow(bytes = bytes, row = row)
    }
}

/** 每行字节数。 */
internal const val HEX_BYTES_PER_ROW: Int = 16

/** 十六进制列宽：16 个字节各占两个字符，字节之间一个空格。 */
private const val HEX_COLUMN_WIDTH: Int = HEX_BYTES_PER_ROW * 3 - 1

/** 起始位置列宽：八位十六进制。 */
private const val OFFSET_FORMAT: String = "%08X"

/** 行内容的格式：起始位置、十六进制列与固定宽度的 ASCII 列。 */
private const val ROW_FORMAT: String = "$OFFSET_FORMAT  %-${HEX_COLUMN_WIDTH}s  %-${HEX_BYTES_PER_ROW}s"

private fun rowCount(size: Int): Int = (size + HEX_BYTES_PER_ROW - 1) / HEX_BYTES_PER_ROW

private fun hexDumpRow(
    bytes: ByteArray,
    row: Int,
): String {
    val start: Int = row * HEX_BYTES_PER_ROW
    val end: Int = minOf(start + HEX_BYTES_PER_ROW, bytes.size)
    val hex: String =
        (start until end).joinToString(separator = " ") { index ->
            String.format(Locale.ROOT, "%02X", bytes[index].toInt() and BYTE_MASK)
        }
    val ascii: String =
        (start until end).joinToString(separator = "") { index ->
            val value: Int = bytes[index].toInt() and BYTE_MASK
            if (value in PRINTABLE_MIN..PRINTABLE_MAX) value.toChar().toString() else "."
        }
    return String.format(Locale.ROOT, ROW_FORMAT, start, hex, ascii)
}

/** 字节转无符号整数时的掩码。 */
private const val BYTE_MASK: Int = 0xFF

/** 可打印 ASCII 的下界（空格）。 */
private const val PRINTABLE_MIN: Int = 0x20

/** 可打印 ASCII 的上界（`~`）。 */
private const val PRINTABLE_MAX: Int = 0x7E

@MaiPreviews
@Composable
private fun MaiHexViewPreview() {
    MaiPreviewSurface {
        MaiHexView(
            bytes =
                byteArrayOf(
                    0x4D,
                    0x61,
                    0x69,
                    0x50,
                    0x61,
                    0x6E,
                    0x65,
                    0x6C,
                    0x00,
                    0x7F,
                    0x80.toByte(),
                    0xFE.toByte(),
                    0xFF.toByte(),
                    0x20,
                    0x0A,
                    0x09,
                    0x31,
                    0x32,
                    0x33,
                    0x34,
                ),
        )
    }
}

@MaiPreviews
@Composable
private fun MaiHexViewEmptyPreview() {
    MaiPreviewSurface {
        MaiHexView(bytes = byteArrayOf())
    }
}
