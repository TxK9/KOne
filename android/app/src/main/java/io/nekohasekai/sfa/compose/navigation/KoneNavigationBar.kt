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
import io.nekohasekai.sfa.compose.theme.controlGlass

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
        BoxWithConstraints(Modifier.widthIn(max = 404.dp).fillMaxWidth().clip(CircleShape)) {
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
                .controlGlass(surface, opacity = if (backdrop != null) 0.82f else 0.97f)
                .padding(horizontal = 4.dp, vertical = 3.dp)) {
                val slot = maxWidth / bottomNavigationScreens.size
                val x by animateDpAsState(
                    targetValue = slot * active.coerceAtLeast(0),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium),
                    label = "active tab",
                )
                if (active >= 0) {
                    Box(
                        Modifier.matchParentSize().offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) },
                    ) {
                        Box(Modifier.fillMaxHeight().width(slot).padding(horizontal = 2.dp)
                            .background(ink.copy(alpha = 0.11f), CircleShape))
                    }
                }
                Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                    bottomNavigationScreens.forEachIndexed { index, screen ->
                        val on = index == active
                        val label = stringResource(screen.titleRes)
                        val tint = if (on) accent else ink.copy(alpha = 0.78f)
                        Column(
                            Modifier.weight(1f).heightIn(min = 49.dp).pressable(
                                onClick = {
                                    if (!on) haptics.tick()
                                    onNavigate(screen)
                                },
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
