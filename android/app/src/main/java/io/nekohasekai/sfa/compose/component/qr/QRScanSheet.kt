package io.nekohasekai.sfa.compose.component.qr

import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.theme.KoneSerif
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanResult
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRScanSheet(onDismiss: () -> Unit, onScanResult: (QRScanResult) -> Unit, viewModel: QRScanViewModel = viewModel(), startWithImage: Boolean = false,
                @androidx.annotation.StringRes titleRes: Int = R.string.profile_add_scan_qr_code) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var settingsRequired by rememberSaveable { mutableStateOf(false) }
    val activity = androidx.activity.compose.LocalActivity.current
    val title = stringResource(titleRes)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        hasPermission = isGranted
        settingsRequired = !isGranted && activity != null &&
            !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.scanImage(uri) else viewModel.cancelImagePicker()
    }

    val chooseImage = {
        viewModel.pauseForImagePicker()
        try {
            imageLauncher.launch("image/*")
        } catch (_: ActivityNotFoundException) {
            viewModel.imagePickerUnavailable()
        }
    }

    DisposableEffect(viewModel) {
        viewModel.beginScanSession()
        onDispose { viewModel.endScanSession() }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var requestedSource by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startWithImage) {
        if (!requestedSource) {
            requestedSource = true
            if (startWithImage) chooseImage()
            else if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val motion = io.nekohasekai.sfa.compose.screen.dashboard.rememberMotionOn()
    val haptics = io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics()
    LaunchedEffect(uiState.result) {
        uiState.result?.let { result ->
            haptics.confirm()
            if (motion) kotlinx.coroutines.delay(155)
            viewModel.endScanSession()
            viewModel.clearResult()
            onScanResult(result)
        }
    }

    var showMenu by remember { mutableStateOf(false) }

    var zoomOpen by remember { mutableStateOf(false) }
    var cameraAttempt by remember { mutableStateOf(0) }
    ScannerWindow(title, hasPermission, onDismiss) { colors ->
        if (hasPermission) {
            key(cameraAttempt) {
                CameraPreview(Modifier.fillMaxSize(), viewModel, lifecycleOwner, uiState.result != null,
                    showGuide = uiState.cameraReady && uiState.errorMessage == null)
            }
        }
        val shade = if (hasPermission) Color.Black.copy(alpha = 0.73f) else colors.paper
        Column(Modifier.fillMaxSize()) {
            ScannerHeading(title, colors, onDismiss, shade) {
                if (hasPermission) {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.more_options),
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            if (uiState.cameraReady && uiState.maxZoomRatio > 1f) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.kone_finder_zoom)) }, onClick = {
                                    zoomOpen = !zoomOpen
                                    showMenu = false
                                })
                            }
                            DropdownMenuItem(
                                enabled = uiState.cameraReady && !uiState.isDecodingImage,
                                text = {
                                    Text(
                                        (if (uiState.useFrontCamera) "✓ " else "   ") +
                                            stringResource(R.string.profile_add_scan_use_front_camera),
                                    )
                                },
                                onClick = {
                                    viewModel.toggleFrontCamera(lifecycleOwner)
                                    showMenu = false
                                },
                            )
                            DropdownMenuItem(
                                enabled = uiState.cameraReady && uiState.hasFlashUnit && !uiState.isDecodingImage,
                                text = {
                                    Text(
                                        (if (uiState.torchEnabled) "✓ " else "   ") +
                                            stringResource(R.string.profile_add_scan_enable_torch),
                                    )
                                },
                                onClick = {
                                    viewModel.toggleTorch()
                                    showMenu = false
                                },
                            )
                            if (uiState.vendorAnalyzerAvailable) {
                                DropdownMenuItem(
                                    enabled = uiState.cameraReady && !uiState.isDecodingImage,
                                    text = {
                                        Text(
                                            (if (uiState.useVendorAnalyzer) "✓ " else "   ") +
                                                stringResource(R.string.profile_add_scan_use_vendor_analyzer),
                                        )
                                    },
                                    onClick = {
                                        viewModel.toggleVendorAnalyzer()
                                        showMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (zoomOpen && hasPermission && uiState.cameraReady && uiState.maxZoomRatio > 1f) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(shade).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val zoomOut = stringResource(R.string.kone_qr_zoom_out)
                    val zoomIn = stringResource(R.string.kone_qr_zoom_in)
                    TextButton(modifier = Modifier.semantics { contentDescription = zoomOut }, onClick = { viewModel.setZoomRatio(uiState.zoomRatio - 0.5f) }) { Text("−") }
                    Slider(
                        value = uiState.zoomRatio.coerceAtMost(uiState.maxZoomRatio.coerceAtMost(6f)),
                        onValueChange = viewModel::setZoomRatio,
                        enabled = !uiState.isDecodingImage,
                        valueRange = 1f..uiState.maxZoomRatio.coerceAtMost(6f),
                        modifier = Modifier.weight(1f),
                    )
                    Text(String.format(Locale.ROOT, "%.1f×", uiState.zoomRatio), style = MaterialTheme.typography.labelMedium)
                    TextButton(modifier = Modifier.semantics { contentDescription = zoomIn }, onClick = { viewModel.setZoomRatio((uiState.zoomRatio + 0.5f).coerceAtMost(6f)) }) { Text("＋") }
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                if (!hasPermission) {
                    Column(Modifier.align(Alignment.CenterStart).fillMaxWidth()
                        .verticalScroll(rememberScrollState()).padding(horizontal = 25.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.kone_scan_permission_title), color = colors.ink, adaptive = false,
                            fontFamily = KoneSerif, fontSize = 29.sp, lineHeight = 38.sp)
                        Text(stringResource(R.string.kone_scan_permission_note), color = colors.secondary,
                            adaptive = false, style = MaterialTheme.typography.bodyMedium)
                        val allow = stringResource(if (settingsRequired) R.string.knine_qr_open_permission_settings else R.string.knine_qr_allow_camera)
                        TextButton(onClick = {
                            if (settingsRequired) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                            else permissionLauncher.launch(Manifest.permission.CAMERA)
                        }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 10.dp)) {
                            Text(allow, color = colors.ink, adaptive = false, fontWeight = FontWeight.SemiBold,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                        }
                    }
                }
                if ((hasPermission && uiState.isLoading) || uiState.isDecodingImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(io.nekohasekai.sfa.compose.theme.wallpaperPanelColor(Color.Black.copy(alpha = 0.64f))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                            Text(if (uiState.isDecodingImage) stringResource(R.string.knine_qr_scanning_image) else stringResource(R.string.knine_qr_opening_camera), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (uiState.qrsMode) {
                    val progress = uiState.qrsProgress
                    if (progress != null && progress.second > 0) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (progress.first.toFloat() / progress.second).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                            color = Color.White, trackColor = Color.Black.copy(alpha = 0.35f),
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                if (hasPermission) Color.Black.copy(alpha = 0.16f) else colors.paper, shade,
            )))) {
                val failure = uiState.errorMessage
                if (failure != null) {
                    Text(failure, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = colors.ink,
                        adaptive = false, style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    if (failure != null) {
                        TextButton(onClick = {
                            viewModel.dismissError()
                            if (hasPermission && !uiState.cameraReady) cameraAttempt++
                        }) {
                            Text(stringResource(R.string.kone_scanner_retry), color = colors.ink, adaptive = false)
                        }
                        Spacer(Modifier.weight(1f))
                    } else if (hasPermission) Text(stringResource(when {
                        uiState.result != null -> R.string.kone_qr_read
                        uiState.qrsMode -> R.string.knine_qr_animated_hint
                        else -> R.string.kone_scan_aim
                    }),
                        color = colors.secondary, adaptive = false, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = 10.dp))
                    else Spacer(Modifier.weight(1f))
                    Row(Modifier.pressable(chooseImage, enabled = !uiState.isDecodingImage).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(19.dp), tint = colors.ink)
                        Text(stringResource(R.string.knine_qr_image), color = colors.ink, adaptive = false,
                            style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier = Modifier,
    viewModel: QRScanViewModel,
    lifecycleOwner: LifecycleOwner,
    recognized: Boolean,
    showGuide: Boolean,
) {
    val context = LocalContext.current
    val previewView = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }

    DisposableEffect(previewView, lifecycleOwner, viewModel) {
        val observer = Observer<PreviewView.StreamState> { state ->
            if (state == PreviewView.StreamState.STREAMING) viewModel.onPreviewStreamStateChanged(true)
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        viewModel.startCamera(lifecycleOwner, previewView)
        onDispose {
            previewView.previewStreamState.removeObserver(observer)
            viewModel.stopCamera()
        }
    }

    Box(modifier = modifier) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { previewView })

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!showGuide) return@Canvas
            val side = size.minDimension * if (recognized) 0.66f else 0.72f
            val rect = Rect(center.x - side / 2f, center.y - side / 2f, center.x + side / 2f, center.y + side / 2f)
            val mask = Color.Black.copy(alpha = 0.23f)
            drawRect(mask, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, rect.top))
            drawRect(mask, Offset(0f, rect.bottom), androidx.compose.ui.geometry.Size(size.width, size.height - rect.bottom))
            drawRect(mask, Offset(0f, rect.top), androidx.compose.ui.geometry.Size(rect.left, rect.height))
            drawRect(mask, Offset(rect.right, rect.top), androidx.compose.ui.geometry.Size(size.width - rect.right, rect.height))
            val edge = minOf(17.dp.toPx(), rect.width / 4f, rect.height / 4f)
            val tint = if (recognized) Color.White else Color.White.copy(alpha = 0.88f)
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x + dx * edge, y)
                    lineTo(x, y)
                    lineTo(x, y + dy * edge)
                }
                drawPath(path, Color.Black.copy(alpha = 0.5f), style = Stroke(2.7.dp.toPx()))
                drawPath(path, tint, style = Stroke(1.4.dp.toPx()))
            }
            corner(rect.left, rect.top, 1f, 1f)
            corner(rect.right, rect.top, -1f, 1f)
            corner(rect.left, rect.bottom, 1f, -1f)
            corner(rect.right, rect.bottom, -1f, -1f)

        }
    }
}
