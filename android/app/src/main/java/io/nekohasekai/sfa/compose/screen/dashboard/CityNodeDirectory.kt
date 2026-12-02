package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.CityWallpapers
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class CityRoute(val profile: Profile, val number: String?)
internal data class CityRoutes(val title: String, val routes: List<CityRoute>)

private val numberedName = Regex("""^(.+?)\s+([0-9]{1,3})$""")

/** Only siblings with distinct, explicitly numbered suffixes share a heading. */
internal fun cityRoutes(profiles: List<Profile>, code: String?): List<CityRoutes> {
    val names = profiles.associate { it.id to shortName(it.name, code) }
    val split = profiles.associate { it.id to numberedName.matchEntire(names.getValue(it.id))?.destructured?.let { (base, num) -> base to num } }
    val families = profiles.filter { split[it.id] != null }.groupBy { split.getValue(it.id)!!.first }
        .filterValues { family -> family.size > 1 && family.distinctBy { split.getValue(it.id)!!.second }.size == family.size }
    val seen = mutableSetOf<String>()
    return buildList {
        for (profile in profiles) {
            val base = split[profile.id]?.first
            val siblings = families[base]
            if (base == null || siblings == null) {
                add(CityRoutes(names.getValue(profile.id), listOf(CityRoute(profile, null))))
            } else if (seen.add(base)) {
                add(CityRoutes(base, siblings.map { CityRoute(it, split.getValue(it.id)!!.second) }
                    .sortedBy { it.number!!.toInt() }))
            }
        }
    }
}

@Composable
internal fun CityNodeDirectory(
    places: List<NodePlace>, place: NodePlace, selectedId: Long,
    onFocus: (String?) -> Unit, onSearch: () -> Unit, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = editing) { editing = false }
    val ink = LocalContentColor.current
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val countryIndex = places.indexOfFirst { it.code == place.code }.coerceAtLeast(0)
    val rail = rememberLazyListState(initialFirstVisibleItemIndex = (countryIndex - 2).coerceAtLeast(0))
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.width(48.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Outlined.Search, stringResource(R.string.kone_places_search_open), Modifier.size(19.dp))
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f).selectableGroup().testTag(PLACE_STRIP_TAG),
                state = rail, contentPadding = PaddingValues(vertical = 4.dp)) {
                items(places, key = { it.code.orEmpty() }) { country ->
                    val active = country.code == place.code
                    Column(Modifier.fillMaxWidth().heightIn(min = 54.dp)
                        .pressable(onClick = { if (!active) { haptics.tick(); onFocus(country.code) } }, role = Role.Tab)
                        .semantics { selected = active; contentDescription = country.name }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.Center) {
                        Text(country.code ?: "…", color = if (active) giltInk() else ink.copy(alpha = 0.74f),
                            fontFamily = KoneSerif, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            fontSize = if (active) 23.sp else 17.sp, lineHeight = if (active) 25.sp else 20.sp)
                        if (chinese) Text(country.name, fontSize = 10.sp, lineHeight = 13.sp,
                            color = ink.copy(alpha = if (active) 0.94f else 0.72f))
                    }
                }
            }
            IconButton(onClick = { editing = !editing }) {
                Icon(if (editing) Icons.Outlined.Check else Icons.Outlined.Edit,
                    stringResource(if (editing) R.string.kone_atlas_done else R.string.kone_atlas_edit),
                    Modifier.size(18.dp), tint = if (editing) giltInk() else ink)
            }
        }
        Crossfade(targetState = place.code, animationSpec = tween(195), label = "directoryCountry",
            modifier = Modifier.weight(1f).fillMaxHeight()) { code ->
            val shown = places.firstOrNull { it.code == code } ?: return@Crossfade
            val cities = remember(shown.nodes, code) { cityRoutes(shown.nodes, code) }
            val fastest = shown.nodes.mapNotNull { node ->
                NodeLatency[node.id]?.takeUnless { it.failed }?.ms?.let { node to it }
            }.minByOrNull { it.second }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
                item {
                    CountryMasthead(shown)
                    if (editing) {
                        Text(stringResource(R.string.kone_atlas_edit), modifier = Modifier.padding(top = 5.dp),
                            style = MaterialTheme.typography.labelMedium, color = giltInk())
                    } else if (fastest != null) {
                        Text(stringResource(R.string.kone_places_fastest) + " · " + fastest.second + " ms",
                            modifier = Modifier.heightIn(min = 48.dp).pressable({ onSelect(fastest.first.id) })
                                .wrapContentHeight(Alignment.CenterVertically),
                            style = MaterialTheme.typography.labelLarge, color = giltInk())
                    }
                }
                items(cities, key = { it.routes.first().profile.id }) { city ->
                    CityEntry(city, selectedId, editing) { id ->
                        haptics.confirm()
                        if (editing) onEdit(id) else onSelect(id)
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryMasthead(place: NodePlace) {
    val context = LocalContext.current
    val ink = LocalContentColor.current
    val night = ink.luminance() > 0.5f
    val scene = remember(context, place.code) { CityWallpapers.sceneFor(context, place.code) }
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, scene, night) {
        value = null
        if (scene != null) value = withContext(Dispatchers.IO) {
            val time = if (night) "night" else "day"
            runCatching {
                context.assets.open("wallpaper/images/$scene-$time.webp").use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(Modifier.fillMaxWidth().heightIn(min = if (scene == null) 62.dp else 92.dp)) {
        picture?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val horizontal = Brush.horizontalGradient(0f to Color.Transparent, 0.16f to Color.Transparent,
                            0.49f to Color.Black.copy(alpha = 0.65f), 0.78f to Color.Black, 1f to Color.Black.copy(alpha = 0.68f))
                        val vertical = Brush.verticalGradient(0f to Color.Transparent, 0.19f to Color.Black,
                            0.68f to Color.Black, 1f to Color.Transparent)
                        onDrawWithContent {
                            drawContent()
                            drawRect(horizontal, blendMode = BlendMode.DstIn)
                            drawRect(vertical, blendMode = BlendMode.DstIn)
                        }
                    })
        }
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.72f).padding(vertical = 8.dp)) {
            Text(place.name, fontFamily = KoneSerif, fontSize = 23.sp, lineHeight = 28.sp,
                modifier = Modifier.semantics { heading() })
            Text(pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size),
                style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.78f))
        }
    }
}

