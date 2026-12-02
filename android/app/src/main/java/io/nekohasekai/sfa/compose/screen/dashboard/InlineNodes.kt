package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropText as InkText
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.LocalBackdrop
import io.nekohasekai.sfa.compose.theme.LocalBackdropHalo
import io.nekohasekai.sfa.compose.theme.LocalWallpaperOverlay
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class QuickNode(val profile: Profile, val code: String?)

/** Resolve a profile's country once per list. Imported names can require matching many country aliases. */
private fun quickCandidates(profiles: List<Profile>, selectedId: Long): List<QuickNode> {
    val nodes = profiles.map { QuickNode(it, FlagIcons.codeFor(it.icon, it.name)) }
    val current = nodes.firstOrNull { it.profile.id == selectedId }
    val countries = mutableSetOf<String?>()
    val result = LinkedHashMap<Long, QuickNode>()
    if (current != null) {
        countries.add(current.code)
        result[current.profile.id] = current
    }
    for (node in nodes) if (countries.add(node.code)) result[node.profile.id] = node
    for (node in nodes) result.putIfAbsent(node.profile.id, node)
    return result.values.toList()
}

internal fun quickNodeOrder(profiles: List<Profile>, selectedId: Long): List<Profile> =
    quickCandidates(profiles, selectedId).map { it.profile }

@Composable
internal fun InlineNodes(profiles: List<Profile>, selectedId: Long, close: () -> Unit, openDirectory: () -> Unit, pick: (Long) -> Unit) {
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val initial = remember(profiles, selectedId) {
        val node = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
        listOfNotNull(node?.let { QuickNode(it, FlagIcons.codeOf(it.icon)) })
    }
    val ordered = key(profiles, selectedId) {
        val candidates by produceState(initial, profiles, selectedId) {
            value = withContext(Dispatchers.Default) { quickCandidates(profiles, selectedId) }
        }
        candidates
    }
    val ink = LocalContentColor.current
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.heightIn(min = 48.dp).pressable(close, onClickLabel = stringResource(R.string.close)),
            verticalAlignment = Alignment.CenterVertically) {
            InkText(stringResource(R.string.kone_dashboard_choose_node), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp))
        }
        Row(Modifier.heightIn(min = 48.dp).pressable(openDirectory), verticalAlignment = Alignment.CenterVertically) {
            InkText(stringResource(R.string.kone_node_directory), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp))
        }
    }
    LazyRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        items(ordered, key = { it.profile.id }) { (node, code) ->
            val on = node.id == selectedId
            val country = Countries.byCode(code)?.let { if (chinese) it.zh else it.en }
            val reading = NodeLatency[node.id]
            val detail = when {
                reading?.failed == true -> stringResource(R.string.kone_latency_unanswered)
                else -> reading?.label
            }
            Column(Modifier.widthIn(min = 64.dp, max = 175.dp).heightIn(min = 68.dp)
                .pressable(onClick = { haptics.tick(); pick(node.id) }, role = Role.RadioButton)
                .semantics { selected = on; contentDescription = node.name }.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (on || country != null || detail != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (on) Icon(Icons.Outlined.Check, null, Modifier.size(13.dp))
                        if (country != null || detail != null) {
                            InkText(listOfNotNull(country, detail).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.8f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                val name = remember(node.name, code) { shortName(node.name, code) }
                val title = remember(name) {
                    buildAnnotatedString {
                        append(name)
                        val suffix = name.substringAfterLast(' ', "")
                        if (suffix.length in 1..3 && suffix.all { it in '0'..'9' }) {
                            addStyle(SpanStyle(fontSize = 16.sp, baselineShift = BaselineShift(0.24f),
                                fontFeatureSettings = "lnum, tnum"), name.length - suffix.length, name.length)
                        }
                    }
                }
                InkText(title, style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = KoneSerif, fontSize = 25.sp, lineHeight = 30.sp),
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun NodeDirectory(onBack: () -> Unit, categories: Boolean, openCategories: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val wallpaper = LocalWallpaperOverlay.current
    DisposableEffect(wallpaper) {
        wallpaper?.let { it.opaqueWindows.intValue++ }
        onDispose { wallpaper?.let { it.opaqueWindows.intValue-- } }
    }
    CompositionLocalProvider(LocalBackdrop provides null, LocalBackdropHalo provides null) {
        Column(modifier) {
            Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 12.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(62.dp)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.content_description_back), Modifier.size(20.dp))
                    }
                }
                InkText(stringResource(if (categories) R.string.categories else R.string.kone_node_directory),
                    modifier = Modifier.weight(1f).semantics { heading() }, fontFamily = KoneSerif,
                    fontSize = 21.sp, lineHeight = 28.sp)
                if (!categories) {
                    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pressable(openCategories),
                        contentAlignment = Alignment.CenterEnd) {
                        InkText(stringResource(R.string.categories), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Column(Modifier.fillMaxSize().then(if (categories) Modifier.padding(horizontal = 20.dp) else Modifier), content = content)
        }
    }
}
