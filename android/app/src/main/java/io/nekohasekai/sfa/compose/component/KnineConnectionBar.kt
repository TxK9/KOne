package io.nekohasekai.sfa.compose.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.nekohasekai.sfa.R
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import io.nekohasekai.sfa.compose.screen.dashboard.KnineArrive
import io.nekohasekai.sfa.compose.screen.dashboard.StatusDot
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.theme.cityGlass
import io.nekohasekai.sfa.compose.screen.dashboard.knineTone
import io.nekohasekai.sfa.compose.screen.dashboard.rememberMotionOn
import io.nekohasekai.sfa.compose.theme.BackdropContrastScope
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import io.nekohasekai.sfa.compose.theme.WallpaperGlass
import io.nekohasekai.sfa.compose.theme.controlGlass
import io.nekohasekai.sfa.constant.Status
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KnineStartAction(onClick: () -> Unit) {
    KnineConnectAction(Status.Stopped, onStart = onClick, onStop = {})
}

/**
 * [KnineStartAction]'s look for every service state. The photo dashboard passes
 * [glass] = false: no underlay at all, the label's glow alone keeps it readable.
 */
@Composable
fun KnineConnectAction(status: Status, onStart: () -> Unit, onStop: () -> Unit, glass: Boolean = true) {
    val label = when (status) {
        Status.Stopped -> stringResource(R.string.knine_connect)
        Status.Starting -> stringResource(R.string.status_starting)
        Status.Started -> stringResource(R.string.knine_disconnect)
        Status.Stopping -> stringResource(R.string.status_stopping)
    }
    BackdropContrastScope {
        val material = if (glass) Modifier.controlGlass(knineTone(), opacity = 0.86f) else Modifier
        ExtendedFloatingActionButton(
            modifier = material.semantics { contentDescription = label },
            shape = CircleShape,
            onClick = {
                when (status) {
                    Status.Stopped -> onStart()
                    Status.Started -> onStop()
                    else -> Unit
                }
            },
            icon = { PowerSeal(status) },
            text = {
                // The words change in place: the old ones lift away, the new settle from below,
                // and the action widens or narrows to them without a jump.
                AnimatedContent(
                    targetState = label,
                    transitionSpec = {
                        (slideInVertically(tween(320, easing = KnineArrive)) { it / 3 } + fadeIn(tween(240, delayMillis = 80))) togetherWith
                            (slideOutVertically(tween(200)) { -it / 3 } + fadeOut(tween(140))) using
                            SizeTransform(clip = false) { _, _ -> tween(320, easing = KnineArrive) }
                    },
                    label = "connectLabel",
                ) { shown -> Text(shown, fontWeight = FontWeight.SemiBold, emphasized = true) }
            },
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        )
    }
}

private const val SEAL_ALPHA = 0.42f

/**
 * The power glyph and its seal, a hairline ring in the glyph's ink. It breathes while the
 * connection is made or taken down, is pressed into place once the connection holds, and lifts
 * away when it stops. At rest there is no ring: the original ⏻ alone. With the phone's animations
 * off the ring simply shows or not.
 */