@Composable
private fun CityEntry(city: CityRoutes, selectedId: Long, editing: Boolean, act: (Long) -> Unit) {
    val ink = LocalContentColor.current
    val solo = city.routes.singleOrNull()
    val current = city.routes.any { it.profile.id == selectedId }
    val edit = stringResource(R.string.kone_node_edit)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        val titleAction = if (solo == null) Modifier.semantics { heading() } else Modifier
            .heightIn(min = 48.dp).pressable({ act(solo.profile.id) }, onClickLabel = if (editing) edit else solo.profile.name)
            .semantics { selected = current; contentDescription = solo.profile.name }.wrapContentHeight()
        Row(Modifier.fillMaxWidth().then(titleAction), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(city.title, Modifier.weight(1f, fill = false), fontFamily = KoneSerif,
                fontSize = if (current) 37.sp else 30.sp, lineHeight = if (current) 44.sp else 38.sp,
                fontWeight = FontWeight.Normal, color = ink)
            if (solo != null && current) Icon(Icons.Outlined.Check, null, Modifier.size(15.dp), tint = giltInk())
        }
        if (solo == null) {
            LazyRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(city.routes, key = { it.profile.id }) { route ->
                    val active = route.profile.id == selectedId
                    val reading = NodeLatency[route.profile.id]
                    val label = stringResource(R.string.kone_atlas_route, route.number.orEmpty())
                    Column(Modifier.widthIn(min = 54.dp).heightIn(min = 48.dp)
                        .pressable({ act(route.profile.id) }, role = if (editing) Role.Button else Role.RadioButton,
                            onClickLabel = if (editing) edit else label)
                        .semantics { selected = active; contentDescription = route.profile.name }
                        .padding(top = 6.dp, bottom = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(route.number.orEmpty(), fontFamily = KoneSerif, fontStyle = FontStyle.Italic,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "lnum, tnum"),
                                fontSize = 22.sp, lineHeight = 27.sp, color = if (active) giltInk() else ink.copy(alpha = 0.94f))
                            if (active) Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = giltInk())
                        }
                        if (reading != null) ReadingCaption(reading)
                    }
                }
            }
        } else {
            NodeLatency[solo.profile.id]?.let { ReadingCaption(it) }
        }
    }
}

@Composable
private fun ReadingCaption(reading: NodeReading) {
    Text(if (reading.failed) stringResource(R.string.kone_latency_unanswered) else reading.label,
        style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.72f))
}
