package com.daddyssafety.kids.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.theme.SafetyColors
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrPairingScannerOverlay(
    onQrDecoded: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var showManualPaste by remember { mutableStateOf(false) }
    var manualCode by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafetyColors.NavyVoid)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scan Parent Pairing QR",
                style = MaterialTheme.typography.headlineSmall,
                color = SafetyColors.TextPrimary
            )
            SecondaryActionButton(
                text = "Close",
                onClick = onCancel,
                icon = Icons.Rounded.Close
            )
        }

        if (showManualPaste) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Paste Pairing Code",
                    style = MaterialTheme.typography.titleMedium,
                    color = SafetyColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "In Parent app → Children, tap 'Copy Pairing Code' below the QR and paste it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SafetyColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text("Pairing JSON Code") },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SafetyColors.ElectricBlue,
                        unfocusedBorderColor = SafetyColors.CharcoalStroke,
                        focusedTextColor = SafetyColors.TextPrimary,
                        unfocusedTextColor = SafetyColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Pair Using Code",
                    onClick = {
                        if (manualCode.isNotBlank()) onQrDecoded(manualCode.trim())
                    },
                    enabled = manualCode.isNotBlank(),
                    icon = Icons.Rounded.QrCode,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SecondaryActionButton(
                text = "Back to Camera Scanner",
                onClick = { showManualPaste = false },
                modifier = Modifier.fillMaxWidth()
            )
            return@Column
        }

        if (!hasCameraPermission) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = SafetyColors.CyberCyan,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Camera Permission Needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = SafetyColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Camera is used visibly only right now to scan the single-use pairing QR code from Daddy's Safety Parent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SafetyColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryActionButton(
                    text = "Allow Camera Access",
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    icon = Icons.Rounded.CameraAlt,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            val handled = remember { AtomicBoolean(false) }
            val executor = remember { Executors.newSingleThreadExecutor() }
            var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching { cameraProviderRef?.unbindAll() }
                    executor.shutdown()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, SafetyColors.ElectricBlue, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val provider = cameraProviderFuture.get()
                            cameraProviderRef = provider
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            @Suppress("DEPRECATION")
                            val analysis = ImageAnalysis.Builder()
                                .setTargetResolution(Size(1280, 960))
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { analyzer ->
                                    analyzer.setAnalyzer(executor) { imageProxy ->
                                        try {
                                            if (!handled.get()) {
                                                decodeQrFromProxy(imageProxy)?.let { text ->
                                                    if (handled.compareAndSet(false, true)) {
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            onQrDecoded(text)
                                                        }
                                                    }
                                                }
                                            }
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                }
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                // Visual targeting frame
                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .border(2.dp, SafetyColors.CyberCyan.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                )
            }

            Text(
                text = "Hold steady ~20 cm away and slightly dim the Parent phone screen to reduce glare.",
                style = MaterialTheme.typography.bodySmall,
                color = SafetyColors.TextSecondary
            )
        }

        SecondaryActionButton(
            text = "Paste Pairing Code Instead",
            onClick = { showManualPaste = true },
            icon = Icons.Rounded.QrCode,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Extracts Y-plane rows properly (respecting rowStride padding and pixelStride),
 * then tries ZXing QRCodeReader with TRY_HARDER + both Hybrid and GlobalHistogram binarizers,
 * plus 90-degree rotated buffer for portrait camera sensors.
 */
private fun decodeQrFromProxy(image: ImageProxy): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val buffer = plane.buffer.duplicate().apply { rewind() }

    val yData = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width && buffer.remaining() >= yData.size) {
        buffer.get(yData, 0, yData.size)
    } else {
        val rowBuffer = ByteArray(rowStride)
        for (y in 0 until height) {
            val remaining = buffer.remaining()
            if (remaining <= 0) break
            val bytesToRead = minOf(rowStride, remaining)
            buffer.get(rowBuffer, 0, bytesToRead)
            val dstOffset = y * width
            for (x in 0 until width) {
                val srcIdx = x * pixelStride
                if (srcIdx < bytesToRead) {
                    yData[dstOffset + x] = rowBuffer[srcIdx]
                }
            }
        }
    }

    val hints = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )
    val reader = QRCodeReader()

    fun tryDecode(data: ByteArray, w: Int, h: Int): String? {
        val source = PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false)
        val hybrid = BinaryBitmap(HybridBinarizer(source))
        runCatching { return reader.decode(hybrid, hints).text }
        reader.reset()
        val global = BinaryBitmap(GlobalHistogramBinarizer(source))
        runCatching { return reader.decode(global, hints).text }
        reader.reset()
        return null
    }

    // Try native orientation first.
    tryDecode(yData, width, height)?.let { return it }

    // Try 90-degree rotated luminance buffer (common on portrait sensors).
    val rotated = ByteArray(width * height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            rotated[x * height + (height - y - 1)] = yData[y * width + x]
        }
    }
    tryDecode(rotated, height, width)?.let { return it }

    return null
}