@Composable
private fun PowerSeal(status: Status) {
    val ink = LocalContentColor.current
    val moving = rememberMotionOn()
    val ringAlpha = remember { Animatable(if (status == Status.Started) SEAL_ALPHA else 0f) }
    val ringScale = remember { Animatable(1f) }
    LaunchedEffect(status, moving) {
        when (status) {
            Status.Starting, Status.Stopping -> {
                if (!moving) {
                    ringScale.snapTo(1f)
                    ringAlpha.snapTo(SEAL_ALPHA * 0.6f)
                    return@LaunchedEffect
                }
                while (true) {
                    coroutineScope {
                        launch { ringAlpha.animateTo(SEAL_ALPHA, tween(1000, easing = FastOutSlowInEasing)) }
                        ringScale.animateTo(1.08f, tween(1000, easing = FastOutSlowInEasing))
                    }
                    coroutineScope {
                        launch { ringAlpha.animateTo(0.12f, tween(1000, easing = FastOutSlowInEasing)) }
                        ringScale.animateTo(0.9f, tween(1000, easing = FastOutSlowInEasing))
                    }
                }
            }
            Status.Started -> {
                // Already pressed, as when the page comes back while connected: nothing to replay.
                if (ringAlpha.value >= SEAL_ALPHA && ringScale.value == 1f) return@LaunchedEffect
                ringScale.snapTo(1.4f)
                coroutineScope {
                    launch { ringAlpha.animateTo(SEAL_ALPHA, tween(420, easing = KnineArrive)) }
                    ringScale.animateTo(1f, tween(560, easing = KnineArrive))
                }
            }
            Status.Stopped -> {
                coroutineScope {
                    launch { ringAlpha.animateTo(0f, tween(360)) }
                    ringScale.animateTo(1.24f, tween(360, easing = KnineArrive))
                }
                ringScale.snapTo(1f)
            }
        }
    }
    Box(
        Modifier
            .size(20.dp)
            .drawBehind {
                val alpha = ringAlpha.value
                if (alpha > 0.005f) {
                    drawCircle(ink.copy(alpha = alpha), radius = 12.dp.toPx() * ringScale.value, style = Stroke(width = 1.dp.toPx()))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(20.dp), emphasized = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnineConnectionBar(
    visible: Boolean,
    serviceStatus: Status,
    startTime: Long?,
    groupsCount: Int,
    hasGroups: Boolean,
    onGroupsClick: () -> Unit,
    connectionsCount: Int,
    onConnectionsClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
    homeStatus: String = "",
    homeStatusAlpha: Float = 1f,
    onHomeClick: () -> Unit = {},
    onHeightChanged: (Int) -> Unit = {},
    nodeName: String = "",
    nodeFlag: String? = null,
    onOpen: (() -> Unit)? = null,
) {
    // The connection as one small capsule of the tab bar's own glass, floating just over it, as a
    // player's is over its tabs: the node, the state and the clock, and the power at its end. A tap
    // anywhere else opens the Status page, which grows up out of it.
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = 420f)) { it / 2 } +
            fadeIn(tween(220)) +
            androidx.compose.animation.scaleIn(spring(dampingRatio = 0.82f, stiffness = 420f), initialScale = 0.92f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
        exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160)) +
            androidx.compose.animation.scaleOut(tween(200), targetScale = 0.94f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
        modifier = modifier,
    ) {
        BackdropContrastScope {
            val ink = MaterialTheme.colorScheme.onSurface
            val dark = ink.luminance() > 0.5f
            val started = serviceStatus == Status.Started
            val statusLabel = when (serviceStatus) {
                Status.Started -> stringResource(R.string.kone_dashboard_connected)
                Status.Starting -> stringResource(R.string.status_starting)
                Status.Stopping -> stringResource(R.string.status_stopping)
                else -> ""
            }
            val openLabel = stringResource(R.string.knine_connection_status)
            Box(
                Modifier.fillMaxWidth()
                    .onSizeChanged { onHeightChanged(it.height) }
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.widthIn(max = 404.dp).fillMaxWidth().heightIn(min = 56.dp)
                        .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.26f), spotColor = Color.Black.copy(alpha = 0.34f))
                        .clip(CircleShape)
                        .cityGlass(CircleShape, dark = dark, tint = if (dark) 0.40f else 0.56f, clear = true)
                        .then(
                            if (onOpen != null) Modifier.pressable(onClick = onOpen, onClickLabel = openLabel, pressedScale = 0.975f, pressedAlpha = 0.94f)
                            else Modifier,
                        )
                        .padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The dashboard's own dot: it breathes while connecting and pulses once connected.
                    StatusDot(started = started, busy = !started && statusLabel.isNotEmpty())
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (nodeFlag != null) {
                                io.nekohasekai.sfa.compose.util.FlagGlyph(nodeFlag, size = 14.dp)
                                Spacer(Modifier.width(7.dp))
                            }
                            AnimatedContent(
                                targetState = nodeName.ifBlank { statusLabel },
                                transitionSpec = { fadeIn(tween(240, delayMillis = 60)) togetherWith fadeOut(tween(160)) },
                                label = "capsuleNode",
                            ) { shown ->
                                Text(shown, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val quiet = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "lnum, tnum")
                            AnimatedContent(
                                targetState = statusLabel,
                                transitionSpec = { fadeIn(tween(240, delayMillis = 60)) togetherWith fadeOut(tween(160)) },
                                label = "capsuleState",
                            ) { shown ->
                                Text(shown, style = quiet, maxLines = 1, softWrap = false, modifier = Modifier.alpha(0.66f))
                            }
                            if (startTime != null) {
                                Text("  ·  ", style = quiet, maxLines = 1, modifier = Modifier.alpha(0.4f))
                                StableUptimeText(startTime, quiet)
                            }
                            if (homeStatus.isNotBlank()) {
                                // Home as one small glyph, its state for screen readers: the line has no room for the words.
                                Spacer(Modifier.width(10.dp))
                                Icon(Icons.Outlined.Home, contentDescription = homeStatus, modifier = Modifier.size(14.dp).alpha(0.66f * homeStatusAlpha))
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    StopConnectionAction(stringResource(R.string.knine_disconnect), serviceStatus != Status.Stopping, onStopClick)
                }
            }
        }
    }
}

