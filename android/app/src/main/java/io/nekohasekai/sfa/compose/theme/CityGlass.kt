package io.nekohasekai.sfa.compose.theme

import android.os.Build
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Glass over the city, as the system's own glass is made: what lies behind it, softened and a
 * little richer in colour; a faint tint so words stay legible; light along the top; and a rim that
 * catches light at its upper edge and lets it go towards the lower, with a fine gilt line set just
 * inside. The city itself is a live web page that cannot be sampled, so the glass draws the same
 * painting from its still picture, the slice that lies behind it on screen, and blurs that.
 */

/** The still picture of the city on screen, small: glass only ever shows it softened. */
@Composable
internal fun rememberCityGlassPicture(): ImageBitmap? {
    if (WallpaperCatalog.mode != WallpaperMode.City) return null
    val context = LocalContext.current
    val scene = CityWallpapers.selected
    val picture by produceState(CityGlassPictures.cached(scene), scene) {
        value = CityGlassPictures.load(context, scene) ?: value
    }
    return picture
}

private object CityGlassPictures {
    private val pictures = HashMap<String, ImageBitmap>()

    private fun id(scene: String) = scene.takeIf { it.matches(Regex("[a-z0-9-]+")) } ?: "original"

    fun cached(scene: String): ImageBitmap? = synchronized(pictures) { pictures.keys.firstOrNull { it.startsWith(id(scene) + "-") }?.let(pictures::get) }

    suspend fun load(context: android.content.Context, scene: String): ImageBitmap? {
        val id = id(scene)
        val time = if (CityInk.light(context, id)) "night" else "day"
        val key = "$id-$time"
        synchronized(pictures) { pictures[key] }?.let { return it }
        val picture = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("wallpaper/images/$key.webp").use {
                    // An eighth of the size: it is only ever seen blurred, and upscaled it is already soft.
                    val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }
                    android.graphics.BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
                }
            }.getOrNull()
        } ?: return null
        synchronized(pictures) { pictures[key] = picture }
        return picture
    }
}

/** A pane's own tone: night green under light ink, paper under dark. */
internal fun glassTone(dark: Boolean): Color = if (dark) Color(0xFF0C1613) else Color(0xFFF7F3EA)

/**
 * A pane of glass in [shape] over the city. [dark] is glass for light ink (a night pane), else for
 * dark ink (a day pane); [tint] is how strongly the pane's own tone covers what is behind it, more
 * for a sheet full of words, less for a small control. Below Android 12 the slice is not blurred
 * but drawn from its small picture, which upscaled is already soft.
 *
 * [clear] is a pane of clear glass rather than frosted: nothing behind it is softened, the living
 * city shows through as it is under a faint tint, and the pane is told by the light it catches,
 * a bright lip along its upper edge and a thin glow just inside it.
 */
