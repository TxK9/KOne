package io.nekohasekai.sfa.compose.component

import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import io.nekohasekai.sfa.compose.theme.cityGlass
import io.nekohasekai.sfa.compose.theme.glassLift
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import io.nekohasekai.sfa.compose.theme.KoneSerif
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.theme.BackdropCard as Card
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import io.nekohasekai.sfa.compose.theme.KnineBadge as Badge

/*
 * The hubs' rows (Settings, Tools): one pane per group, the icon alone, the title, a line under it
 * when there is something to say, and a chevron, or a dot where something waits. The pane clips a
 * press to its own corners, so a row never rounds itself.
 */

/** Where a row's words start on a pane: the row's inset, its icon's slot and the gap after it. */
internal val KnineRowTextStart = 60.dp

/**
 * A group of rows on one pane, set as the Settings page sets its own: the city clear behind it, no
 * line at its edge but the light on its rim and a soft shadow, and a hairline between rows from where
 * their words start, [ruleStart] in from the pane's edge (rows without icons start their words at 16). Inside
 * the bright wallpaper's reading panel the panel is already the glass, so there the group stays bare.
 */
@Composable
internal fun KnineRowGroup(
    modifier: Modifier = Modifier,
    ruleStart: Dp = KnineRowTextStart,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (io.nekohasekai.sfa.compose.theme.LocalReadingGlass.current) {
        Card(
            modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(content = content)
        }
        return
    }
    val shape = RoundedCornerShape(24.dp)
    io.nekohasekai.sfa.compose.theme.BackdropContrastScope(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val ink = MaterialTheme.colorScheme.onSurface
        val dark = ink.luminance() > 0.5f
        Column(
            Modifier
                .fillMaxWidth()
                // No line at the edge: the light on its rim and the soft shadow it casts tell the pane.
                .glassLift(shape, dark)
                .clip(shape)
                // Clear glass, as every pane over the city is: the city sharp behind it under the pane's tone.
                // A page of settings is read line by line, so its pane keeps a little more tone than the hub's.
                .cityGlass(shape, dark = dark, tint = if (dark) 0.52f else 0.54f, rim = false, clear = true),
        ) {
            RuledRows(ink.copy(alpha = 0.09f), ruleStart, content)
        }
    }
}

/**
 * The group's rows stacked as a column stacks them, with a hairline under every row but the last,
 * from where the words start to the pane's edge, as grouped lists are ruled. A row that shows
 * nothing (a hidden one, a menu's anchor) takes no rule.
 */
@Composable
private fun ColumnScope.RuledRows(rule: Color, start: Dp, content: @Composable ColumnScope.() -> Unit) {
    val scope = this
    val rules = remember { mutableStateOf(IntArray(0)) }
    Layout(
        content = { scope.content() },
        modifier = Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val stroke = 0.5.dp.toPx()
            val inset = start.toPx()
            val ltr = layoutDirection == LayoutDirection.Ltr
            for (bottom in rules.value) {
                val y = bottom - stroke / 2f
                drawLine(
                    rule,
                    Offset(if (ltr) inset else 0f, y),
                    Offset(if (ltr) size.width else size.width - inset, y),
                    strokeWidth = stroke,
                )
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = placeables.sumOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            var y = 0
            val bottoms = ArrayList<Int>(placeables.size)
            placeables.forEach { placeable ->
                placeable.placeRelative(0, y)
                y += placeable.height
                if (placeable.height > 0) bottoms += y
            }
            val next = bottoms.dropLast(1).toIntArray()
            if (!next.contentEquals(rules.value)) rules.value = next
        }
    }
}

/**
 * A row that leads somewhere. With a [badge], a dot in that colour replaces the chevron and
 * [badgeDescription] tells a screen reader what it means.
 */
@Composable
internal fun KnineNavRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    badge: Color? = null,
    badgeDescription: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // Pressed, the row sinks a hair and dims rather than washing over with a ripple.
            .pressable(onClick = { if (enabled) onClick() }, enabled = enabled, pressedScale = 0.985f)
            .then(if (badge != null && badgeDescription != null) Modifier.semantics { stateDescription = badgeDescription } else Modifier)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The icon in a fixed slot, so every row's words start on one line whatever its shape.
        KnineSeal(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp))
            }
            supporting?.let {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    Text(it, style = KnineRowLineStyle, modifier = Modifier.graphicsLayer { alpha = 0.62f })
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        // A stable trailing slot keeps badges and navigation arrows on the same edge.
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (badge != null) Badge(containerColor = badge) else KnineChevron()
        }
    }
}

