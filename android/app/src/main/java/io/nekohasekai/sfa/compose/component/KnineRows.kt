package io.nekohasekai.sfa.compose.component

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
 * The hubs' rows (Settings, Tools): one card per group, the icon in the accent, the title, a line
 * under it when there is something to say, and a chevron, or a dot where something waits. The
 * card clips a press to its own corners, so a row never rounds itself.
 */

/** A group of rows on one card, inset from the screen edge as the hubs lay them out. */
@Composable
internal fun KnineRowGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(content = content)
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
    // Opened with its page, the row rises into place a beat after those above it.
    val appear = io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn()
    Row(
        modifier = modifier
            .then(appear)
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            // Pressed, the row sinks a hair and dims rather than washing over with a ripple.
            .pressable(onClick = { if (enabled) onClick() }, enabled = enabled, pressedScale = 0.985f)
            .then(if (badge != null && badgeDescription != null) Modifier.semantics { stateDescription = badgeDescription } else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The icon as a small gilt-ringed seal; its fixed size keeps every row's words on one line.
        KnineSeal(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            supporting?.let {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    Text(it, style = KnineRowLineStyle, modifier = Modifier.graphicsLayer { alpha = 0.8f })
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

/** A settings entry sharing the city's display face and the dashboard's press feedback. */
@Composable
internal fun KnineContentsRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    badge: Color? = null,
    badgeDescription: String? = null,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val haptics = io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressable(onClick = { haptics.tick(); onClick() }, pressedScale = 0.99f, pressedAlpha = 0.90f)
            .then(if (badge != null && badgeDescription != null) Modifier.semantics { stateDescription = badgeDescription } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = KoneSerif,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "lnum",
                ),
                color = ink,
            )
            supporting?.let { detail ->
                Text(detail, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "lnum, tnum"),
                    color = ink.copy(alpha = 0.74f))
            }
        }
        if (badge != null) Badge(containerColor = badge)
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            KnineChevron()
        }
    }
}

/** The line under a row's title, in the serif's italic, as a value is written in by hand on a printed form. */
internal val KnineRowLineStyle: androidx.compose.ui.text.TextStyle
    @Composable get() {
        val chinese = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "zh"
        return if (chinese) MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp)
        else androidx.compose.ui.text.TextStyle(
            fontFamily = io.nekohasekai.sfa.compose.theme.KoneSerif,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            fontSize = 17.sp, lineHeight = 22.sp, fontFeatureSettings = "lnum",
        )
    }

/**
 * A row's icon as a small seal: the glyph in the page's ink, centred in a gilt hairline ring, as a
 * crest is struck on a card. Every row in the hubs and the settings pages wears one.
 */
@Composable
internal fun KnineSeal(icon: ImageVector, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val gilt = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    Box(
        modifier
            .size(32.dp)
            .border(0.8.dp, gilt.copy(alpha = 0.36f), androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = ink.copy(alpha = 0.86f))
    }
}

/** The quiet arrow at the end of a row that opens a page. */
@Composable
internal fun KnineChevron() {
    // Fine and in gilt, a pointer rather than a heavy arrow.
    androidx.compose.material3.Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = io.nekohasekai.sfa.compose.screen.dashboard.giltInk().copy(alpha = 0.9f),
    )
}
