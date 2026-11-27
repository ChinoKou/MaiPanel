package io.github.chinokou.maipanel.core.ui.media

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

/**
 * 语音消息播放器（基于 Android 原生 [MediaPlayer]，不引入第三方音频库）。
 *
 * 将内联音频字节写入应用缓存目录临时文件后播放，组件销毁时自动释放播放器与临时文件。
 */
@Composable
public fun MaiVoicePlayer(
    audioBytes: ByteArray,
    mimeType: String,
    modifier: Modifier = Modifier,
) {
    val context: Context = LocalContext.current
    val playerKey: Int = remember(audioBytes, mimeType) { audioBytes.contentHashCode() * 31 + mimeType.hashCode() }
    var isPlaying by remember(playerKey) { mutableStateOf(false) }
    var positionMs by remember(playerKey) { mutableIntStateOf(0) }
    var durationMs by remember(playerKey) { mutableIntStateOf(0) }
    var failed by remember(playerKey) { mutableStateOf(false) }
    var mediaPlayer by remember(playerKey) { mutableStateOf<MediaPlayer?>(null) }
    var tempFile by remember(playerKey) { mutableStateOf<File?>(null) }

    DisposableEffect(playerKey) {
        onDispose {
            runCatching { mediaPlayer?.stop() }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            tempFile?.delete()
            tempFile = null
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isPlaying) {
            val mp: MediaPlayer? = mediaPlayer
            if (mp == null) {
                isPlaying = false
                break
            }
            positionMs = runCatching { mp.currentPosition }.getOrDefault(positionMs)
            delay(VOICE_POLL_INTERVAL_MS)
        }
    }

    fun togglePlayback() {
        if (failed) return
        val current: MediaPlayer? = mediaPlayer
        if (current != null) {
            if (current.isPlaying) {
                current.pause()
                isPlaying = false
            } else {
                current.start()
                isPlaying = true
            }
            return
        }
        try {
            val ext: String = extensionForAudioMime(mimeType)
            val file: File = File.createTempFile("mai_voice_", ".$ext", context.cacheDir)
            file.writeBytes(audioBytes)
            tempFile = file
            val created = MediaPlayer()
            created.setDataSource(file.absolutePath)
            created.setOnCompletionListener {
                isPlaying = false
                positionMs = 0
            }
            created.setOnErrorListener { _, _, _ ->
                isPlaying = false
                failed = true
                true
            }
            created.prepare()
            durationMs = created.duration.coerceAtLeast(1)
            created.start()
            mediaPlayer = created
            isPlaying = true
        } catch (_: IOException) {
            failed = true
        } catch (_: IllegalStateException) {
            failed = true
        }
    }

    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.card,
        modifier = modifier,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.inline, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiCompactActionButton(
                icon = if (isPlaying) MaiIcons.Action.pause else MaiIcons.Action.play,
                contentDescription =
                    stringResource(
                        if (isPlaying) R.string.mai_voice_pause else R.string.mai_voice_play,
                    ),
                onClick = ::togglePlayback,
                tint = if (failed) MaiColor.danger else MaiColor.accent,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (failed) {
                    MaiText(
                        text = stringResource(R.string.mai_voice_failed),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Danger,
                    )
                } else {
                    val progress: Float =
                        if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaiColor.accent,
                        trackColor = MaiColor.border.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MaiText(
                            text = stringResource(R.string.mai_voice_label),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiText(
                            text =
                                if (durationMs > 0) {
                                    "${formatSeconds(positionMs)} / ${formatSeconds(durationMs)}"
                                } else {
                                    formatByteSize(audioBytes.size.toLong())
                                },
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }
        }
    }
}

private fun extensionForAudioMime(mimeType: String): String =
    when {
        mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
        mimeType.contains("ogg") || mimeType.contains("opus") -> "ogg"
        mimeType.contains("wav") -> "wav"
        mimeType.contains("mp4") || mimeType.contains("m4a") || mimeType.contains("aac") -> "m4a"
        else -> "bin"
    }

private fun formatSeconds(millis: Int): String {
    val totalSec: Int = (millis / 1000).coerceAtLeast(0)
    val min: Int = totalSec / 60
    val sec: Int = totalSec % 60
    return "$min:${sec.toString().padStart(2, '0')}"
}

private fun formatByteSize(bytes: Long): String =
    when {
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> "${bytes / 1024L}KB"
        else -> "${bytes / (1024L * 1024L)}MB"
    }

private const val VOICE_POLL_INTERVAL_MS: Long = 200L
