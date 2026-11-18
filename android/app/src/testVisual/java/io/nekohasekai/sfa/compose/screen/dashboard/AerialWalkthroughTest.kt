package io.nekohasekai.sfa.compose.screen.dashboard

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Profile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * A short walkthrough of the city-first home page, frame by frame: connect, open the node sheet,
 * switch to Global, pick another node. The home pieces, node list and sheet are the app's own
 * composables driven through their own click handlers; the title row and tab bar belong to the
 * activity's frame and are drawn here as stand-ins. A soft dot marks each tap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = Application::class, sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class AerialWalkthroughTest {
    @get:Rule val compose = createComposeRule()

    private val paper = Color(0xFFF4EFE6)
    private val inkDay = Color(0xFF17222B)
    private val nodes = listOf(
        Profile(id = 1, userOrder = 0, name = "38机房IP"),
        Profile(id = 2, userOrder = 1, name = "美国"),
        Profile(id = 3, userOrder = 2, name = "英国"),
    )

    @Test fun night() = walk("night", "los-angeles-griffith-night.webp", lightInk = true, time = "4:49 AM")

    @Test fun day() = walk("day", "los-angeles-griffith-day.webp", lightInk = false, time = "10:49 AM")

    private fun walk(name: String, image: String, lightInk: Boolean, time: String) {
        val folder = System.getProperty("knine.previewDir") ?: return
        val out = File(folder, "walkthrough-$name").apply { mkdirs() }
        // The node list reads app-wide settings: attach the app's own Application without its onCreate.
        val app = io.nekohasekai.sfa.Application()
        if (app.baseContext == null) {
            io.nekohasekai.sfa.Application::class.java.getDeclaredMethod("attachBaseContext", android.content.Context::class.java).apply {
                isAccessible = true
            }.invoke(app, org.robolectric.RuntimeEnvironment.getApplication())
        }
        io.nekohasekai.sfa.Application.application = app
        out.listFiles()?.filter { it.name.startsWith("f") && it.name.endsWith(".jpg") }?.forEach { it.delete() }
        compose.mainClock.autoAdvance = false
        listOf(1L to listOf(96, 104, 92), 2L to listOf(142, 150, 138)).forEach { (id, samples) ->
            samples.forEach { NodeLatency.recordTcp(id, LatencySample(it)) }
        }
        NodeLatency.recordTcp(3L, LatencySample(null, "timeout"))
        NodeLatency.recordTcp(3L, LatencySample(null, "timeout"))

        var status by mutableStateOf(Status.Stopped)
        var started by mutableStateOf<Long?>(null)
        var sheet by mutableStateOf(false)
        var mode by mutableStateOf("Rule")
        var selected by mutableStateOf(1L)
        var tap by mutableStateOf<Offset?>(null)

        compose.setContent {
            val context = LocalContext.current
            val art = remember { context.assets.open("wallpaper/images/$image").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
            val ink = if (lightInk) paper else inkDay
            MaterialTheme(colorScheme = if (lightInk) darkColorScheme(surface = Color(0xFF101722), onSurface = paper) else lightColorScheme(surface = Color(0xFFF2F1EC), onSurface = inkDay)) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    Box(Modifier.fillMaxSize()) {
                        Image(art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        TitleRow(ink)
                        CityLabel("Los Angeles", "United States", time, Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = 96.dp))
                        val chosen = nodes.first { it.id == selected }
                        Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 96.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AerialConnect(status, onStart = { status = Status.Starting }, onStop = { status = Status.Stopped })
                            AerialStatus(status, started)
                            Spacer(Modifier.height(4.dp))
                            NodePillContent(
                                name = chosen.name,
                                flag = io.nekohasekai.sfa.compose.util.FlagIcons.codeFor(chosen.icon, chosen.name),
                                reading = NodeLatency[chosen.id],
                                empty = false,
                                onClick = { sheet = true },
                            )
                        }
                        val groups = listOf(NodeGroup("local", "本地节点", null, true, nodes))
                        val pager = rememberPagerState { groups.size }
                        NodeSheet(
                            visible = sheet,
                            onDismiss = { sheet = false },
                            bottomInset = 72.dp,
                            modes = listOf("Rule", "Global"),
                            selectedMode = mode,
                            onMode = { mode = it },
                        ) {
                            NodeDeck(
                                groups = groups,
                                pagerState = pager,
                                selectedId = selected,
                                clear = true,
                                editing = null,
                                onEditingChange = {},
                                floating = true,
                                onSelect = { selected = it },
                                onEdit = {},
                                onOpenDial = {},
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TabBar(ink, Modifier.align(Alignment.BottomCenter))
                        tap?.let { at ->
                            Canvas(Modifier.fillMaxSize()) {
                                // The finger's mark in the scene's own ink, so it shows by day as well as by night.
                                drawCircle(ink.copy(alpha = 0.28f), radius = 26.dp.toPx(), center = at)
                                drawCircle(ink.copy(alpha = 0.6f), radius = 26.dp.toPx(), center = at, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                            }
                        }
                    }
                }
            }
        }

        var frame = 0
        // 25 frames a second: each step of the script lasts count × 80 ms, drawn every 40 ms.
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

        shoot(10)
        press(compose.onNode(hasContentDescription("Connect")))
        shoot(16)
        status = Status.Started
        started = System.currentTimeMillis()
        shoot(18)
        press(compose.onNode(hasText("38机房IP") and hasClickAction()))
        shoot(14)
        press(compose.onNode(hasText("Global") and hasClickAction()))
        shoot(8)
        press(compose.onNode(hasText("美国") and hasClickAction()))
        shoot(5)
        sheet = false
        shoot(18)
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
