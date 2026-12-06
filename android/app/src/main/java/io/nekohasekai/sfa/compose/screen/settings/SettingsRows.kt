package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import io.nekohasekai.sfa.compose.component.GlassSlider
import io.nekohasekai.sfa.compose.component.KnineRowLineStyle
import io.nekohasekai.sfa.compose.component.KnineRowTextStart
import kotlin.math.roundToInt
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.compose.theme.KnineSwitch
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import io.nekohasekai.sfa.compose.theme.KnineDropdownMenu as DropdownMenu

/*
 * The rows every settings page shares, on a KnineRowGroup pane. A row never rounds itself: the
 * pane clips a press to its own corners. Titles wrap rather than cut off on a narrow phone. The
 * rows are simply there with their page, rather than rising in one after another.
 */

/** How far a row that cannot be used now fades. */
internal const val DISABLED_ROW_ALPHA = 0.38f

/** A row's icon: the glyph alone in the page's ink, a little quieter than the words. */
@Composable
internal fun RowIcon(icon: ImageVector) {
    io.nekohasekai.sfa.compose.component.KnineSeal(icon)
}

/** A row's title, in the plain reading face at a comfortable size. */
@Composable
internal fun RowTitle(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp))
}

/** The line under a row's title, such as the choice it holds: smaller and a step back, so the title leads. */
@Composable
internal fun RowLine(text: String, color: Color = Color.Unspecified) {
    Text(
        text,
        style = io.nekohasekai.sfa.compose.component.KnineRowLineStyle,
        color = color,
        modifier = if (color == Color.Unspecified) Modifier.alpha(0.62f) else Modifier,
    )
}

/**
 * A setting that is on or off. The whole row takes the tap and the switch only shows the state;
 * while [busy], a small spinner holds the switch's place.
 */
@Composable
internal fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    supporting: String? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    ListItem(
        headlineContent = { RowTitle(title) },
        supportingContent = supporting?.let { { RowLine(it) } },
        leadingContent = icon?.let { { RowIcon(it) } },
        trailingContent = {
            // The switch's own size, so a row keeps its edge while the spinner stands in.
            Box(Modifier.size(46.dp, 28.dp), contentAlignment = Alignment.Center) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    KnineSwitch(checked = checked, onCheckedChange = null)
                }
            }
        },
        // Pressed, the row sinks a hair rather than washing grey; it keeps the switch's semantics.
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ROW_ALPHA)
            .pressable(onClick = { onCheckedChange(!checked) }, enabled = enabled && !busy, role = Role.Switch, pressedScale = 0.985f)
            .semantics { toggleableState = androidx.compose.ui.state.ToggleableState(checked) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/**
 * A setting with a few choices. The row says the current one ([value], the selected option by
 * default), and a tap opens the choices right under it, the current one ticked. [onSelect] is
 * called for every pick, the current one included, so a row can treat picking it again as asking
 * for it anew.
 */
@Composable
internal fun SettingsPickRow(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    value: String? = options.getOrNull(selected),
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.alpha(if (enabled) 1f else DISABLED_ROW_ALPHA)) {
        ListItem(
            headlineContent = { RowTitle(title) },
            supportingContent = value?.let { { RowLine(it) } },
            leadingContent = icon?.let { { RowIcon(it) } },
            modifier = Modifier.pressable(onClick = { open = true }, enabled = enabled, role = Role.DropdownList, pressedScale = 0.985f),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        Box(Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        trailingIcon = if (index == selected) {
                            { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            open = false
                            onSelect(index)
                        },
                    )
                }
            }
        }
    }
}

/**
 * A setting on a scale, [value] from 0 to 1. The title and the figure share a line, and the slider
 * runs under them, from the words' own left line to under the figure.
 * [onValueChangeFinished] is the time to write the setting down.
 */
@Composable
internal fun SettingsSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onValueChangeFinished: () -> Unit = {},
) {
    // The track runs from the words' own left line to under the figure.
    val start = if (icon != null) KnineRowTextStart else 16.dp
    Column(modifier.fillMaxWidth().padding(top = 13.dp, bottom = 3.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                RowIcon(icon)
                Spacer(Modifier.width(16.dp))
            }
            Box(Modifier.weight(1f)) { RowTitle(title) }
            Spacer(Modifier.width(12.dp))
            Text(
                "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                style = KnineRowLineStyle,
                modifier = Modifier.alpha(0.62f),
                maxLines = 1,
            )
        }
        GlassSlider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            label = title,
            modifier = Modifier.padding(start = start, end = 16.dp),
        )
    }
}

/**
 * Choices that wrap onto as many lines as they need, so none is ever cut off on a narrow phone.
 * Drawn in the wallpaper's ink rather than the theme's outline, which dark wallpapers clear.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsChips(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    // The chosen one is edged in gilt, as a selected card is in a fine box; the rest stay in ink.
    val gilt = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = ink.copy(alpha = 0.05f),
        labelColor = ink,
        selectedContainerColor = gilt.copy(alpha = 0.14f),
        selectedLabelColor = ink,
    )
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(index) },
                label = { Text(option, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal) },
                colors = colors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = ink.copy(alpha = 0.2f),
                    selectedBorderColor = gilt.copy(alpha = 0.9f),
                ),
            )
        }
    }
}

/** A row that hands over to Android's own settings, marked by the small arrow out. */
@Composable
internal fun SettingsLinkRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingColor: Color = Color.Unspecified,
    supportingContent: (@Composable () -> Unit)? = supporting?.let {
        { RowLine(it, supportingColor) }
    },
) {
    ListItem(
        headlineContent = { RowTitle(title) },
        supportingContent = supportingContent,
        leadingContent = { RowIcon(icon) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp),
            )
        },
        modifier = modifier.pressable(onClick = onClick, pressedScale = 0.985f),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
