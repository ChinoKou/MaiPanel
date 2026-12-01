package io.github.chinokou.maipanel.platform.qr

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.scanner.QrScannerHost
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** 基于 CameraX 与 ZXing Core 的纯本地二维码扫描宿主。 */
internal class CameraXQrScannerHost : QrScannerHost {
    @Composable
    override fun Render(
        onScanned: (String) -> Unit,
        onDismiss: () -> Unit,
    ) {
        val context: Context = LocalContext.current
        var hasPermission: Boolean by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED,
            )
        }
        var requestedOnce: Boolean by remember { mutableStateOf(false) }
        val permissionLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                hasPermission = granted
                requestedOnce = true
            }
        LaunchedEffect(hasPermission) {
            if (!hasPermission && !requestedOnce) {
                requestedOnce = true
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        Dialog(
            onDismissRequest = onDismiss,
            properties =
                DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
            ) {
                if (hasPermission) {
                    CameraPreviewWithAnalyzer(
                        onScanned = onScanned,
                        modifier = Modifier.fillMaxSize(),
                    )
                    ScannerReticleOverlay(
                        accentColor = MaiColor.accent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiCard(
                            title = stringResource(R.string.qr_scanner_permission_title),
                            subtitle = stringResource(R.string.qr_scanner_permission_body),
                            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                MaiButton(
                                    text = stringResource(R.string.qr_scanner_close),
                                    onClick = onDismiss,
                                    style = MaiButtonStyle.Secondary,
                                    modifier = Modifier.weight(1f),
                                )
                                MaiButton(
                                    text = stringResource(R.string.qr_scanner_permission_grant),
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiIconButton(
                        icon = MaiIcons.Navigation.back,
                        contentDescription = stringResource(R.string.qr_scanner_close),
                        onClick = onDismiss,
                    )
                    MaiText(
                        text = stringResource(R.string.qr_scanner_title),
                        role = MaiTextRole.Subtitle,
                        tone = MaiTextTone.Content,
                    )
                }

                if (hasPermission) {
                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = MaiSpacing.page, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiText(
                            text = stringResource(R.string.qr_scanner_hint),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewWithAnalyzer(
    onScanned: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context: Context = LocalContext.current
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    val delivered = remember { AtomicBoolean(false) }
    val previewView: PreviewView =
        remember(context) {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }

    DisposableEffect(lifecycleOwner, previewView) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val analyzer =
            ZxingQrAnalyzer { decodedText ->
                if (delivered.compareAndSet(false, true)) {
                    mainExecutor.execute { onScanned(decodedText) }
                }
            }
        val listener =
            Runnable {
                val cameraProvider: ProcessCameraProvider = providerFuture.get()
                val preview: Preview =
                    Preview.Builder().build().also { useCase ->
                        useCase.surfaceProvider = previewView.surfaceProvider
                    }
                val resolutionSelector: ResolutionSelector =
                    ResolutionSelector
                        .Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        ).build()
                val analysis: ImageAnalysis =
                    ImageAnalysis
                        .Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { useCase ->
                            useCase.setAnalyzer(analysisExecutor, analyzer)
                        }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }
        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching {
                if (providerFuture.isDone) {
                    providerFuture.get().unbindAll()
                }
            }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

@Composable
private fun ScannerReticleOverlay(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val boxSize: Float = minOf(size.width, size.height) * 0.66f
        val left: Float = (size.width - boxSize) / 2f
        val top: Float = (size.height - boxSize) / 2f
        val cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        val cutoutPath =
            Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(left, top, left + boxSize, top + boxSize),
                        cornerRadius = cornerRadius,
                    ),
                )
            }
        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.56f))
        }
        val stroke: Float = 3.5.dp.toPx()
        val leg: Float = 26.dp.toPx()
        val right: Float = left + boxSize
        val bottom: Float = top + boxSize
        // 四角取景框指示线
        drawLine(accentColor, Offset(left, top + leg), Offset(left, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(left, top), Offset(left + leg, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right - leg, top), Offset(right, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right, top), Offset(right, top + leg), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(left, bottom - leg), Offset(left, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(left, bottom), Offset(left + leg, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right - leg, bottom), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right, bottom), Offset(right, bottom - leg), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private class ZxingQrAnalyzer(
    private val onDecoded: (String) -> Unit,
) : ImageAnalysis.Analyzer {
    private val reader: MultiFormatReader =
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                    DecodeHintType.CHARACTER_SET to "UTF-8",
                ),
            )
        }

    override fun analyze(image: ImageProxy) {
        try {
            val plane: ImageProxy.PlaneProxy = image.planes.firstOrNull() ?: return
            val width: Int = image.width
            val height: Int = image.height
            val yBytes: ByteArray = extractTightLuminance(plane.buffer, width, height, plane.rowStride)
            val source =
                PlanarYUVLuminanceSource(
                    yBytes,
                    width,
                    height,
                    0,
                    0,
                    width,
                    height,
                    false,
                )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val text: String? =
                try {
                    reader.decodeWithState(bitmap).text
                } catch (_: NotFoundException) {
                    null
                } finally {
                    reader.reset()
                }
            if (!text.isNullOrBlank()) {
                onDecoded(text)
            }
        } finally {
            image.close()
        }
    }

    private fun extractTightLuminance(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
    ): ByteArray {
        val dup: ByteBuffer = buffer.duplicate().apply { rewind() }
        if (rowStride == width && dup.remaining() >= width * height) {
            val tight = ByteArray(width * height)
            dup.get(tight)
            return tight
        }
        val out = ByteArray(width * height)
        val rowBuffer = ByteArray(rowStride)
        for (row in 0 until height) {
            val toRead: Int = minOf(rowStride, dup.remaining())
            if (toRead <= 0) break
            dup.get(rowBuffer, 0, toRead)
            val copyLen: Int = minOf(width, toRead)
            System.arraycopy(rowBuffer, 0, out, row * width, copyLen)
        }
        return out
    }
}
