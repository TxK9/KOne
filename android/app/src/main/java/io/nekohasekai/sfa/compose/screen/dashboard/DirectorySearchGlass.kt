package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.nekohasekai.sfa.R
import kotlin.math.max

internal data class SearchGlassArtwork(val bitmap: Bitmap, val bounds: Rect)
internal data class SearchGlassAnchor(val bounds: Rect, val artwork: SearchGlassArtwork?)

@Composable
internal fun DirectorySearchButton(
    paper: Color,
    covered: Boolean,
    onOpen: (Rect) -> Unit,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val compression by animateFloatAsState(if (pressed) 1f else 0f, tween(100), label = "searchPress")
    val ink = LocalContentColor.current
    IconButton(
        onClick = { onOpen(bounds) },
        enabled = !covered,
        interactionSource = interaction,
    ) {
        Box(
            Modifier.size(40.dp).onGloballyPositioned { bounds = it.boundsInRoot() }
                .graphicsLayer {
                    alpha = if (covered) 0f else 1f
                    scaleX = 1f - 0.065f * compression
                    scaleY = scaleX
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawSearchGlass(Rect(Offset.Zero, size), paper, ink, compression * 0.12f)
            }
            Icon(Icons.Outlined.Search, stringResource(R.string.kone_places_search_open),
                Modifier.size(19.dp), tint = ink)
        }
    }
}

/** Paints in the directory overlay's coordinates. Only the capsule samples the decoded photograph. */
@Composable
internal fun DirectorySearchGlass(
    anchor: SearchGlassAnchor?,
    destination: Rect,
    origin: Offset,
    paper: Color,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val artwork = anchor?.artwork
    val refractor = remember(artwork?.bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || artwork == null) null
        else runCatching { SearchGlassRefraction(artwork.bitmap) }
            .onFailure { Log.w("DirectorySearchGlass", "Using the flat glass surface", it) }.getOrNull()
    }
    val ink = LocalContentColor.current
    Canvas(modifier) {
        if (destination.width <= 0f || destination.height <= 0f) return@Canvas
        val p = progress().coerceIn(0f, 1f)
        val from = anchor?.bounds?.takeIf { it.width > 0f && it.height > 0f } ?: destination
        val rect = Rect(
            lerp(from.left, destination.left, p) - origin.x,
            lerp(from.top, destination.top, p) - origin.y,
            lerp(from.right, destination.right, p) - origin.x,
            lerp(from.bottom, destination.bottom, p) - origin.y,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refractor != null && artwork != null) {
            drawIntoCanvas { canvas ->
                refractor.draw(canvas.nativeCanvas, rect, artwork.bounds.translate(-origin),
                    paper, ink, 1.dp.toPx(), p)
            }
        } else {
            drawSearchGlass(rect, paper, ink, 0f)
        }
    }
}

private fun DrawScope.drawSearchGlass(rect: Rect, paper: Color, ink: Color, lift: Float) {
    val radius = minOf(rect.width, rect.height) / 2f
    val base = lerp(paper, ink, 0.065f + lift)
    val rim = if (paper.luminance() < 0.48f) Color.White else ink
    val topLeft = rect.topLeft
    val size = Size(rect.width, rect.height)
    val corner = CornerRadius(radius)
    val edge = Brush.linearGradient(
        listOf(rim.copy(alpha = 0.44f), rim.copy(alpha = 0.075f), rim.copy(alpha = 0.20f)),
        start = topLeft,
        end = rect.bottomRight,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(base, ink, 0.09f), base, lerp(base, ink, 0.035f)),
            startY = rect.top, endY = rect.bottom),
        topLeft = topLeft, size = size, cornerRadius = corner,
    )
    drawRoundRect(edge, topLeft = topLeft, size = size, cornerRadius = corner, style = Stroke(1.dp.toPx()))
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class SearchGlassRefraction(private val bitmap: Bitmap) {
    private val shader = RuntimeShader(SEARCH_GLASS_SHADER)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = this@SearchGlassRefraction.shader }

    init {
        val photograph = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        photograph.setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        shader.setInputShader("photograph", photograph)
    }

    fun draw(
        canvas: android.graphics.Canvas, lens: Rect, artwork: Rect,
        paper: Color, ink: Color, density: Float, expansion: Float,
    ) {
        if (artwork.width <= 0f || artwork.height <= 0f) return
        val imageScale = max(artwork.width / bitmap.width, artwork.height / bitmap.height)
        val cropOrigin = artwork.center - Offset(bitmap.width * imageScale, bitmap.height * imageScale) / 2f
        shader.setFloatUniform("lens", lens.left, lens.top, lens.width, lens.height)
        shader.setFloatUniform("imageBounds", artwork.left, artwork.top, artwork.right, artwork.bottom)
        shader.setFloatUniform("crop", cropOrigin.x, cropOrigin.y, 1f / imageScale)
        shader.setFloatUniform("pixelDensity", density)
        shader.setFloatUniform("expansion", expansion)
        shader.setColorUniform("paper", paper.toArgb())
        shader.setColorUniform("ink", ink.toArgb())
        val radius = minOf(lens.width, lens.height) / 2f
        canvas.drawRoundRect(lens.left, lens.top, lens.right, lens.bottom, radius, radius, paint)
    }
}

// A signed-distance capsule bends the source coordinates at the bevel. The center is tinted for text contrast.
private const val SEARCH_GLASS_SHADER = """
uniform shader photograph;
uniform float4 lens;
uniform float4 imageBounds;
uniform float3 crop;
uniform float pixelDensity;
uniform float expansion;
layout(color) uniform half4 paper;
layout(color) uniform half4 ink;

half4 main(float2 xy) {
    float2 halfExtent = lens.zw * 0.5;
    float radius = min(halfExtent.x, halfExtent.y);
    float2 point = xy - lens.xy - halfExtent;
    float2 curved = max(abs(point) - (halfExtent - radius), 0.0) * sign(point);
    float lengthToEdge = length(curved);
    float2 normal = curved / max(lengthToEdge, 0.001);
    float depth = max(radius - lengthToEdge, 0.0);
    float bevel = 1.0 - smoothstep(0.0, radius * 0.53, depth);
    float2 bent = xy - normal * bevel * bevel * (13.0 * pixelDensity);
    float2 texel = (bent - crop.xy) * crop.z;
    half3 source = photograph.eval(texel).rgb;
    float imageEdge = min(min(bent.x - imageBounds.x, imageBounds.z - bent.x),
                          min(bent.y - imageBounds.y, imageBounds.w - bent.y));
    float hasImage = smoothstep(0.0, 4.0 * pixelDensity, imageEdge);
    float v = smoothstep(-radius, radius, point.y);
    half3 face = mix(paper.rgb, ink.rgb, half(0.035 + 0.080 * (1.0 - v)));
    float clarity = (0.24 + 0.40 * bevel - 0.04 * expansion) * hasImage;
    face = mix(face, source, half(clarity));
    float edge = 1.0 - smoothstep(0.1, 1.3 * pixelDensity, depth);
    float glint = pow(max(dot(normal, float2(-0.58, -0.81)), 0.0), 2.0);
    float reflection = edge * (0.13 + 0.43 * glint);
    half3 light = mix(half3(1.0), ink.rgb, half(0.20));
    float innerShadow = smoothstep(0.4, 1.5, depth / pixelDensity)
                       * (1.0 - smoothstep(2.0, 5.0, depth / pixelDensity))
                       * max(normal.y, 0.0);
    face = mix(face, paper.rgb, half(innerShadow * 0.55));
    return half4(mix(face, light, half(reflection)), 1.0);
}
"""
