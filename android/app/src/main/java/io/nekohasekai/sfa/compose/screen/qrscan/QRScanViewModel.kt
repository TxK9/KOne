package io.nekohasekai.sfa.compose.screen.qrscan

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
import android.util.Base64
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MeteringPoint
import androidx.camera.core.TorchState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.R
import cc.txwd.kone.shared.ShareLinks
import cc.txwd.kone.shared.SharedNode
import io.nekohasekai.sfa.selfuse.nodeImportMessage
import io.nekohasekai.sfa.selfuse.NodeImportReport
import io.nekohasekai.sfa.selfuse.collectNodeImports
import io.nekohasekai.sfa.selfuse.createPairedProfile
import java.util.concurrent.TimeUnit
import cc.txwd.kone.shared.SubscriptionContent
import io.nekohasekai.sfa.qrs.QRSDecoder
import io.nekohasekai.sfa.qrs.readIntLE
import io.nekohasekai.sfa.vendor.Vendor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

sealed class QRScanResult {
    data class RemoteProfile(val uri: Uri) : QRScanResult()
    /** A KOne claim link (see ManagedClaimLink); never printed, it carries an invite code. */
    data class ClaimLink(val link: String) : QRScanResult() {
        override fun toString(): String = "ClaimLink(redacted)"
    }
    /** A node share link (see [ShareLinks]); never printed, it carries credentials. */
    class NodeLink(val link: String, val node: SharedNode) : QRScanResult() {
        override fun toString(): String = "NodeLink(redacted)"
    }
    class NodeBatch(val nodes: List<SharedNode>, val rejected: Int) : QRScanResult() {
        override fun toString() = "NodeBatch(${nodes.size} nodes, $rejected skipped)"
    }
    class SavedNodes(val report: NodeImportReport) : QRScanResult()
    /** A subscription's https link, from itself or another client's import link (see SubscriptionContent.linkOf); never printed, it carries a token. */
    data class SubscriptionLink(val link: String) : QRScanResult() {
        override fun toString(): String = "SubscriptionLink(redacted)"
    }
    data class QRSData(val data: ByteArray) : QRScanResult() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as QRSData
            return data.contentEquals(other.data)
        }

        override fun hashCode(): Int = data.contentHashCode()
    }
}

/** Parse once. A mixed batch may still contain usable nodes, and never exposes a failed URL. */
internal fun readScannedNodes(value: String): QRScanResult? {
    val links = ShareLinks.findAll(value)
    if (links.isEmpty()) return null
    if (links.size == 1) return QRScanResult.NodeLink(links[0], ShareLinks.parse(links[0]))
    val nodes = links.mapNotNull { link ->
        try {
            ShareLinks.parse(link)
        } catch (_: Exception) {
            null
        }
    }
    return QRScanResult.NodeBatch(nodes, links.size - nodes.size)
}

data class QRScanUiState(
    val sheetId: String? = null,
    val savingNodes: Boolean = false,
    val canSwitchCamera: Boolean = false,
    val isLoading: Boolean = true,
    val isDecodingImage: Boolean = false,
    val cameraReady: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val useFrontCamera: Boolean = false,
    val torchEnabled: Boolean = false,
    val useVendorAnalyzer: Boolean = true,
    val vendorAnalyzerAvailable: Boolean = false,
    val qrsMode: Boolean = false,
    val qrsProgress: Pair<Int, Int>? = null,
    val errorMessage: String? = null,
    val result: QRScanResult? = null,
    val zoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
)

class QRScanViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "QRScanViewModel"
    }

    private val _uiState = MutableStateFlow(QRScanUiState())
    val uiState: StateFlow<QRScanUiState> = _uiState.asStateFlow()

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var torchObserver: Observer<Int>? = null
    private var pendingImage: Uri? = null
    private var imageRequest = 0L
    private var imageAnalysis: ImageAnalysis? = null
    private var imageAnalyzer: ImageAnalysis.Analyzer? = null
    private var cameraPreview: Preview? = null
    private var cameraGeneration = 0
    private var sessionGeneration = 0
    @Volatile private var sessionOpen = false
    @Volatile private var pickingImage = false

    private var qrsDecoder: QRSDecoder? = null
    private val showingError = AtomicBoolean(false)
    private val qrsLock = Any()

    // A late frame from a closed camera must not deliver its node into a new sheet.
    private val analyzerLock = Any()
    private var analyzerGeneration = 0L
    private var preferVendor = true

    private fun installAnalyzer() {
        val analysis = imageAnalysis ?: return
        releaseAnalyzer()
        val generation = analyzerGeneration
        val success: (String) -> Unit = { value ->
            synchronized(analyzerLock) {
                if (generation == analyzerGeneration) handleScanSuccess(value)
            }
        }
        val failure: (Exception) -> Unit = { error ->
            synchronized(analyzerLock) {
                if (generation == analyzerGeneration) handleScanFailure(error)
            }
        }
        val vendor = if (preferVendor) Vendor.createQRCodeAnalyzer(success, failure) else null
        _uiState.update {
            it.copy(vendorAnalyzerAvailable = if (preferVendor) vendor != null else it.vendorAnalyzerAvailable,
                useVendorAnalyzer = vendor != null)
        }
        val analyzer = vendor ?: ZxingQRCodeAnalyzer(success, failure)
        imageAnalyzer = analyzer
        analysis.setAnalyzer(analysisExecutor, analyzer)
    }

    private fun releaseAnalyzer() {
        val old = synchronized(analyzerLock) {
            analyzerGeneration++
            imageAnalyzer.also { imageAnalyzer = null }
        }
        imageAnalysis?.clearAnalyzer()
        (old as? AutoCloseable)?.close()
    }

    private fun handleScanSuccess(rawValue: String) {
        if (!sessionOpen || pickingImage || showingError.get() || _uiState.value.result != null) return
        Log.d(TAG, "QR payload recognized")
        val qrsPayload = extractQRSPayload(rawValue)
        Log.d(TAG, "extractQRSPayload result: ${qrsPayload?.size ?: "null"}")
        if (qrsPayload != null) {
            handleQRSFrame(qrsPayload)
            if (_uiState.value.result == null && !showingError.get()) {
                imageAnalyzer?.let { imageAnalysis?.setAnalyzer(analysisExecutor, it) }
            }
        } else {
            if (_uiState.value.qrsMode) {
                resetQRSState()
            }
            imageAnalysis?.clearAnalyzer()
            processQRCode(rawValue)
        }
    }

    private fun handleScanFailure(exception: Exception) {
        if (!sessionOpen || pickingImage || _uiState.value.result != null) return
        imageAnalysis?.clearAnalyzer()
        if (showingError.compareAndSet(false, true)) {
            resetAnalyzer()
            // Reader / buffer exceptions often have no message. A null value
            // would stop analysis while leaving the error dialog invisible.
            Log.w(TAG, "QR analysis paused: ${exception.javaClass.simpleName}")
            _uiState.update {
                it.copy(errorMessage = getApplication<Application>().getString(R.string.knine_qr_error_interrupted), isLoading = false)
            }
        }
    }

    private fun resetAnalyzer() {
        if (_uiState.value.useVendorAnalyzer) {
            preferVendor = false
            installAnalyzer()
        }
    }

    fun startCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        if (!sessionOpen) return
        val generation = ++cameraGeneration
        Log.d(TAG, "QR camera request started")
        val context = getApplication<Application>()
        val cameraProviderFuture = try {
            ProcessCameraProvider.getInstance(context)
        } catch (e: Exception) {
            showScanError(getApplication<Application>().getString(R.string.knine_qr_error_camera_start))
            return
        }

        cameraProviderFuture.addListener({
            if (!sessionOpen || generation != cameraGeneration) {
                Log.d(TAG, "QR stale camera request ignored")
                return@addListener
            }
            try {
                cameraProvider = cameraProviderFuture.get()

                cameraPreview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                            .setResolutionStrategy(
                                ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                            )
                            .build(),
                    )
                    .build()

                bindCamera(lifecycleOwner)
            } catch (e: Exception) {
                showScanError(getApplication<Application>().getString(R.string.knine_qr_error_camera_start))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCamera(lifecycleOwner: LifecycleOwner, preferFront: Boolean = _uiState.value.useFrontCamera) {
        val provider = cameraProvider ?: return
        val preview = cameraPreview ?: return
        val analysis = imageAnalysis ?: return

        try {
            val front = CameraSelector.DEFAULT_FRONT_CAMERA
            val back = CameraSelector.DEFAULT_BACK_CAMERA
            val hasFront = provider.hasCamera(front)
            val hasBack = provider.hasCamera(back)
            val useFront = hasFront && (!hasBack || preferFront)
            torchObserver?.let { camera?.cameraInfo?.torchState?.removeObserver(it) }
            provider.unbind(preview, analysis)
            installAnalyzer()
            val bound = provider.bindToLifecycle(lifecycleOwner, if (useFront) front else back, preview, analysis)
            camera = bound
            val maxZoom = bound.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
            _uiState.update {
                it.copy(maxZoomRatio = maxZoom, zoomRatio = 1f, cameraReady = true,
                    useFrontCamera = useFront, canSwitchCamera = hasFront && hasBack,
                    hasFlashUnit = bound.cameraInfo.hasFlashUnit(), torchEnabled = false)
            }
            val observer = Observer<Int> { state ->
                if (camera === bound) _uiState.update { it.copy(torchEnabled = state == TorchState.ON) }
            }
            torchObserver = observer
            bound.cameraInfo.torchState.observe(lifecycleOwner, observer)
            Log.d(TAG, "QR camera bound")
        } catch (e: Exception) {
            camera = null
            _uiState.update { it.copy(cameraReady = false, canSwitchCamera = false, hasFlashUnit = false, torchEnabled = false) }
            showScanError(getApplication<Application>().getString(R.string.knine_qr_error_camera_connect))
        }
    }

    fun beginScanSession(sheetId: String) {
        stopCamera()
        val previous = _uiState.value
        val restoring = previous.sheetId == sheetId
        val image = if (restoring) pendingImage else null
        pendingImage = null
        sessionGeneration++
        sessionOpen = true
        pickingImage = false
        showingError.set(restoring && previous.errorMessage != null)
        resetQRSState()
        _uiState.update {
            it.copy(sheetId = sheetId, errorMessage = previous.errorMessage.takeIf { restoring },
                result = previous.result.takeIf { restoring }, savingNodes = restoring && previous.savingNodes,
                isLoading = !restoring || previous.errorMessage == null, isDecodingImage = false)
        }
        if (image != null && previous.result == null) scanImage(image)
    }

    fun endScanSession(sheetId: String? = null, retainResult: Boolean = false) {
        if (sheetId != null && _uiState.value.sheetId != sheetId) return
        sessionOpen = false
        sessionGeneration++
        pickingImage = false
        stopCamera()
        if (!retainResult) {
            pendingImage = null
            _uiState.update { it.copy(sheetId = null, result = null, savingNodes = false, isDecodingImage = false) }
        }
    }

    fun saveScannedNodes(sheetId: String, selected: Set<Int> = emptySet()) {
        val state = _uiState.value
        if (state.sheetId != sheetId || state.savingNodes) return
        val source = state.result
        val nodes = when (source) {
            is QRScanResult.NodeLink -> listOf(source.node)
            is QRScanResult.NodeBatch -> source.nodes.filterIndexed { index, _ -> index in selected }
            else -> return
        }
        if (nodes.isEmpty()) return
        val rejected = (source as? QRScanResult.NodeBatch)?.rejected ?: 0
        _uiState.update { it.copy(savingNodes = true) }
        stopCamera()
        viewModelScope.launch {
            val report = collectNodeImports(nodes.size, rejected) { index ->
                createPairedProfile(getApplication<Application>(), nodes[index])
            }
            if (_uiState.value.sheetId == sheetId && _uiState.value.result === source) {
                if (report.firstId == null) {
                    showingError.set(true)
                    _uiState.update { it.copy(savingNodes = false, isLoading = false,
                        result = source.takeIf { value -> value is QRScanResult.NodeBatch },
                        errorMessage = report.message(getApplication())) }
                } else {
                    _uiState.update { it.copy(savingNodes = false, result = QRScanResult.SavedNodes(report)) }
                }
            }
        }
    }

    fun stopCamera() {
        cameraGeneration++
        if (cameraProvider != null || camera != null) Log.d(TAG, "QR camera bindings cleared")
        releaseAnalyzer()
        camera?.cameraControl?.enableTorch(false)
        cameraPreview?.setSurfaceProvider(null)
        torchObserver?.let { camera?.cameraInfo?.torchState?.removeObserver(it) }
        torchObserver = null
        val cases = listOfNotNull(cameraPreview, imageAnalysis)
        if (cases.isNotEmpty()) cameraProvider?.unbind(*cases.toTypedArray())
        camera = null
        cameraPreview = null
        imageAnalysis = null
        imageAnalyzer = null
        cameraProvider = null
        _uiState.update { it.copy(cameraReady = false, canSwitchCamera = false, hasFlashUnit = false, torchEnabled = false) }
    }

    fun onPreviewStreamStateChanged(isStreaming: Boolean) {
        if (isStreaming) {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun toggleFrontCamera(lifecycleOwner: LifecycleOwner) {
        if (!_uiState.value.canSwitchCamera) return
        bindCamera(lifecycleOwner, preferFront = !_uiState.value.useFrontCamera)
    }

    fun toggleTorch() {
        if (!_uiState.value.cameraReady || !_uiState.value.hasFlashUnit) return
        val newTorchState = !_uiState.value.torchEnabled
        camera?.cameraControl?.enableTorch(newTorchState)
    }

    fun setZoomRatio(ratio: Float) {
        if (!_uiState.value.cameraReady) return
        val clampedRatio = ratio.coerceIn(1f, _uiState.value.maxZoomRatio)
        if (clampedRatio == _uiState.value.zoomRatio) return
        camera?.cameraControl?.setZoomRatio(clampedRatio)
        _uiState.update { it.copy(zoomRatio = clampedRatio) }
    }

    fun focusAt(point: MeteringPoint): Boolean {
        val current = camera ?: return false
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        if (!current.cameraInfo.isFocusMeteringSupported(action)) return false
        current.cameraControl.startFocusAndMetering(action)
        return true
    }

    fun pinchZoom(scale: Float) {
        if (scale.isFinite() && scale > 0f) setZoomRatio(_uiState.value.zoomRatio * scale)
    }

    fun toggleVendorAnalyzer() {
        if (!_uiState.value.vendorAnalyzerAvailable) return
        preferVendor = !_uiState.value.useVendorAnalyzer
        installAnalyzer()
    }

    fun dismissError() {
        showingError.set(false)
        _uiState.update { it.copy(errorMessage = null) }
        resumeAnalyzer()
    }

    fun pauseForImagePicker(): Boolean {
        val state = _uiState.value
        if (!sessionOpen || pickingImage || state.isDecodingImage || state.savingNodes || state.result != null) return false
        // Retain the camera or image error if the user cancels the external picker.
        pickingImage = true
        releaseAnalyzer()
        return true
    }

    fun cancelImagePicker() {
        pickingImage = false
        resumeAnalyzer()
    }

    fun imagePickerUnavailable() {
        pickingImage = false
        showingError.set(false)
        showScanError(getApplication<Application>().getString(R.string.knine_qr_error_picker))
    }

    private fun resumeAnalyzer() {
        if (sessionOpen && !pickingImage && !showingError.get() && _uiState.value.result == null) {
            val analyzer = imageAnalyzer
            if (analyzer != null) imageAnalysis?.setAnalyzer(analysisExecutor, analyzer) else installAnalyzer()
        }
    }

    fun scanImage(uri: Uri) {
        if (!sessionOpen) return
        pendingImage = uri
        val request = ++imageRequest
        val generation = sessionGeneration
        imageAnalysis?.clearAnalyzer()
        pickingImage = true
        resetQRSState()
        showingError.set(false)
        _uiState.update { it.copy(errorMessage = null, isDecodingImage = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val resolver = getApplication<Application>().contentResolver
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    var sample = 1
                    while (maxOf(options.outWidth, options.outHeight) / sample > 4096 ||
                        options.outWidth.toLong() * options.outHeight / sample / sample > 12_000_000) sample *= 2
                    options.inJustDecodeBounds = false
                    options.inSampleSize = sample
                    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                        ?: throw IllegalArgumentException("image unavailable")
                    try {
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        Result.success(QRImageDecoder.decode(pixels, bitmap.width, bitmap.height))
                    } finally {
                        bitmap.recycle()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            if (!sessionOpen || generation != sessionGeneration || imageRequest != request) return@launch
            pendingImage = null
            pickingImage = false
            _uiState.update { it.copy(isDecodingImage = false) }
            val content = result.getOrNull()
            when {
                result.isFailure -> showScanError(getApplication<Application>().getString(R.string.knine_qr_error_read_image))
                content == null -> showScanError(getApplication<Application>().getString(R.string.knine_qr_error_not_found))
                else -> {
                    handleScanSuccess(content)
                    if (_uiState.value.qrsMode && _uiState.value.result == null && !showingError.get()) {
                        resetQRSState()
                        showScanError(getApplication<Application>().getString(R.string.knine_qr_error_single_frame))
                    }
                }
            }
        }
    }

    private fun showScanError(message: String) {
        if (!sessionOpen) return
        imageAnalysis?.clearAnalyzer()
        if (showingError.compareAndSet(false, true)) {
            _uiState.update { it.copy(errorMessage = message, isLoading = false) }
        }
    }

    fun clearResult() {
        resetQRSState()
        _uiState.update { it.copy(result = null) }
    }

    private fun extractQRSPayload(content: String): ByteArray? {
        val base64Data = when {
            content.startsWith("http") && content.contains("#") -> {
                content.substring(content.indexOf('#') + 1)
            }
            else -> content
        }

        val decoded = try {
            Base64.decode(base64Data, Base64.DEFAULT)
        } catch (e: Exception) {
            Log.d(TAG, "Payload is not QRS base64")
            return null
        }

        Log.d(TAG, "Decoded size: ${decoded.size}")
        if (decoded.size < 20) {
            Log.d(TAG, "Too small: ${decoded.size} < 20")
            return null
        }

        val degree = decoded.readIntLE(0)
        Log.d(TAG, "degree: $degree")
        if (degree <= 0 || degree > 1000) {
            Log.d(TAG, "Invalid degree: $degree")
            return null
        }

        val headerSize = 4 + 4 * degree + 12
        if (decoded.size < headerSize) {
            Log.d(TAG, "Too small for header: ${decoded.size} < $headerSize")
            return null
        }

        val k = decoded.readIntLE(4 + 4 * degree)
        Log.d(TAG, "k: $k")
        if (k <= 0 || k > 100000) {
            Log.d(TAG, "Invalid k: $k")
            return null
        }

        Log.d(TAG, "Valid QRS block detected!")
        return decoded
    }

    private fun handleQRSFrame(payload: ByteArray) = synchronized(qrsLock) {
        Log.d(TAG, "Processing QRS frame")
        if (qrsDecoder == null) {
            qrsDecoder = QRSDecoder()
            _uiState.update { it.copy(qrsMode = true) }
            (imageAnalyzer as? ZxingQRCodeAnalyzer)?.qrsMode = true
            Log.d(TAG, "Created new QRSDecoder, entered QRS mode")
        }

        val progress = qrsDecoder!!.processFrame(payload)
        Log.d(TAG, "processFrame result: $progress")
        if (progress == null) {
            Log.d(TAG, "processFrame returned null!")
            return@synchronized
        }

        _uiState.update {
            it.copy(qrsProgress = Pair(progress.decodedBlocks, progress.totalBlocks))
        }

        if (progress.isComplete) {
            if (progress.error != null) {
                Log.e(TAG, "QRS validation failed")
                resetQRSState()
                showScanError(getApplication<Application>().getString(R.string.knine_qr_error_qrs_verify))
            } else if (progress.data != null) {
                imageAnalysis?.clearAnalyzer()
                Log.d(TAG, "QRS complete! Data size: ${progress.data.size}")
                importQRSProfile(progress.data)
            }
        }
    }

    fun resetQRSState() = synchronized(qrsLock) {
        qrsDecoder?.reset()
        qrsDecoder = null
        (imageAnalyzer as? ZxingQRCodeAnalyzer)?.qrsMode = false
        _uiState.update { it.copy(qrsMode = false, qrsProgress = null) }
    }

    private fun parseQRSFileFormat(data: ByteArray): ByteArray {
        var offset = 0

        val metaLength = ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
        offset += 4

        offset += metaLength

        val dataLength = ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
        offset += 4

        return data.copyOfRange(offset, offset + dataLength)
    }

    private fun importQRSProfile(data: ByteArray) {
        try {
            val actualData = try {
                parseQRSFileFormat(data)
            } catch (e: Exception) {
                Log.d(TAG, "Not official QRS format, using raw data")
                data
            }
            Log.d(TAG, "Decoding profile content, size: ${actualData.size}")
            Libbox.decodeProfileContent(actualData)
            _uiState.update { it.copy(result = QRScanResult.QRSData(actualData)) }
        } catch (e: Exception) {
            resetQRSState()
            showScanError(getApplication<Application>().getString(R.string.knine_qr_error_config))
        }
    }

    private fun processQRCode(value: String): Boolean {
        try {
            val normalized = value.trim()
            if (io.nekohasekai.sfa.managed.ManagedClaimLink.parse(normalized) != null) {
                _uiState.update { it.copy(result = QRScanResult.ClaimLink(normalized)) }
                return true
            }
            // One link a line, or a base64 block of them, as a provider's page may encode several.
            readScannedNodes(normalized)?.let { scan ->
                if (scan is QRScanResult.NodeBatch && scan.nodes.isEmpty()) {
                    showScanError(getApplication<Application>().getString(R.string.kone_scan_no_usable_nodes))
                    return false
                }
                _uiState.update { it.copy(result = scan) }
                return true
            }
            val uri = Uri.parse(normalized)
            if (uri.scheme == "sing-box" && uri.host == "import-remote-profile") {
                Libbox.parseRemoteProfileImportLink(uri.toString())
                _uiState.update { it.copy(result = QRScanResult.RemoteProfile(uri)) }
                return true
            }
            // A subscription's link, or another client's import link holding one (clash://install-config?url=…,
            // Shadowrocket's sub://… and shadowrocket://add/sub://…).
            (ShareLinks.subscription(normalized) ?: SubscriptionContent.linkOf(normalized))?.let { link ->
                _uiState.update { it.copy(result = QRScanResult.SubscriptionLink(link)) }
                return true
            }
            showScanError(getApplication<Application>().getString(R.string.kone_qr_no_link))
            return false
        } catch (e: Exception) {
            showScanError(nodeImportMessage(getApplication(), QRImportErrors.controlledMessage(e)))
        }
        return false
    }

    override fun onCleared() {
        super.onCleared()
        endScanSession()
        analysisExecutor.shutdown()
    }
}
