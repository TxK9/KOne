package io.nekohasekai.sfa.compose.screen.dashboard

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.component.KnineNavRow
import io.nekohasekai.sfa.compose.component.KnineRowGroup
import io.nekohasekai.sfa.compose.component.KonePageTitle
import io.nekohasekai.sfa.constant.Status
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * Native renders of the city-first home page over bundled city artwork. The connect ring, status
 * line, node pill, city label, page title and rows are the app's own composables; the top bar and
 * the tab bar belong to the activity's frame, so they are drawn here as plain stand-ins.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = Application::class, sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class AerialHomeVisualTest {
    @get:Rule val compose = createComposeRule()

    private val paper = Color(0xFFF4EFE6)
    private val inkDay = Color(0xFF17222B)

    private fun save(name: String) {
        compose.mainClock.advanceTimeBy(1_200)
        val folder = System.getProperty("knine.previewDir") ?: return
        val dir = File(folder).apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun City(image: String, lightInk: Boolean, content: @Composable () -> Unit) {
        val context = LocalContext.current
        val art = remember(image) { context.assets.open("wallpaper/images/$image").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
        val ink = if (lightInk) paper else inkDay
        MaterialTheme(colorScheme = if (lightInk) darkColorScheme(surface = Color(0xFF101722), onSurface = paper) else lightColorScheme(surface = Color(0xFFF2F1EC), onSurface = inkDay)) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                Box(Modifier.fillMaxSize()) {
                    Image(art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    content()
                }
            }
        }
    }

    /** Stand-ins for the activity's frame: the title row and the tab bar, in the city's ink. */
    @Composable
    private fun Frame(title: @Composable () -> Unit, selected: Int) {
        val ink = LocalContentColor.current
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 24.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { title() }
                Icon(Icons.Default.MoreVert, contentDescription = null, tint = ink, modifier = Modifier.padding(12.dp))
            }
            val tabs = listOf("Home" to Icons.Outlined.Home, "Status" to Icons.Outlined.Article, "Tools" to Icons.Outlined.Build, "Settings" to Icons.Outlined.Settings)
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { index, (label, icon) ->
                    val on = index == selected
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(icon, contentDescription = null, tint = ink.copy(alpha = if (on) 1f else 0.6f))
                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink.copy(alpha = if (on) 1f else 0.6f))
                    }
                }
            }
        }
    }

    @Composable
    private fun Home(status: Status, city: String, country: String, time: String, node: String, flag: String?, reading: NodeReading?) {
        val ink = LocalContentColor.current
        Frame(title = { Text("KOne", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = ink) }, selected = 0)
        Box(Modifier.fillMaxSize()) {
            CityLabel(city, country, time, Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = 96.dp))
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AerialConnect(status, {}, {})
                AerialStatus(status, if (status == Status.Started) System.currentTimeMillis() - 169_000L else null)
                Spacer(Modifier.height(4.dp))
                NodePillContent(node, flag, reading, empty = false, onClick = {})
            }
        }
    }

    @Test fun losAngelesAtNightReady() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            City("los-angeles-griffith-night.webp", lightInk = true) {
                Home(Status.Stopped, "Los Angeles", "United States", "4:49 AM", "38机房IP", null, NodeReading("441 ms", NodeHealth.Good))
            }
        }
        save("aerial-1-los-angeles-ready.png")
    }

    @Test fun newYorkByDayConnected() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            City("east-river-day.webp", lightInk = false) {
                Home(Status.Started, "New York", "United States", "7:49 AM", "美国", "US", NodeReading("182 ms", NodeHealth.Good))
            }
        }
        save("aerial-2-new-york-connected.png")
    }

    @Test fun singaporeAtNightConnecting() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            City("singapore-marina-night.webp", lightInk = true) {
                Home(Status.Starting, "Singapore", "Singapore", "8:49 PM", "38机房IP", null, NodeReading("441 ms", NodeHealth.Good))
            }
        }
        save("aerial-3-singapore-connecting.png")
    }

    @Test fun settingsOverTheCity() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            City("san-francisco-bay-night.webp", lightInk = true) {
                Frame(title = { KonePageTitle("Settings") }, selected = 3)
                Column(Modifier.fillMaxSize().padding(top = 104.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    KnineRowGroup {
                        KnineNavRow(title = "App", icon = Icons.Outlined.PhoneAndroid, supporting = "KOne 1.0.0", onClick = {})
                    }
                    KnineRowGroup {
                        rows(listOf("Service" to Icons.Outlined.Tune, "Routing" to Icons.AutoMirrored.Outlined.AltRoute, "Profile override" to Icons.Outlined.FilterAlt))
                    }
                    KnineRowGroup {
                        rows(listOf("Remote control" to Icons.Outlined.SettingsRemote, "Privilege settings" to Icons.Outlined.AdminPanelSettings))
                    }
                }
            }
        }
        save("aerial-4-settings.png")
    }

    @Composable
    private fun rows(items: List<Pair<String, ImageVector>>) {
        items.forEach { (title, icon) -> KnineNavRow(title = title, icon = icon, onClick = {}) }
    }
}
