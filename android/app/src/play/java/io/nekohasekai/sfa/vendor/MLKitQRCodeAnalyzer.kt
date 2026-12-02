package io.nekohasekai.sfa.vendor

import android.graphics.Bitmap
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.ExecutionException
import io.nekohasekai.sfa.compose.screen.qrscan.YPlaneReader
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.nekohasekai.sfa.compose.screen.qrscan.QRCodeCropArea
import io.nekohasekai.sfa.compose.screen.qrscan.QRCodeSmartCrop

// kanged from: https://github.com/G00fY2/quickie/blob/main/quickie/src/main/kotlin/io/github/g00fy2/quickie/QRCodeAnalyzer.kt

class MLKitQRCodeAnalyzer(
    private val onSuccess: ((String) -> Unit),
    private val onFailure: ((Exception) -> Unit),
    private val onCropArea: ((QRCodeCropArea?) -> Unit)? = null,
) : ImageAnalysis.Analyzer, AutoCloseable {
    private val barcodeScanner =
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build(),
        )

    @Volatile private var closed = false
    private var inFlight = 0
    private var yDataBuffer: ByteArray? = null
    private var pixelBuffer: IntArray? = null

    override fun close() {
        val closeNow = synchronized(this) {
            if (closed) return
            closed = true
            inFlight == 0
        }
        if (closeNow) barcodeScanner.close()
    }

    @ExperimentalGetImage
    override fun analyze(image: ImageProxy) {
        synchronized(this) {
            if (closed) {
                image.close()
                return
            }
            inFlight++
        }
        // CameraX invokes this analyzer on its dedicated single-thread executor. Keep the
        // frame and any fallback bitmap alive until ML Kit finishes reading them.
        try {
            val media = image.image ?: return
            val rotation = image.imageInfo.rotationDegrees
            val full = read(InputImage.fromMediaImage(media, rotation))
            if (full != null) {
                if (!closed) {
                    onCropArea?.invoke(null)
                    onSuccess(full)
                }
                return
            }
            if (closed) return
            val plane = image.planes[0]
            val yData = YPlaneReader.read(plane.buffer, image.width, image.height, plane.rowStride, plane.pixelStride, yDataBuffer)
            yDataBuffer = yData
            val area = QRCodeSmartCrop.findCropArea(yData, image.width, image.height, rotation)
            onCropArea?.invoke(area)
            if (closed) return
            val cropped = area?.let {
                readBitmap(toLumaBitmap(yData, image.width, it.left, it.top, it.right - it.left, it.bottom - it.top, false), rotation)
            }
            if (closed) return
            val value = cropped ?: readBitmap(toLumaBitmap(yData, image.width, 0, 0, image.width, image.height, true), rotation)
            if (!closed && value != null) onSuccess(value)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (error: Exception) {
            if (!closed) {
                onCropArea?.invoke(null)
                onFailure(error)
            }
        } finally {
            try {
                image.close()
            } finally {
                val closeNow = synchronized(this) { --inFlight == 0 && closed }
                if (closeNow) barcodeScanner.close()
            }
        }
    }

    private fun read(image: InputImage): String? =
        Tasks.await(barcodeScanner.process(image)).firstOrNull()?.rawValue

    private fun readBitmap(bitmap: Bitmap, rotation: Int): String? = try {
        read(InputImage.fromBitmap(bitmap, rotation))
    } catch (_: ExecutionException) {
        null
    } finally {
        bitmap.recycle()
    }

    private fun toLumaBitmap(yData: ByteArray, srcWidth: Int, left: Int, top: Int, width: Int, height: Int, invert: Boolean): Bitmap {
        val size = width * height
        val pixels = pixelBuffer?.takeIf { it.size >= size } ?: IntArray(size).also { pixelBuffer = it }

        var index = 0
        for (row in 0 until height) {
            val rowOffset = (top + row) * srcWidth + left
            for (col in 0 until width) {
                val y = yData[rowOffset + col].toInt() and 0xFF
                val luma = if (invert) 255 - y else y
                pixels[index++] = (0xFF shl 24) or (luma shl 16) or (luma shl 8) or luma
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }
}
