package io.nekohasekai.sfa.compose.navigation

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.screen.dashboard.giltInk
import io.nekohasekai.sfa.compose.screen.dashboard.knineTone
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics
import io.nekohasekai.sfa.compose.theme.cityGlass
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal class NavigationBackdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Unspecified)
}

@Composable
internal fun rememberNavigationBackdrop(): NavigationBackdrop? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val graphics = rememberGraphicsLayer()
    return remember(graphics) { NavigationBackdrop(graphics) }
}

/** Reuse the page's display list for the small blur strip under the floating bar. */
internal fun Modifier.navigationBackdrop(backdrop: NavigationBackdrop?): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.origin = it.positionInRoot() }.drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }
}

@Composable
internal fun KoneNavigationBar(
    currentRoute: String,
    hasUpdate: Boolean,
    toolErrors: Int,
    toolUnread: Int,
    backdrop: NavigationBackdrop?,
    onNavigate: (Screen) -> Unit,
) {
    val ink = LocalContentColor.current
    val surface = knineTone()
    val accent = giltInk()
    val haptics = rememberHaptics()
    val active = bottomNavigationScreens.indexOfFirst { it.route == currentRoute }

    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        // A floating capsule of glass: the city behind it softened (cityGlass), then the page itself
        // blurred where it scrolls under, and the selected tab raised in a brighter bubble.
        val dark = ink.luminance() > 0.5f
        BoxWithConstraints(
            Modifier.widthIn(max = 404.dp).fillMaxWidth()
                .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
                .clip(CircleShape)
                // Clear glass: the city shows through it as it is; only the page scrolling under is softened.
                .cityGlass(CircleShape, dark = dark, tint = if (backdrop != null) 0.36f else 0.6f, clear = true),
        ) {
            if (backdrop != null) {
                var origin by remember { mutableStateOf(Offset.Unspecified) }
                val radius = with(LocalDensity.current) { 13.dp.toPx() }
                val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
                Canvas(Modifier.matchParentSize().onGloballyPositioned { origin = it.positionInRoot() }
                    .graphicsLayer { renderEffect = blur }) {
                    if (origin.isSpecified && backdrop.origin.isSpecified && backdrop.layer.size.width > 0) {
                        val relative = backdrop.origin - origin
                        translate(relative.x, relative.y) { drawLayer(backdrop.layer) }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 5.dp)) {
                val slot = maxWidth / bottomNavigationScreens.size
                // The bubble moves like a drop of liquid: the edge it travels towards springs ahead
                // quickly, the far edge follows more slowly, so it stretches and then draws itself
                // back into shape on the new tab.
                val target = active.coerceAtLeast(0)
                var settled by remember { mutableIntStateOf(target) }
                val heading = target - settled
                LaunchedEffect(target) {
                    kotlinx.coroutines.delay(520)
                    settled = target
                }
                val lead = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.7f, stiffness = 760f)
                val trail = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.8f, stiffness = 240f)
                val left by animateDpAsState(slot * target, if (heading > 0) trail else lead, label = "bubbleLeft")
                val right by animateDpAsState(slot * (target + 1), if (heading > 0) lead else trail, label = "bubbleRight")
                // A soft click each time the bubble's middle passes a tab, as a crown's detents.
                val density = LocalDensity.current
                LaunchedEffect(slot) {
                    snapshotFlow { with(density) { ((left + right) / 2 / slot).toInt() } }
                        .drop(1)
                        .collect { haptics.tick() }
                }
                if (active >= 0) {
                    Box(
                        Modifier.matchParentSize().offset { androidx.compose.ui.unit.IntOffset(left.roundToPx(), 0) },
                    ) {
                        // A bubble of brighter glass, lifted by a soft shadow and rimmed with light.
                        Box(Modifier.fillMaxHeight().width(right - left).padding(horizontal = 2.dp)
                            .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (dark) 0.22f else 0.78f),
                                        Color.White.copy(alpha = if (dark) 0.10f else 0.48f),
                                    ),
                                ),
                                CircleShape,
                            )
                            .border(
                                0.8.dp,
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = if (dark) 0.45f else 0.95f), Color.White.copy(alpha = 0.08f)),
                                ),
                                CircleShape,
                            ))
                    }
                }
                Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                    bottomNavigationScreens.forEachIndexed { index, screen ->
                        val on = index == active
                        val label = stringResource(screen.titleRes)
                        val tint = if (on) accent else ink.copy(alpha = 0.78f)
                        Column(
                            Modifier.weight(1f).heightIn(min = 49.dp).pressable(
                                // The bubble's detents give the clicks as it travels, so the tap itself stays quiet.
                                onClick = { onNavigate(screen) },
                                role = Role.Tab,
                                pressedScale = 0.955f,
                                pressedAlpha = 0.90f,
                            ).semantics { selected = on }.padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            BadgedBox(badge = {
                                when {
                                    screen == Screen.Settings && hasUpdate ->
                                        Badge(containerColor = MaterialTheme.colorScheme.primary)
                                    screen == Screen.Tools && toolErrors > 0 ->
                                        Badge(containerColor = MaterialTheme.colorScheme.error) { Text("!") }
                                    screen == Screen.Tools && toolUnread > 0 ->
                                        Badge(containerColor = MaterialTheme.colorScheme.error) { Text("$toolUnread") }
                                }
                            }) {
                                val icon = when (screen) {
                                    Screen.Dashboard -> Icons.Outlined.Home
                                    Screen.Log -> Icons.Outlined.GraphicEq
                                    Screen.Tools -> Icons.Outlined.Tune
                                    Screen.Settings -> Icons.Outlined.Settings
                                    else -> screen.icon
                                }
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (on) ink else tint,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