@Composable
internal fun Modifier.cityGlass(
    shape: Shape,
    dark: Boolean = LocalContentColor.current.luminance() > 0.5f,
    tint: Float = 0.42f,
    blur: androidx.compose.ui.unit.Dp = 30.dp,
    rim: Boolean = true,
    clear: Boolean = false,
): Modifier {
    // Clear glass needs the city itself behind it; over any other wallpaper the pane stays a frosted one.
    val see = clear && WallpaperCatalog.mode == WallpaperMode.City
    val picture = if (see) null else rememberCityGlassPicture()
    val view = LocalView.current
    val layer = rememberGraphicsLayer()
    // The phone's lean, shared by every pane: the glass catches the light as the hand turns it.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val moving = rememberMotionScale() > 0f
    androidx.compose.runtime.DisposableEffect(lifecycle, moving) {
        if (!moving) return@DisposableEffect onDispose { }
        val context = view.context.applicationContext
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> GlassTilt.attach(context)
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> GlassTilt.detach()
                else -> Unit
            }
        }
        val attached = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        if (attached) GlassTilt.attach(context)
        var observing = true
        lifecycle.addObserver(observer)
        onDispose {
            if (observing) lifecycle.removeObserver(observer)
            observing = false
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) GlassTilt.detach()
        }
    }
    val blurPx = with(LocalDensity.current) { blur.toPx() }
    val origin = remember { WindowOrigin() }
    val vivid = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.4f) }) }
    val tone = glassTone(dark)
    val gilt = Color(KninePalette.gilt(dark))
    return this
        .onGloballyPositioned { origin.value = it.positionInWindow() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clip = Path().apply { addOutline(outline) }
            val inset = 3.5.dp.toPx()
            val inner = shape.createOutline(Size(size.width - inset * 2, size.height - inset * 2), layoutDirection, this)
            // On clear glass the light along the top is only a breath, or it would fog what shows through.
            val sheen = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (see) (if (dark) 0.05f else 0.12f) else if (dark) 0.10f else 0.34f),
                0.45f to Color.White.copy(alpha = 0f),
                endY = size.height.coerceAtMost(220.dp.toPx()),
            )
            // Clear glass is told by its edge, as liquid glass is. Light is caught along the top and
            // runs out down the sides (the lip, and a thin glow just inside it); the lower edge lets
            // it go, a shade darker than what lies behind (the foot); and just inside the edge a
            // soft band, stronger above and below, gives the pane its thickness.
            val lip = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) 0.66f else 1f),
                1f to Color.White.copy(alpha = 0f),
                endY = size.height.coerceAtMost(72.dp.toPx()),
            )
            val glow = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) 0.16f else 0.42f),
                1f to Color.White.copy(alpha = 0f),
                endY = size.height.coerceAtMost(12.dp.toPx()),
            )
            val foot = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0f),
                1f to Color.Black.copy(alpha = if (dark) 0.34f else 0.13f),
                startY = (size.height - 40.dp.toPx()).coerceAtLeast(size.height / 2f),
                endY = size.height,
            )
            val band = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) 0.07f else 0.20f),
                0.5f to Color.White.copy(alpha = if (dark) 0.02f else 0.05f),
                1f to Color.White.copy(alpha = if (dark) 0.05f else 0.14f),
            )
            val bandInset = 2.6.dp.toPx()
            val bandLine = shape.createOutline(
                Size((size.width - bandInset * 2).coerceAtLeast(0f), (size.height - bandInset * 2).coerceAtLeast(0f)),
                layoutDirection,
                this,
            )
            val edge = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) 0.50f else 0.95f),
                0.35f to Color.White.copy(alpha = if (dark) 0.10f else 0.35f),
                1f to Color.White.copy(alpha = if (dark) 0.16f else 0.55f),
            )
            onDrawBehind {
                clipPath(clip) {
                    val at = origin.value
                    if (picture != null && at.isSpecified && view.width > 0) {
                        // The slice of the city behind this pane, framed as the wallpaper frames it.
                        val scale = max(view.width.toFloat() / picture.width, view.height.toFloat() / picture.height)
                        val w = picture.width * scale
                        val h = picture.height * scale
                        val left = (view.width - w) / 2f - at.x
                        val top = (view.height - h) / 2f - at.y
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) layer.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                        layer.record {
                            drawImage(
                                picture,
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                                colorFilter = vivid,
                                filterQuality = FilterQuality.Low,
                            )
                        }
                        drawLayer(layer)
                    }
                    // Clear glass follows the user's own setting; read here, so the slider only redraws.
                    drawRect(tone.copy(alpha = if (see) GlassClarity.tint(tint) else if (picture == null) maxOf(tint, 0.82f) else tint))
                    drawRect(sheen)
                    if (see) drawRect(glow)
                    // A soft light on the pane that slides as the phone leans, as on real glass.
                    val lean = GlassTilt.value.value
                    val spot = Offset(size.width * (0.5f + 0.45f * lean.x), size.height * (0.08f + 0.22f * lean.y))
                    val reach = maxOf(size.width, 160.dp.toPx()) * 0.75f
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = if (see) (if (dark) 0.07f else 0.14f) else if (dark) 0.11f else 0.30f), Color.White.copy(alpha = 0f)),
                            center = spot,
                            radius = reach,
                        ),
                        radius = reach,
                        center = spot,
                    )
                }
                if (see) {
                    // Two strokes, one inside the other, so the band has no hard inner edge.
                    translate(bandInset, bandInset) {
                        drawOutline(bandLine, band, alpha = 0.5f, style = Stroke(5.5.dp.toPx()))
                        drawOutline(bandLine, band, alpha = 0.5f, style = Stroke(2.5.dp.toPx()))
                    }
                    drawOutline(outline, foot, style = Stroke(1.6.dp.toPx()))
                    drawOutline(outline, lip, style = Stroke(1.6.dp.toPx()))
                }
                if (rim) {
                    drawOutline(outline, edge, style = Stroke(0.9.dp.toPx()))
                    translate(inset, inset) { drawOutline(inner, gilt.copy(alpha = 0.24f), style = Stroke(0.5.dp.toPx())) }
                }
            }
        }
}

