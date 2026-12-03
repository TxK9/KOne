package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class LandmarkPrint(val landmark: NodeLandmark, val bitmap: Bitmap)

private val prints by lazy {
    object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
}

/** Keep the last complete print and its caption together until the next plate has decoded. */
@Composable
internal fun rememberLandmarkPrint(landmark: NodeLandmark): LandmarkPrint? {
    val context = LocalContext.current.applicationContext
    val current by produceState(prints.get(landmark.id)?.let { LandmarkPrint(landmark, it) }, landmark) {
        val image = prints.get(landmark.id) ?: withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("wallpaper/landmarks/${landmark.id}.webp").use(BitmapFactory::decodeStream)
            }.getOrNull()?.also { prints.put(landmark.id, it) }
        }
        value = image?.let { LandmarkPrint(landmark, it) }
    }
    return current
}

@Composable
internal fun LandmarkIllustration(print: LandmarkPrint?, compact: Boolean, onBounds: (Rect) -> Unit) {
    val motion = rememberMotionOn()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val height = if (compact) 84.dp else (maxWidth * 0.56f).coerceIn(152.dp, 246.dp)
        // A close architectural view fills the width of a phone. Wide layouts keep its proportions.
        val width = maxWidth.coerceAtMost(height * 2.15f)
        Crossfade(targetState = print, animationSpec = tween(if (motion) 130 else 0),
            modifier = Modifier.width(width).height(height).onGloballyPositioned { onBounds(it.boundsInRoot()) }
                .testTag("directory-landmark"),
            label = "landmarkPrint") { visible ->
            if (visible != null) Image(visible.bitmap.asImageBitmap(), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.Center)
        }
    }
}
