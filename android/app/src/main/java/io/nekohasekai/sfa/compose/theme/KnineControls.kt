package io.nekohasekai.sfa.compose.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** The readable surface colour behind the current wallpaper's ink. */
@Composable
internal fun knineSurface(): Color {
    LocalBackdrop.current?.let { return Color(it.theme.readingSurface) }
    val surface = MaterialTheme.colorScheme.surface
    if (surface.alpha > 0.5f) return surface
    // Glass sheets clear their surface colour; use the matching reading surface instead.
    val lightInk = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    return Color(if (lightInk) KninePalette.DARK_READING_SURFACE else KninePalette.LIGHT_READING_SURFACE)
}

/**
 * A row of choices; a light knob springs under the selected one. With no valid [selected] there is
 * no knob, and an option [optionEnabled] refuses is dimmed and cannot be picked.
 */
@Composable
fun KnineSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    optionEnabled: (Int) -> Boolean = { true },
) {
    val ink = LocalContentColor.current
    val surface = knineSurface()
    val density = LocalDensity.current
    val bounds = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val target = bounds[selected]
    val knobX by animateDpAsState(
        with(density) { (target?.first ?: 0).toDp() },
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "knobX",
    )
    val knobW by animateDpAsState(
        with(density) { (target?.second ?: 0).toDp() },
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "knobW",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ink.copy(alpha = 0.07f))
            .padding(3.dp),
    ) {
        if (target != null) {
            Box(
                Modifier
                    .offset(x = knobX)
                    .width(knobW)
                    .height(32.dp)
                    .shadow(1.dp, RoundedCornerShape(9.dp))
                    .background(surface, RoundedCornerShape(9.dp))
                    // Edged in a gilt hairline, as a chosen card is in a fine box.
                    .border(0.7.dp, Color(KninePalette.gilt(ink.luminance() > 0.5f)).copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEachIndexed { index, label ->
                val enabled = optionEnabled(index)
                Box(
                    Modifier
                        .height(32.dp)
                        .widthIn(min = 40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .onGloballyPositioned { bounds[index] = it.boundsInParentX() }
                        .selectable(selected = index == selected, enabled = enabled, role = Role.RadioButton) { onSelect(index) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BackdropText(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        color = if (enabled) Color.Unspecified else ink.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

private fun LayoutCoordinates.boundsInParentX(): Pair<Int, Int> = positionInParent().x.roundToInt() to size.width

/** A small switch whose knob springs across, in the wallpaper's ink. */
@Composable
fun KnineSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ink = LocalContentColor.current
    // An ivory knob in both states, lifted by a soft shadow and a hairline: off it rests on a faint
    // track, on it rides the gilt; never a heavy ink knob that reads as on when it is off.
    val knob = Color(KninePalette.LIGHT_READING_SURFACE)
    val t by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "switch",
    )
    // The track is faint ink when off and gilt when on (champagne beside light ink, antique gold
    // beside dark), the one accent of the finishing; disabled dims it further.
    val gilt = if (ink.luminance() > 0.5f) Color(0xFFD9BE87) else Color(0xFF94702F)
    val shown = t.coerceIn(0f, 1f)
    val track = lerp(ink.copy(alpha = 0.14f), gilt, shown)
    Box(
        modifier
            .size(46.dp, 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(track.copy(alpha = track.alpha * if (enabled) 1f else 0.4f))
            // A hairline keeps the empty track's edge; it melts into the gilt as the switch turns on.
            .border(0.7.dp, ink.copy(alpha = 0.2f * (1f - shown)), RoundedCornerShape(14.dp))
            // Without its own action the switch only shows the state; the row around it takes the tap.
            .then(if (onCheckedChange != null) Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange) else Modifier)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset { IntOffset((18.dp.toPx() * t).roundToInt(), 0) }
                .size(22.dp)
                .shadow(2.dp, CircleShape)
                .background(knob.copy(alpha = if (enabled) 1f else 0.7f), CircleShape)
                .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
        )
    }
}
