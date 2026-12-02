package io.nekohasekai.sfa.compose.component.qr

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanResult
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanUiState
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanViewModel
import io.nekohasekai.sfa.compose.theme.KoneSerif
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay

@Composable
fun QRScanSheet(
    onDismiss: () -> Unit,
    onScanResult: (QRScanResult) -> Unit,
    viewModel: QRScanViewModel = viewModel(),
    startWithImage: Boolean = false,
    @StringRes titleRes: Int = R.string.profile_add_scan_qr_code,
    reviewNodeBatches: Boolean = false,
    saveSingleNode: Boolean = false,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val owner = LocalLifecycleOwner.current
    val sheetId = rememberSaveable { UUID.randomUUID().toString() }
    val state by viewModel.uiState.collectAsState()
    val currentResult = state.result.takeIf { state.sheetId == sheetId }
    val batch = (currentResult as? QRScanResult.NodeBatch)?.takeIf { reviewNodeBatches }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var settingsRequired by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        settingsRequired = !granted && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) {
            viewModel.cancelImagePicker()
            if (startWithImage) onDismiss()
        } else viewModel.scanImage(uri)
    }
    fun chooseImage() {
        if (!viewModel.pauseForImagePicker()) return
        try {
            picker.launch("image/*")
        } catch (_: ActivityNotFoundException) {
            viewModel.imagePickerUnavailable()
        }
    }
    DisposableEffect(viewModel, sheetId, activity) {
        viewModel.beginScanSession(sheetId)
        onDispose { viewModel.endScanSession(sheetId, retainResult = activity?.isChangingConfigurations == true) }
    }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var sourceRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sheetId) {
        if (!sourceRequested) {
            sourceRequested = true
            if (startWithImage) chooseImage()
            else if (!permission) request.launch(Manifest.permission.CAMERA)
        }
    }

    val haptics = rememberHaptics()
    val deliver by rememberUpdatedState(onScanResult)
    LaunchedEffect(sheetId, currentResult) {
        val result = currentResult ?: return@LaunchedEffect
        if (batch != null) return@LaunchedEffect
        if (result is QRScanResult.NodeLink && saveSingleNode) {
            viewModel.saveScannedNodes(sheetId)
        } else {
            haptics.confirm()
            viewModel.clearResult()
            deliver(result)
        }
    }

    if (batch != null) {
        val title = stringResource(R.string.knine_import_nodes_title)
        ScannerWindow(title, camera = false, onDismiss) { colors ->
            NodeBatchReview(batch, state.savingNodes, state.errorMessage, colors, onDismiss) {
                viewModel.saveScannedNodes(sheetId, it)
            }
        }
        return
    }

    val live = permission && !startWithImage && state.sheetId == sheetId && !state.savingNodes
    val title = stringResource(if (startWithImage) R.string.kone_scan_album_title else titleRes)
    var cameraAttempt by remember { mutableIntStateOf(0) }
    var zoomOpen by rememberSaveable { mutableStateOf(false) }
    val needsPermission = !startWithImage && !permission
    val sourceError = state.errorMessage?.takeIf { startWithImage || !state.cameraReady }
    val chooseSource = !state.savingNodes && !state.isDecodingImage && (needsPermission || sourceError != null)
    fun retryCamera() {
        viewModel.dismissError()
        cameraAttempt++
    }
    ScannerWindow(title, camera = !startWithImage && permission, onDismiss) { colors ->
        if (live) {
            key(cameraAttempt) {
                CameraPreview(viewModel, owner,
                    showGuide = state.cameraReady && state.errorMessage == null && !state.isDecodingImage)
            }
        }
        val shade = if (live && !chooseSource) Color.Black.copy(alpha = 0.76f) else colors.paper
        Column(Modifier.fillMaxSize()) {
            ScannerHeading(title, colors, onDismiss, shade) {
                if (live && !chooseSource) CameraActions(state, viewModel, owner) { zoomOpen = !zoomOpen }
            }
            if (live && zoomOpen && state.cameraReady && state.maxZoomRatio > 1f) {
                ZoomControl(state, viewModel::setZoomRatio, Modifier.fillMaxWidth().background(shade))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.savingNodes || state.isDecodingImage || (live && state.isLoading && state.errorMessage == null) -> {
                        val status = stringResource(when {
                            state.savingNodes -> R.string.kone_scan_saving
                            state.isDecodingImage -> R.string.knine_qr_scanning_image
                            else -> R.string.knine_qr_opening_camera
                        })
                        Column(Modifier.align(Alignment.Center).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = colors.ink, strokeWidth = 2.dp)
                            Text(status, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                        }
                    }
                    chooseSource -> {
                        val album = stringResource(R.string.kone_scan_from_album)
                        val permissionLabel = stringResource(if (settingsRequired) R.string.knine_qr_open_permission_settings else R.string.knine_qr_allow_camera)
                        val retry = stringResource(R.string.kone_scanner_retry)
                        val allowCamera: () -> Unit = {
                            if (settingsRequired) {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                            } else request.launch(Manifest.permission.CAMERA)
                        }
                        ScanSourceChoices(
                            note = sourceError ?: stringResource(R.string.kone_scan_permission_title),
                            primary = if (needsPermission) permissionLabel else album,
                            onPrimary = if (needsPermission) allowCamera else ::chooseImage,
                            secondary = when { needsPermission -> album; !startWithImage -> retry; else -> null },
                            onSecondary = if (needsPermission) ::chooseImage else ::retryCamera,
                            colors = colors,
                            modifier = Modifier.align(Alignment.Center).fillMaxWidth().background(colors.paper),
                        )
                    }
                }
                val progress = state.qrsProgress
                if (state.qrsMode && progress != null && progress.second > 0) {
                    LinearProgressIndicator(progress = { (progress.first.toFloat() / progress.second).coerceIn(0f, 1f) },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        color = colors.ink, trackColor = colors.ink.copy(alpha = 0.25f))
                }
            }
            if (!chooseSource) Column(Modifier.fillMaxWidth().scannerScrim(shade, top = false)) {
                state.errorMessage?.let { error ->
                    Text(error, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.errorMessage != null && !startWithImage) {
                        TextButton(onClick = {
                            viewModel.dismissError()
                            if (permission && !state.cameraReady) cameraAttempt++
                        }) { Text(stringResource(R.string.kone_scanner_retry)) }
                    } else if (live && !state.isLoading) {
                        Text(stringResource(if (state.qrsMode) R.string.knine_qr_animated_hint else R.string.kone_scan_aim),
                            Modifier.weight(1f).padding(start = 4.dp), color = colors.ink, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!live || state.isLoading || state.errorMessage != null) Spacer(Modifier.weight(1f))
                    if (live && state.zoomRatio > 1.02f && !zoomOpen) {
                        val reset = stringResource(R.string.kone_scan_zoom_reset)
                        TextButton(onClick = { viewModel.setZoomRatio(1f) }, modifier = Modifier.semantics { contentDescription = reset }) {
                            Text(String.format(Locale.ROOT, "%.1f×", state.zoomRatio), color = colors.ink)
                        }
                    }
                    Row(Modifier.pressable(::chooseImage, enabled = !state.savingNodes && !state.isDecodingImage).heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(19.dp), tint = colors.ink)
                        Text(stringResource(if (startWithImage) R.string.kone_scan_choose_image else R.string.knine_qr_image),
                            style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanSourceChoices(
    note: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String?,
    onSecondary: () -> Unit,
    colors: ScannerColors,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 18.dp)) {
            Text(note, style = MaterialTheme.typography.bodyMedium, color = colors.secondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).pressable(onPrimary),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(primary, Modifier.weight(1f), fontFamily = KoneSerif, fontSize = 32.sp,
                    lineHeight = 40.sp, color = colors.ink)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(22.dp), tint = colors.ink)
            }
            if (secondary != null) {
                Box(Modifier.heightIn(min = 48.dp).pressable(onSecondary), contentAlignment = Alignment.CenterStart) {
                    Text(secondary, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun CameraActions(state: QRScanUiState, viewModel: QRScanViewModel, owner: LifecycleOwner, onZoom: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val enabled = state.cameraReady && !state.isDecodingImage
    if (state.hasFlashUnit) {
        IconToggleButton(checked = state.torchEnabled, enabled = enabled, onCheckedChange = { viewModel.toggleTorch() }) {
            Icon(if (state.torchEnabled) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                stringResource(if (state.torchEnabled) R.string.kone_scan_torch_off else R.string.kone_scan_torch_on))
        }
    }
    if (!state.canSwitchCamera && state.maxZoomRatio <= 1f && !state.vendorAnalyzerAvailable) return
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.more_options)) }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            if (state.maxZoomRatio > 1f) DropdownMenuItem(text = { Text(stringResource(R.string.kone_finder_zoom)) },
                enabled = enabled, onClick = { menu = false; onZoom() })
            if (state.canSwitchCamera) DropdownMenuItem(text = { Text(stringResource(R.string.profile_add_scan_use_front_camera)) },
                trailingIcon = { if (state.useFrontCamera) Icon(Icons.Default.Check, null, Modifier.size(18.dp)) },
                enabled = enabled, onClick = { menu = false; viewModel.toggleFrontCamera(owner) })
            if (state.vendorAnalyzerAvailable) DropdownMenuItem(text = { Text(stringResource(R.string.profile_add_scan_use_vendor_analyzer)) },
                trailingIcon = { if (state.useVendorAnalyzer) Icon(Icons.Default.Check, null, Modifier.size(18.dp)) },
                enabled = enabled, onClick = { menu = false; viewModel.toggleVendorAnalyzer() })
        }
    }
}

@Composable
private fun ZoomControl(state: QRScanUiState, change: (Float) -> Unit, modifier: Modifier) {
    val max = state.maxZoomRatio.coerceAtMost(6f)
    val out = stringResource(R.string.kone_qr_zoom_out)
    val zoomIn = stringResource(R.string.kone_qr_zoom_in)
    Row(modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { change(state.zoomRatio - 0.5f) }, enabled = state.zoomRatio > 1f,
            modifier = Modifier.semantics { contentDescription = out }) { Text("−") }
        Slider(value = state.zoomRatio.coerceIn(1f, max), onValueChange = change, valueRange = 1f..max, modifier = Modifier.weight(1f))
        Text(String.format(Locale.ROOT, "%.1f×", state.zoomRatio), style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = { change((state.zoomRatio + 0.5f).coerceAtMost(max)) }, enabled = state.zoomRatio < max,
            modifier = Modifier.semantics { contentDescription = zoomIn }) { Text("+") }
    }
}

