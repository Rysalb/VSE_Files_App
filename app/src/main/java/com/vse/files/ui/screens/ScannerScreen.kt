package com.vse.files.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.vse.files.domain.DocumentQuad
import com.vse.files.domain.Point2D
import com.vse.files.domain.QuadGeometry
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.DarkStudioPalette
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max

private data class LiveFrameDetection(
    val result: QuadGeometry.QuadDetectionResult,
    val frameWidth: Int,
    val frameHeight: Int
)

private fun smoothQuadEma(prev: DocumentQuad, next: DocumentQuad, alpha: Float = 0.45f): DocumentQuad {
    fun lerpPt(a: Point2D, b: Point2D) = Point2D(
        x = (a.x + (b.x - a.x) * alpha).coerceIn(0f, 1f),
        y = (a.y + (b.y - a.y) * alpha).coerceIn(0f, 1f)
    )
    return DocumentQuad(
        topLeft = lerpPt(prev.topLeft, next.topLeft),
        topRight = lerpPt(prev.topRight, next.topRight),
        bottomRight = lerpPt(prev.bottomRight, next.bottomRight),
        bottomLeft = lerpPt(prev.bottomLeft, next.bottomLeft)
    )
}

@Composable
fun ScannerScreen(
    queuedPagesCount: Int,
    strings: AppStrings,
    defaultAutoEdge: Boolean = true,
    defaultShowGrid: Boolean = true,
    autoCaptureOnLock: Boolean = false,
    allocateOutputFile: () -> File,
    onCapturedImage: (Uri, Boolean) -> Unit,
    onImportImage: (Uri) -> Unit,
    onProceedToEdit: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportImage(uri)
    }

    var flashEnabled by rememberSaveable { mutableStateOf(false) }
    var showGrid by rememberSaveable { mutableStateOf(defaultShowGrid) }
    var autoEdge by rememberSaveable { mutableStateOf(defaultAutoEdge) }
    var batchCaptureMode by rememberSaveable { mutableStateOf(false) }
    var liveQuad by remember { mutableStateOf(DocumentQuad.DEFAULT_MARGIN) }
    var liveFrameW by remember { mutableIntStateOf(0) }
    var liveFrameH by remember { mutableIntStateOf(0) }
    var hasDetectedQuad by remember { mutableStateOf(false) }
    var autoCaptureCooldownUntil by remember { mutableLongStateOf(0L) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var boundPreview by remember { mutableStateOf<Preview?>(null) }
    var boundAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var boundUseCases by remember { mutableStateOf<List<UseCase>>(emptyList()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    var lastAnalyzeMs by remember { mutableLongStateOf(0L) }
    var stableLockFrames by remember { mutableIntStateOf(0) }
    val currentAutoEdge by rememberUpdatedState(autoEdge)
    val currentAutoCapture by rememberUpdatedState(autoCaptureOnLock)
    val currentIsCapturing by rememberUpdatedState(isCapturing)

    // Bind CameraX once per lifecycle/permission/view mount — post analysis state updates to main thread
    LaunchedEffect(lifecycleOwner, hasCameraPermission, previewViewRef) {
        val pv = previewViewRef
        if (!hasCameraPermission || pv == null) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                val initRot = pv.display?.rotation ?: Surface.ROTATION_0
                val preview = Preview.Builder()
                    .setTargetRotation(initRot)
                    .build().also {
                        it.setSurfaceProvider(pv.surfaceProvider)
                    }
                val capture = ImageCapture.Builder()
                    .setTargetRotation(initRot)
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setTargetRotation(initRot)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { ia ->
                        ia.setAnalyzer(analysisExecutor) { proxy ->
                            val now = System.currentTimeMillis()
                            if (currentAutoEdge && now - lastAnalyzeMs > 150L) {
                                lastAnalyzeMs = now
                                val frameDet = detectQuadFromImageProxy(proxy)
                                val det = frameDet.result
                                mainExecutor.execute {
                                    if (!currentAutoEdge) {
                                        stableLockFrames = 0
                                        hasDetectedQuad = false
                                    } else if (det.isDetected) {
                                        stableLockFrames += 1
                                        liveFrameW = frameDet.frameWidth
                                        liveFrameH = frameDet.frameHeight
                                        liveQuad = if (hasDetectedQuad) {
                                            smoothQuadEma(liveQuad, det.quad, alpha = 0.45f)
                                        } else {
                                            det.quad
                                        }
                                        if (stableLockFrames >= 2) {
                                            hasDetectedQuad = true
                                        }
                                    } else {
                                        stableLockFrames = 0
                                        hasDetectedQuad = false
                                    }
                                }
                            }
                            proxy.close()
                        }
                    }

                provider.unbindAll()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                val useCases = listOf(preview, capture, analysis)
                val cam = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    capture,
                    analysis
                )
                boundProvider = provider
                boundUseCases = useCases
                boundPreview = preview
                boundAnalysis = analysis
                cameraRef = cam
                imageCaptureRef = capture
            }.onFailure { err ->
                cameraError = err.message ?: "Camera unavailable"
            }
        }, mainExecutor)
    }

    LaunchedEffect(isLandscape, boundPreview, imageCaptureRef, boundAnalysis, previewViewRef) {
        val rot = previewViewRef?.display?.rotation ?: return@LaunchedEffect
        boundPreview?.targetRotation = rot
        imageCaptureRef?.targetRotation = rot
        boundAnalysis?.targetRotation = rot
    }

    DisposableEffect(context, previewViewRef, boundPreview, imageCaptureRef, boundAnalysis) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                val rot = previewViewRef?.display?.rotation ?: return
                boundPreview?.targetRotation = rot
                imageCaptureRef?.targetRotation = rot
                boundAnalysis?.targetRotation = rot
            }
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            dm?.unregisterDisplayListener(listener)
        }
    }

    LaunchedEffect(flashEnabled, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(flashEnabled)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                val cases = boundUseCases
                if (cases.isNotEmpty()) {
                    boundProvider?.unbind(*cases.toTypedArray())
                }
            }
            analysisExecutor.shutdown()
        }
    }

    val studioBg = DarkStudioPalette.bg
    val studioSurface = DarkStudioPalette.panel
    val studioInk = DarkStudioPalette.ink
    val studioFillAccent = DarkStudioPalette.accent
    val studioAccent = DarkStudioPalette.accentInk
    val edgeLockCyan = Color(0xFF22D3EE)

    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.84f else 1f,
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "shutter_scale"
    )

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            kotlinx.coroutines.delay(80L)
            showShutterFlash = false
        }
    }

    val triggerCapture: () -> Unit = {
        val capture = imageCaptureRef
        if (capture != null && hasCameraPermission && !isCapturing) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            showShutterFlash = true
            isCapturing = true
            val outFile = allocateOutputFile()
            val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
            capture.takePicture(
                opts,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        isCapturing = false
                        onCapturedImage(Uri.fromFile(outFile), !batchCaptureMode)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isCapturing = false
                        showShutterFlash = false
                        cameraError = exception.message ?: "Capture failed"
                    }
                }
            )
        }
    }

    // Optional Auto-Capture when edges stay locked steadily
    LaunchedEffect(hasDetectedQuad, stableLockFrames, currentAutoCapture, currentIsCapturing) {
        if (currentAutoCapture && hasDetectedQuad && stableLockFrames >= 7 &&
            !currentIsCapturing && imageCaptureRef != null &&
            System.currentTimeMillis() > autoCaptureCooldownUntil
        ) {
            autoCaptureCooldownUntil = System.currentTimeMillis() + 2500L
            stableLockFrames = 0
            triggerCapture()
        }
    }

    @Composable
    fun ViewfinderPane(modifier: Modifier) {
        Box(
            modifier = modifier
                .clipToBounds()
        ) {
            if (hasCameraPermission && cameraError == null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewRef = this
                        }
                    }
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    if (showGrid) {
                        val gridColor = Color.White.copy(alpha = 0.22f)
                        val gridStroke = 0.6.dp.toPx()
                        for (i in 1..2) {
                            val x = w * (i / 3f)
                            val y = h * (i / 3f)
                            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = gridStroke)
                            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = gridStroke)
                        }
                    }
                    if (autoEdge) {
                        val guideTop = if (isLandscape) 0.24f else 0.22f
                        val guideBottom = if (isLandscape) 0.84f else 0.86f
                        // Map normalized quad through PreviewView.ScaleType.FILL_CENTER crop transform
                        fun mapToView(pt: Point2D): Offset {
                            return if (liveFrameW > 0 && liveFrameH > 0) {
                                val fillScale = max(w / liveFrameW.toFloat(), h / liveFrameH.toFloat())
                                val drawnW = liveFrameW.toFloat() * fillScale
                                val drawnH = liveFrameH.toFloat() * fillScale
                                val offX = (w - drawnW) * 0.5f
                                val offY = (h - drawnH) * 0.5f
                                Offset(
                                    x = (offX + pt.x * drawnW).coerceIn(2f, w - 2f),
                                    y = (offY + pt.y * drawnH).coerceIn(2f, h - 2f)
                                )
                            } else {
                                Offset(pt.x * w, pt.y * h)
                            }
                        }
                        val tl = if (hasDetectedQuad) mapToView(liveQuad.topLeft) else Offset(0.08f * w, guideTop * h)
                        val tr = if (hasDetectedQuad) mapToView(liveQuad.topRight) else Offset(0.92f * w, guideTop * h)
                        val br = if (hasDetectedQuad) mapToView(liveQuad.bottomRight) else Offset(0.92f * w, guideBottom * h)
                        val bl = if (hasDetectedQuad) mapToView(liveQuad.bottomLeft) else Offset(0.08f * w, guideBottom * h)
                        val path = Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }
                        if (hasDetectedQuad) {
                            drawPath(path, color = edgeLockCyan.copy(alpha = 0.14f))
                            drawPath(path, color = edgeLockCyan, style = Stroke(width = 2.6.dp.toPx()))
                            val dotR = 5.5.dp.toPx()
                            listOf(tl, tr, br, bl).forEach { corner ->
                                drawCircle(color = edgeLockCyan, radius = dotR, center = corner)
                                drawCircle(color = Color.White, radius = dotR, center = corner, style = Stroke(width = 1.6.dp.toPx()))
                            }
                        } else {
                            drawPath(
                                path,
                                color = Color.White.copy(alpha = 0.34f),
                                style = Stroke(
                                    width = 1.1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                                )
                            )
                        }
                    }
                    // Subtle top and bottom lens scrims keep dark studio chrome crisp over bright rooms
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.22f to Color.Transparent
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.82f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.42f)
                        )
                    )
                }

                AnimatedVisibility(
                    visible = showShutterFlash,
                    enter = fadeIn(tween(30)),
                    exit = fadeOut(tween(90))
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.55f)))
                }

                if (autoEdge) {
                    AnimatedContent(
                        targetState = hasDetectedQuad,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        contentAlignment = Alignment.Center,
                        label = "edge_status_pill",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(if (isLandscape) Modifier.navigationBarsPadding() else Modifier)
                            .padding(bottom = 14.dp)
                    ) { locked ->
                        Surface(
                            color = if (locked) Color(0xFF0E7490).copy(alpha = 0.92f) else studioBg.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (locked) edgeLockCyan.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.18f))
                        ) {
                            Text(
                                text = if (locked) {
                                    if (autoCaptureOnLock && stableLockFrames in 2..6) {
                                        "${strings.edgesLocked} · ${(7 - stableLockFrames).coerceAtLeast(1)}"
                                    } else {
                                        strings.edgesLocked
                                    }
                                } else {
                                    strings.edgesSearching
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = studioSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF2E333D))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = cameraError ?: strings.cameraPermissionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = studioInk
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = strings.cameraPermissionBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFA0A5AE)
                            )
                            Spacer(Modifier.height(18.dp))
                            if (cameraError == null) {
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = studioFillAccent, contentColor = Color.White)
                                ) {
                                    Text(strings.grantPermission, color = Color.White)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    border = BorderStroke(1.dp, Color(0xFF3F4552))
                                ) {
                                    Text(strings.openSettings, color = studioInk)
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            OutlinedButton(
                                onClick = { galleryLauncher.launch(arrayOf("image/*")) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                border = BorderStroke(1.dp, studioAccent)
                            ) {
                                Icon(VseIcons.PhotoLibrary, null, tint = studioAccent)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.importPhoto, color = studioInk)
                            }
                        }
                    }
                }
            }

            val isCompactTop = !isLandscape && LocalConfiguration.current.screenWidthDp < 440
            // Top bar anchored cleanly; narrow portrait (<400dp) moves Single|Batch onto slim row 2 so labels never clip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                @Composable
                fun ModeTogglePill() {
                    Surface(
                        color = studioBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(false to strings.singleShot, true to strings.batchMode).forEach { (isBatch, label) ->
                                val selected = batchCaptureMode == isBatch
                                val segBg by animateColorAsState(
                                    targetValue = if (selected) studioFillAccent else Color.Transparent,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "mode_seg_bg"
                                )
                                val segText by animateColorAsState(
                                    targetValue = if (selected) Color.White else studioInk.copy(alpha = 0.78f),
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "mode_seg_text"
                                )
                                Surface(
                                    color = segBg,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            batchCaptureMode = isBatch
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = segText,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .background(studioBg.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(VseIcons.ArrowBack, strings.back, tint = studioInk)
                    }

                    if (!isCompactTop) {
                        Box(modifier = Modifier.align(Alignment.Center)) {
                            ModeTogglePill()
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { flashEnabled = !flashEnabled },
                            modifier = Modifier
                                .size(48.dp)
                                .background(studioBg.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (flashEnabled) VseIcons.FlashOn else VseIcons.FlashOff,
                                contentDescription = if (flashEnabled) strings.flashOn else strings.flashOff,
                                tint = if (flashEnabled) studioAccent else studioInk
                            )
                        }
                        IconButton(
                            onClick = { showGrid = !showGrid },
                            modifier = Modifier
                                .size(48.dp)
                                .background(studioBg.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (showGrid) VseIcons.GridOn else VseIcons.GridOff,
                                contentDescription = if (showGrid) strings.gridOn else strings.gridOff,
                                tint = if (showGrid) studioAccent else studioInk
                            )
                        }
                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                autoEdge = !autoEdge
                                if (!autoEdge) {
                                    stableLockFrames = 0
                                    hasDetectedQuad = false
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(studioBg.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(
                                imageVector = VseIcons.AutoEdge,
                                contentDescription = strings.autoEdgeOn,
                                tint = if (autoEdge) studioAccent else studioInk
                            )
                        }
                    }
                }

                if (isCompactTop) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ModeTogglePill()
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBg)
                .displayCutoutPadding()
        ) {
            ViewfinderPane(modifier = Modifier.weight(1f).fillMaxHeight())
            Surface(
                modifier = Modifier.fillMaxHeight().width(116.dp),
                color = studioBg
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(vertical = 20.dp, horizontal = 10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { galleryLauncher.launch(arrayOf("image/*")) }
                            .padding(8.dp)
                    ) {
                        Icon(VseIcons.PhotoLibrary, strings.importPhoto, tint = studioInk, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(strings.importPhoto, style = MaterialTheme.typography.labelMedium, color = studioInk)
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(68.dp)
                            .semantics {
                                contentDescription = strings.capture
                                role = Role.Button
                            }
                            .graphicsLayer(scaleX = shutterScale, scaleY = shutterScale)
                            .border(3.dp, Color.White, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .alpha(if (isCapturing) 0.7f else 1f)
                            .background(if (isCapturing) studioFillAccent else Color.White)
                            .clickable(
                                enabled = hasCameraPermission && !isCapturing && imageCaptureRef != null,
                                onClickLabel = strings.capture,
                                role = Role.Button,
                                onClick = triggerCapture
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (queuedPagesCount > 0) {
                        Button(
                            onClick = onProceedToEdit,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = studioFillAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .height(48.dp)
                        ) {
                            Text("${strings.reviewQueue} ($queuedPagesCount)")
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBg)
        ) {
            ViewfinderPane(modifier = Modifier.weight(1f).fillMaxWidth())

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = studioBg
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { galleryLauncher.launch(arrayOf("image/*")) }
                            .padding(8.dp)
                    ) {
                        Icon(VseIcons.PhotoLibrary, strings.importPhoto, tint = studioInk, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(strings.importPhoto, style = MaterialTheme.typography.labelMedium, color = studioInk)
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                            .semantics {
                                contentDescription = strings.capture
                                role = Role.Button
                            }
                            .graphicsLayer(scaleX = shutterScale, scaleY = shutterScale)
                            .border(3.dp, Color.White, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .alpha(if (isCapturing) 0.7f else 1f)
                            .background(if (isCapturing) studioFillAccent else Color.White)
                            .clickable(
                                enabled = hasCameraPermission && !isCapturing && imageCaptureRef != null,
                                onClickLabel = strings.capture,
                                role = Role.Button,
                                onClick = triggerCapture
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    if (queuedPagesCount > 0) {
                        Button(
                            onClick = onProceedToEdit,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = studioFillAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .height(48.dp)
                        ) {
                            Icon(VseIcons.Check, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${strings.reviewQueue} ($queuedPagesCount)")
                        }
                    }
                }
            }
        }
    }
}

private fun detectQuadFromImageProxy(proxy: ImageProxy): LiveFrameDetection {
    val fallback = LiveFrameDetection(
        result = QuadGeometry.QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false),
        frameWidth = 0,
        frameHeight = 0
    )
    return runCatching {
        val plane = proxy.planes.firstOrNull() ?: return fallback
        val w = proxy.width
        val h = proxy.height
        val rot = proxy.imageInfo.rotationDegrees
        val step = (maxOf(w, h) / 180).coerceAtLeast(1)
        val rawW = (w / step).coerceAtLeast(16)
        val rawH = (h / step).coerceAtLeast(16)
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val outW = if (rot == 90 || rot == 270) rawH else rawW
        val outH = if (rot == 90 || rot == 270) rawW else rawH
        val luma = FloatArray(outW * outH)

        for (y in 0 until rawH) {
            val srcY = (y * step).coerceAtMost(h - 1)
            for (x in 0 until rawW) {
                val srcX = (x * step).coerceAtMost(w - 1)
                val idx = srcY * rowStride + srcX * pixelStride
                val v = if (idx in 0 until buf.limit()) (buf.get(idx).toInt() and 0xFF).toFloat() else 0f
                val (dx, dy) = when (rot) {
                    90 -> (rawH - 1 - y) to x
                    180 -> (rawW - 1 - x) to (rawH - 1 - y)
                    270 -> y to (rawW - 1 - x)
                    else -> x to y
                }
                luma[dy * outW + dx] = v
            }
        }
        LiveFrameDetection(
            result = QuadGeometry.detectDocumentQuadWithConfidence(luma, outW, outH),
            frameWidth = outW,
            frameHeight = outH
        )
    }.getOrDefault(fallback)
}
