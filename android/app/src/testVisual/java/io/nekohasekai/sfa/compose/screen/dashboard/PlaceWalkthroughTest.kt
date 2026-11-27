package io.nekohasekai.sfa.compose.screen.dashboard

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Profile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * 120 nodes in 13 countries, chosen by place: open the sheet, look at Japan (the city behind
 * becomes Tokyo), take its fastest node. The home pieces and the place sheet are the app's own
 * composables driven through their own handlers. Two things are stand-ins: the activity's title
 * row and tab bar, and the city change, which the app does in its wallpaper engine
 * (CityWallpapers.preview) and this render does as a cross-fade between the same artworks.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = Application::class, sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class PlaceWalkthroughTest {
    @get:Rule val compose = createComposeRule()

    private val paper = Color(0xFFF4EFE6)
    private val inkDay = Color(0xFF17222B)

    private data class Spread(val country: String, val cities: List<String>, val count: Int, val base: Int)

    private val spread = listOf(
        Spread("美国", listOf("洛杉矶", "圣何塞", "纽约", "西雅图", "达拉斯"), 28, 138),
        Spread("日本", listOf("东京", "大阪"), 18, 64),
        Spread("新加坡", listOf("樟宜", "裕廊"), 14, 58),
        Spread("香港", listOf("九龙", "沙田"), 12, 38),
        Spread("英国", listOf("伦敦"), 9, 212),
        Spread("德国", listOf("法兰克福"), 8, 186),
        Spread("韩国", listOf("首尔"), 7, 78),
        Spread("台湾", listOf("台北"), 6, 52),
        Spread("加拿大", listOf("多伦多"), 5, 160),
        Spread("法国", listOf("巴黎"), 4, 204),
        Spread("澳大利亚", listOf("悉尼"), 4, 168),
        Spread("墨西哥", listOf("墨西哥城"), 3, 122),
        Spread("荷兰", listOf("阿姆斯特丹"), 2, 196),
    )

    private val nodes: List<Profile> = buildList {
        var id = 1L
        spread.forEach { s ->
            repeat(s.count) { n ->
                add(Profile(id = id, userOrder = id, name = "${s.country} ${s.cities[n % s.cities.size]} %02d".format(n / s.cities.size + 1)))
                id++
            }
        }
    }

    private fun latencyOf(profile: Profile): Int? {
        val s = spread.first { profile.name.startsWith(it.country) }
        if (profile.id % 17 == 0L) return null
        return s.base + ((profile.id * 37) % 48).toInt()
    }

    @Test fun namesDropTheirCountryUnderAPlace() {
        assertEquals("洛杉矶 03", shortName("美国 洛杉矶 03", "US"))
        assertEquals("东京 05", shortName("🇯🇵 日本 东京 05", "JP"))
        assertEquals("Tokyo-05", shortName("JP-Tokyo-05", "JP"))
        assertEquals("美国", shortName("美国", "US"))
        val places = nodePlaces(nodes, chinese = true, elsewhere = "其他") { id -> nodes.first { it.id == id }.let { p -> latencyOf(p)?.let { NodeReading("$it ms", NodeHealth.Good) } } }
        assertEquals(13, places.size)
        assertEquals("香港", places.first().name)
        assertEquals(120, places.sumOf { it.nodes.size })
    }

    @Test fun night() = walk("night", "los-angeles-griffith-night.webp", "tokyo-bay-night.webp", lightInk = true, laTime = "4:49 AM", tokyoTime = "9:49 PM")

    @Test fun day() = walk("day", "los-angeles-griffith-day.webp", "tokyo-bay-day.webp", lightInk = false, laTime = "4:49 PM", tokyoTime = "9:49 AM")

    private fun walk(name: String, losAngeles: String, tokyo: String, lightInk: Boolean, laTime: String, tokyoTime: String) {
        val folder = System.getProperty("knine.previewDir") ?: return
        val out = File(folder, "places-$name").apply { mkdirs() }
        out.listFiles()?.filter { it.name.endsWith(".jpg") }?.forEach { it.delete() }
        val app = io.nekohasekai.sfa.Application()
        if (app.baseContext == null) {
            io.nekohasekai.sfa.Application::class.java.getDeclaredMethod("attachBaseContext", android.content.Context::class.java).apply {
                isAccessible = true
            }.invoke(app, org.robolectric.RuntimeEnvironment.getApplication())
        }
        io.nekohasekai.sfa.Application.application = app
        compose.mainClock.autoAdvance = false
        nodes.forEach { node ->
            val ms = latencyOf(node)
            repeat(3) { NodeLatency.recordTcp(node.id, LatencySample(ms, if (ms == null) "timeout" else null)) }
        }

        var selected by mutableStateOf(nodes.first { it.name == "美国 洛杉矶 03" }.id)
        var sheet by mutableStateOf(false)
        var place by mutableStateOf<String?>("US")
        var city by mutableStateOf("US")
        var tap by mutableStateOf<Offset?>(null)
        val started = System.currentTimeMillis() - 754_000L

        compose.setContent {
            val context = LocalContext.current
            val la = remember { context.assets.open("wallpaper/images/$losAngeles").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
            val jp = remember { context.assets.open("wallpaper/images/$tokyo").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
            val ink = if (lightInk) paper else inkDay
            val shownCity = if (sheet) (place ?: city) else city
            MaterialTheme(colorScheme = if (lightInk) darkColorScheme(surface = Color(0xFF101722), onSurface = paper) else lightColorScheme(surface = Color(0xFFF2F1EC), onSurface = inkDay)) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    Box(Modifier.fillMaxSize()) {
                        Crossfade(targetState = shownCity == "JP", animationSpec = tween(700), label = "city") { japan ->
                            Image(if (japan) jp else la, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        TitleRow(ink)
                        AnimatedContent(
                            targetState = shownCity == "JP",
                            transitionSpec = { fadeIn(tween(600, delayMillis = 120)) togetherWith fadeOut(tween(320)) },
                            label = "label",
                            modifier = Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = 96.dp),
                        ) { japan ->
                            if (japan) CityLabel("Tokyo", "Japan", tokyoTime) else CityLabel("Los Angeles", "United States", laTime)
                        }
                        val chosen = nodes.first { it.id == selected }
                        Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 96.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AerialConnect(Status.Started, {}, {})
                            AerialStatus(Status.Started, started)
                            Spacer(Modifier.height(4.dp))
                            NodePillContent(chosen.name, FlagIcons.codeFor(chosen.icon, chosen.name), NodeLatency[chosen.id], empty = false, onClick = { sheet = true })
                        }
                        NodeSheet(
                            visible = sheet,
                            onDismiss = { sheet = false },
                            bottomInset = 72.dp,
                            modes = listOf("Rule", "Global"),
                            selectedMode = "Rule",
                            onMode = {},
                        ) {
                            PlaceDeck(
                                profiles = nodes,
                                selectedId = selected,
                                onSelect = { id ->
                                    selected = id
                                    city = FlagIcons.codeFor(null, nodes.first { it.id == id }.name) ?: city
                                },
                                onEdit = {},
                                onFocus = { place = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TabBar(ink, Modifier.align(Alignment.BottomCenter))
                        tap?.let { at ->
                            Canvas(Modifier.fillMaxSize()) {
                                drawCircle(ink.copy(alpha = 0.28f), radius = 26.dp.toPx(), center = at)
                                drawCircle(ink.copy(alpha = 0.6f), radius = 26.dp.toPx(), center = at, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                            }
                        }
                    }
                }
            }
        }

        var frame = 0
        fun shoot(count: Int) = repeat(count * 2) {
            compose.mainClock.advanceTimeBy(40)
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            File(out, "f%04d.jpg".format(frame++)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }
        fun press(node: SemanticsNodeInteraction) {
            tap = node.fetchSemanticsNode().boundsInRoot.center
            shoot(4)
            node.performClick()
            shoot(2)
            tap = null
        }

        shoot(8)
        press(compose.onNode(hasText("美国 洛杉矶 03") and hasClickAction()))
        shoot(16)
        // A finger sweeps the strip back towards the fastest places, then taps Japan.
        val strip = compose.onNodeWithTag(PLACE_STRIP_TAG)
        val bounds = strip.fetchSemanticsNode().boundsInRoot
        tap = Offset(bounds.left + bounds.width * 0.3f, bounds.center.y)
        strip.performTouchInput { swipe(Offset(width * 0.3f, height / 2f), Offset(width * 0.9f, height / 2f), durationMillis = 360) }
        tap = null
        shoot(10)
        strip.performScrollToNode(hasText("Japan"))
        shoot(4)
        press(compose.onNode(hasText("Japan") and hasClickAction()))
        shoot(20)
        press(compose.onNode(hasText("Fastest") and hasClickAction()))
        shoot(5)
        sheet = false
        shoot(20)
    }

    @Composable
    private fun TitleRow(ink: Color) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 24.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("KOne", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f))
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = ink, modifier = Modifier.padding(12.dp))
        }
    }

    @Composable
    private fun TabBar(ink: Color, modifier: Modifier) {
        val tabs = listOf("Home" to Icons.Outlined.Home, "Status" to Icons.AutoMirrored.Outlined.Article, "Tools" to Icons.Outlined.Build, "Settings" to Icons.Outlined.Settings)
        Row(modifier.fillMaxWidth().height(72.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { index, (label, icon) ->
                val on = index == 0
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(icon, contentDescription = null, tint = ink.copy(alpha = if (on) 1f else 0.6f))
                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink.copy(alpha = if (on) 1f else 0.6f))
                }
            }
        }
    }
}