/** The bar's one size: the reading face, small and plain, its figures all one width so the clock stands still. */
private val barCaps: androidx.compose.ui.text.TextStyle
    @Composable get() = MaterialTheme.typography.labelLarge.copy(
        fontSize = androidx.compose.ui.unit.TextUnit(13.5f, androidx.compose.ui.unit.TextUnitType.Sp),
        letterSpacing = androidx.compose.ui.unit.TextUnit(0.1f, androidx.compose.ui.unit.TextUnitType.Sp),
        fontFeatureSettings = "lnum, tnum",
        fontWeight = FontWeight.Medium,
    )

/** A count beside its glyph; a tap opens its sheet, and a screen reader hears the count and its name. */
@Composable
private fun ConnectionMetric(icon: androidx.compose.ui.graphics.vector.ImageVector, count: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "$count $label" }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp).alpha(0.7f))
        Text(count.toString(), style = barCaps, maxLines = 1, softWrap = false)
    }
}

/** The power alone, as on the home page's ring; its name is for screen readers. */
@Composable
private fun StopConnectionAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.PowerSettingsNew, contentDescription = label, modifier = Modifier.size(19.dp).alpha(if (enabled) 1f else 0.45f))
    }
}

/** Milliseconds until the uptime clock shows its next second, so it neither drifts nor skips one. */
internal fun untilNextSecond(now: Long, startTime: Long): Long = 1_000 - Math.floorMod(now - startTime, 1_000L)

@Composable
private fun StableUptimeText(startTime: Long, style: androidx.compose.ui.text.TextStyle = barCaps) {
    var currentTime by remember(startTime) { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(startTime, lifecycle) {
        // Only while KOne is in view: in the background a once-a-second timer wakes it for nothing.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentTime = System.currentTimeMillis()
                delay(untilNextSecond(currentTime, startTime))
            }
        }
    }
    val elapsed = ((currentTime - startTime) / 1_000).coerceAtLeast(0)
    val hours = elapsed / 3_600
    val minutes = elapsed % 3_600 / 60
    val seconds = elapsed % 60
    val clock = "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    val elapsedLabel = stringResource(R.string.kone_clock_accessibility, hours, minutes, seconds)
    Text(
        text = clock,
        style = style,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.alpha(0.66f).clearAndSetSemantics { contentDescription = elapsedLabel },
    )
}