/**
 * The soft shadow a pane of clear glass casts on the city, drawn outside its outline only: under
 * the pane itself a shadow would show through and grey the glass. A light pane has no line at its
 * edge; this is what lifts it off the page. Set it before any clip. Only rounded and square panes
 * cast one.
 */
internal fun Modifier.glassLift(shape: Shape, dark: Boolean, reach: androidx.compose.ui.unit.Dp = 16.dp): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val corner = when (outline) {
        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
        is Outline.Rectangle -> 0f
        else -> -1f
    }
    val hole = Path().apply { addOutline(outline) }
    val spread = reach.toPx()
    val each = (if (dark) 0.30f else 0.13f) / LIFT_STEPS
    val shade = Color(0xFF07100D)
    onDrawBehind {
        if (corner < 0f) return@onDrawBehind
        clipPath(hole, ClipOp.Difference) {
            // Rings that grow faster the further out they are: dense at the edge, a long faint tail,
            // and set a little low, as light from above throws it.
            for (step in 1..LIFT_STEPS) {
                val t = step / LIFT_STEPS.toFloat()
                val grow = spread * t * t
                drawRoundRect(
                    shade.copy(alpha = each),
                    topLeft = Offset(-grow, -grow * 0.5f),
                    size = Size(size.width + grow * 2f, size.height + grow * 2f),
                    cornerRadius = CornerRadius(corner + grow),
                )
            }
        }
    }
}

private const val LIFT_STEPS = 8

/**
 * Which way the phone leans, -1 to 1 across and up and down, eased, from the gravity sensor; held
 * only while some pane of glass is on screen with the app in front. Read while drawing, so a lean
 * redraws the glass without recomposing anything.
 */
internal object GlassTilt : android.hardware.SensorEventListener {
    val value = mutableStateOf(Offset.Zero)
    private var users = 0
    private var manager: android.hardware.SensorManager? = null

    fun attach(context: android.content.Context) {
        if (users++ > 0) return
        val sensors = context.getSystemService(android.hardware.SensorManager::class.java) ?: return
        val gravity = sensors.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)
            ?: sensors.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) ?: return
        manager = sensors
        sensors.registerListener(this, gravity, android.hardware.SensorManager.SENSOR_DELAY_GAME)
    }

    fun detach() {
        if (users == 0) return
        if (--users > 0) return
        manager?.unregisterListener(this)
        manager = null
    }

    override fun onSensorChanged(event: android.hardware.SensorEvent) {
        // Held upright the phone reads about 0.7 g down its length; lean is measured from there.
        val x = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
        val y = ((0.7f - event.values[1] / 9.81f) * 1.6f).coerceIn(-1f, 1f)
        val now = value.value
        value.value = Offset(now.x + (x - now.x) * 0.12f, now.y + (y - now.y) * 0.12f)
    }

    override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
}

/** Where a pane sits in the window, read only while drawing, so a moving pane redraws without recomposing. */
private class WindowOrigin {
    var value by mutableStateOf(Offset.Unspecified)
}
