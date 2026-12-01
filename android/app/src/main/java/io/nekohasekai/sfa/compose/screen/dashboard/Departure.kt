package io.nekohasekai.sfa.compose.screen.dashboard

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.theme.CityWallpapers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.TimeZone

/*
 * Changing country is a flight. While a place is in view in the node sheet, the board under the
 * city's name announces it (NEXT · TOKYO) and the city stays where it is. Choosing a node there
 * takes off once the sheet is down: a route arcs across the sky with a light running along it,
 * eastward left to right and westward right to left; the board reads LOS ANGELES — TOKYO; the old
 * city blurs out and the new one comes in under its own name; connected, a sweep of light lands
 * with it. A node in the same country only changes gate: its name rolls over, the city stays.
 */

internal object Departures {
    /** A flight; the board shows it at once, the route and the city wait [boarding] ms (the sheet going down). */
    data class Flight(val from: String, val to: String, val eastward: Boolean, val ms: Int?, val boarding: Long, val number: Long)

    /** How long the route takes to cross the sky. */
    const val ROUTE_MS = 1300

    /** When the new city replaces the old one, once the old has begun to blur. */
    private const val SWITCH_MS = 420L

    /** When the board goes back to the city's own time and country. */
    private const val LAND_MS = 2400L

    /** The scene the board announces while a place is in view in the sheet, and its best time. */
    var next by mutableStateOf<String?>(null)
    var nextMs by mutableStateOf<Int?>(null)

    /** The flight in the air, or null. */
    var flight by mutableStateOf<Flight?>(null)
        private set

    private var flights = 0L
    private var journey: Job? = null

    fun announce(scene: String?, ms: Int?) {
        next = scene
        nextMs = ms
    }

    /**
     * Flies from the city on screen to [to]. With the phone's animations off, the new city simply
     * shows. A flight cut short (the page left mid-air) still lands: the new city is shown.
     */
    fun depart(scope: CoroutineScope, context: Context, to: String, ms: Int?, motion: Boolean, boarding: Long = 0L) {
        announce(null, null)
        if (motion && flight?.to == to) return
        // Only the latest selection may change the wallpaper or finish a transition.
        flight = null
        journey?.cancel()
        journey = null
        CityWallpapers.leaving = false
        val from = CityWallpapers.selected
        if (to == from) return
        if (!motion) {
            CityWallpapers.show(to)
            return
        }
        val choices = CityWallpapers.choices(context)
        fun offset(id: String): Int = TimeZone.getTimeZone(choices.firstOrNull { it.id == id }?.zone ?: "UTC").getOffset(System.currentTimeMillis())
        // The board turns from NEXT to the route straight away; the take-off waits for the sheet.
        val flight = Flight(from, to, offset(to) >= offset(from), ms, boarding, ++flights)
        this.flight = flight
        journey = scope.launch {
            try {
                delay(boarding)
                CityWallpapers.leaving = true
                delay(SWITCH_MS)
                CityWallpapers.show(to)
                CityWallpapers.leaving = false
                delay(ROUTE_MS - SWITCH_MS)
                if (CityWallpapers.connected) CityWallpapers.sweep(back = !flight.eastward)
                delay(LAND_MS - ROUTE_MS)
            } finally {
                if (this@Departures.flight == flight) {
                    this@Departures.flight = null
                    CityWallpapers.leaving = false
                    if (CityWallpapers.selected != to) CityWallpapers.show(to)
                }
            }
        }
    }

    /** The board's words for a route or an announcement, the time added only while the line stays short. */
    fun boardLine(words: String, ms: Int?): String = if (ms != null && words.length + 9 <= 30) "$words · $ms MS" else words
}

/**
 * The route across the sky: a hairline arc from one edge to the other, below the city's name and
 * above the skyline, drawn as a light runs along it, then fading once it has landed.
 */
@Composable
internal fun DepartureRoute(modifier: Modifier = Modifier) {
    val flight = Departures.flight ?: return
    val ink = LocalContentColor.current
    val progress = remember(flight) { Animatable(0f) }
    // Nothing shows until take-off, then the route fades once it has landed.
    val shown = remember(flight) { Animatable(0f) }
    LaunchedEffect(flight) {
        delay(flight.boarding)
        shown.snapTo(1f)
        progress.animateTo(1f, tween(Departures.ROUTE_MS, easing = FastOutSlowInEasing))
        shown.animateTo(0f, tween(420))
    }
    val route = remember { Path() }
    val gilt = giltColor()
    Canvas(modifier) {
        if (shown.value <= 0f) return@Canvas
        val margin = 24.dp.toPx()
        val y = size.height * 0.40f
        val left = Offset(margin, y)
        val right = Offset(size.width - margin, y)
        val from = if (flight.eastward) left else right
        val to = if (flight.eastward) right else left
        val control = Offset(size.width / 2f, y - size.height * 0.22f)
        fun at(t: Float): Offset {
            val u = 1f - t
            return from * (u * u) + control * (2f * u * t) + to * (t * t)
        }
        val t = progress.value
        val fade = shown.value
        val tip = at(t)
        val handle = from + (control - from) * t
        route.reset()
        route.moveTo(from.x, from.y)
        route.quadraticTo(handle.x, handle.y, tip.x, tip.y)
        drawCircle(gilt.copy(alpha = 0.75f * fade), 3.4.dp.toPx(), from, style = Stroke(1.dp.toPx()))
        drawCircle(gilt.copy(alpha = 0.55f * fade), 3.4.dp.toPx(), to, style = Stroke(1.dp.toPx()))
        drawPath(route, ink.copy(alpha = 0.76f * fade), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(gilt.copy(alpha = 0.26f * fade), radius = 7.dp.toPx(), center = tip)
        drawCircle(ink.copy(alpha = fade), radius = 3.4.dp.toPx(), center = tip)
    }
}