/**
 * An entry on a contents page, as a fine magazine or a couturier's site sets its index over a
 * photograph: a small italic gilt number hanging in the margin, the name large in the serif, a line
 * in spaced small capitals under it, and a hairline that draws out from the left as the page is set
 * down, one entry after another. No icon and no card, so the city stays whole behind it. Pressed,
 * the entry leans a little to the right and its gilt arrow lengthens, as if pointing on; a [badge]
 * dot takes the arrow's place. The page around it supplies the side margins.
 */
@Composable
internal fun KnineContentsRow(
    number: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    badge: Color? = null,
    badgeDescription: String? = null,
    divider: Boolean = true,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val gilt = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    val giltWords = io.nekohasekai.sfa.compose.screen.dashboard.giltInk()
    val haptics = io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics()
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lean by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "contentsLean",
    )
    // The hairline draws out a beat after the entry rises, later the further down the page it sits.
    val ruled = io.nekohasekai.sfa.compose.screen.dashboard.entrance(240L + number * 70L, 820)
    Row(
        modifier
            .then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn(16.dp))
            .fillMaxWidth()
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .then(if (badge != null && badgeDescription != null) Modifier.semantics { stateDescription = badgeDescription } else Modifier)
            .drawBehind {
                if (!divider) return@drawBehind
                // Inset past the number, as glass panels rule their rows, drawn out from the left.
                val y = size.height - 0.5.dp.toPx()
                val start = 46.dp.toPx()
                val end = size.width - 6.dp.toPx()
                drawLine(
                    ink.copy(alpha = 0.14f),
                    androidx.compose.ui.geometry.Offset(start, y),
                    androidx.compose.ui.geometry.Offset(start + (end - start) * ruled.value, y),
                    strokeWidth = 0.6.dp.toPx(),
                )
            }
            .padding(start = 12.dp, end = 6.dp, top = 15.dp, bottom = 14.dp)
            .graphicsLayer { translationX = lean * 6.dp.toPx() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The number hangs in the margin on the name's first line, in italic gilt.
        Text(
            number.toString().padStart(2, '0'),
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = KoneSerif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontSize = 16.sp,
                fontFeatureSettings = "lnum, tnum",
            ),
            color = giltWords,
            adaptive = false,
            modifier = Modifier.width(34.dp).align(Alignment.Top).padding(top = 9.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = KoneSerif,
                    fontSize = 27.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.3).sp,
                    fontFeatureSettings = "lnum",
                ),
                color = ink,
            )
            supporting?.let {
                Text(
                    it.uppercase(locale),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontFeatureSettings = "lnum, tnum"),
                    color = ink.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (badge != null) {
            Badge(containerColor = badge)
        } else {
            // A fine gilt arrow: a hairline shaft with a small head, which lengthens when pressed.
            androidx.compose.foundation.Canvas(Modifier.size(width = 34.dp, height = 12.dp)) {
                val y = size.height / 2f
                val shaft = size.width * (0.55f + 0.45f * lean)
                val stroke = 0.9.dp.toPx()
                val head = 4.5.dp.toPx()
                drawLine(gilt, androidx.compose.ui.geometry.Offset(size.width - shaft, y), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = stroke)
                drawLine(gilt, androidx.compose.ui.geometry.Offset(size.width - head, y - head), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = stroke)
                drawLine(gilt, androidx.compose.ui.geometry.Offset(size.width - head, y + head), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = stroke)
            }
        }
    }
}

/** The line under a row's title, in the serif's italic, as a value is written in by hand on a printed form. */
internal val KnineRowLineStyle: androidx.compose.ui.text.TextStyle
    // Plain and quiet: the reading face a step smaller, so the title leads without ornament.
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontFeatureSettings = "lnum, tnum")

/** A row's icon, the same in the hubs and every settings page. (The name is kept from its ringed days.) */
@Composable
internal fun KnineSeal(icon: ImageVector, modifier: Modifier = Modifier) {
    // Just the glyph in the page's ink, a little quieter than the words beside it: no ring, no tile.
    val ink = MaterialTheme.colorScheme.onSurface
    Box(modifier.size(28.dp), contentAlignment = Alignment.CenterStart) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = ink.copy(alpha = 0.72f))
    }
}

/** The quiet arrow at the end of a row that opens a page. */
@Composable
internal fun KnineChevron() {
    // Small and faint in the page's ink: it says "opens a page" and nothing more.
    androidx.compose.material3.Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
    )
}