@Composable
private fun CameraPreview(viewModel: QRScanViewModel, owner: LifecycleOwner, showGuide: Boolean) {
    val context = LocalContext.current
    val preview = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    var focusAt by remember { mutableStateOf<Offset?>(null) }
    var requests by remember { mutableIntStateOf(0) }
    LaunchedEffect(requests) { if (focusAt != null) { delay(600); focusAt = null } }
    DisposableEffect(preview, owner, viewModel) {
        val observer = Observer<PreviewView.StreamState> { state ->
            if (state == PreviewView.StreamState.STREAMING) viewModel.onPreviewStreamStateChanged(true)
        }
        preview.previewStreamState.observe(owner, observer)
        viewModel.startCamera(owner, preview)
        onDispose {
            preview.previewStreamState.removeObserver(observer)
            viewModel.stopCamera()
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { preview })
        Canvas(Modifier.fillMaxSize().pointerInput(preview, showGuide) {
            if (showGuide) detectTapGestures { at ->
                if (viewModel.focusAt(preview.meteringPointFactory.createPoint(at.x, at.y))) {
                    focusAt = at
                    requests++
                }
            }
        }.pointerInput(viewModel, showGuide) {
            if (showGuide) detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) viewModel.pinchZoom(zoom) }
        }) {
            if (!showGuide) return@Canvas
            val side = size.minDimension * 0.72f
            val rect = Rect(center, side / 2f)
            val mask = Color.Black.copy(alpha = 0.21f)
            drawRect(mask, Offset.Zero, Size(size.width, rect.top))
            drawRect(mask, Offset(0f, rect.bottom), Size(size.width, size.height - rect.bottom))
            drawRect(mask, Offset(0f, rect.top), Size(rect.left, rect.height))
            drawRect(mask, Offset(rect.right, rect.top), Size(size.width - rect.right, rect.height))
            corners(rect, minOf(16.dp.toPx(), side / 5f))
            focusAt?.let { corners(Rect(it, 15.dp.toPx()), 5.dp.toPx()) }
        }
    }
}

private fun DrawScope.corners(rect: Rect, arm: Float) {
    val path = Path()
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        path.moveTo(x + dx * arm, y)
        path.lineTo(x, y)
        path.lineTo(x, y + dy * arm)
    }
    corner(rect.left, rect.top, 1f, 1f)
    corner(rect.right, rect.top, -1f, 1f)
    corner(rect.left, rect.bottom, 1f, -1f)
    corner(rect.right, rect.bottom, -1f, -1f)
    drawPath(path, Color.Black.copy(alpha = 0.46f), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, Color.White.copy(alpha = 0.94f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
}
