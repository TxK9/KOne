package io.nekohasekai.sfa

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.nekohasekai.sfa.compose.component.qr.QRScanSheet
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScannerGestureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun twoFingerZoomCanBeResetFromTheViewfinder() {
        val context = compose.activity
        assumeTrue(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        val cameras = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
        val back = cameras.cameraIdList.map { cameras.getCameraCharacteristics(it) }.firstOrNull {
            it.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
        }
        assumeTrue((back?.get(android.hardware.camera2.CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f) > 1f)
        compose.setContent { MaterialTheme { QRScanSheet(onDismiss = {}, onScanResult = {}) } }
        val menu = context.getString(R.string.more_options)
        val reset = context.getString(R.string.kone_scan_zoom_reset)
        compose.waitUntil(20000) { compose.onAllNodes(hasContentDescription(menu)).fetchSemanticsNodes().isNotEmpty() }
        val finder = compose.onNode(androidx.compose.ui.test.isDialog())
        finder.performTouchInput {
            val middle = center
            down(0, middle - Offset(width * 0.06f, 0f))
            down(1, middle + Offset(width * 0.06f, 0f))
            for (step in 1..12) {
                val delta = Offset(width * (0.06f + step * 0.014f), 0f)
                updatePointerTo(0, middle - delta)
                updatePointerTo(1, middle + delta)
                move()
            }
            up(0)
            up(1)
        }
        compose.waitUntil(8000) { compose.onAllNodes(hasContentDescription(reset)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(reset).performClick()
        compose.onNodeWithContentDescription(reset).assertDoesNotExist()
    }
}
