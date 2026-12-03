package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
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

/** A title tap keeps the chosen line in that city; otherwise it opens its first numbered route. */
internal fun CityRoutes.titleRoute(selectedId: Long): CityRoute =
    routes.firstOrNull { it.profile.id == selectedId } ?: routes.first()

@Composable
internal fun CityNodeDirectory(
    places: List<NodePlace>, place: NodePlace, selectedId: Long,
    onFocus: (String?) -> Unit, onSearch: (Offset) -> Unit, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit,
    coveredBySearch: Boolean, revealNodeId: Long?, onRevealNode: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var panoramaMode by rememberSaveable { mutableStateOf(false) }
    fun choose(id: Long) {
        panoramaMode = false
        onSelect(id)
    }
    BackHandler(enabled = editing && !coveredBySearch) { editing = false }
    val haptics = rememberHaptics()
    val countryIndex = places.indexOfFirst { it.code == place.code }.coerceAtLeast(0)
    val rail = rememberLazyListState(initialFirstVisibleItemIndex = (countryIndex - 2).coerceAtLeast(0))
    val semantics = if (coveredBySearch) Modifier.semantics { hideFromAccessibility() } else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().then(semantics)) {
        val compact = maxHeight < 320.dp
        val showArt = maxHeight >= 210.dp
        Column {
            CountryMasthead(place, selectedId, compact, showArt, editing, panoramaMode,
                toggleArt = { panoramaMode = !panoramaMode }, onSearch = onSearch,
                coveredBySearch = coveredBySearch, onEditMode = { editing = !editing })
            Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (places.size > 1) {
                    val chinese = LocalConfiguration.current.locales[0].language == "zh"
                    LazyColumn(Modifier.width(52.dp).selectableGroup().testTag(PLACE_STRIP_TAG), state = rail,
                        contentPadding = PaddingValues(top = 9.dp, bottom = 20.dp)) {
                        items(places, key = { it.code.orEmpty() }) { country ->
                            val active = country.code == place.code
                            val ink = LocalContentColor.current
                            Column(Modifier.fillMaxWidth().heightIn(min = 53.dp)
                                .pressable({ if (!active) { haptics.tick(); onFocus(country.code) } }, role = Role.Tab)
                                .semantics { selected = active; contentDescription = country.name }
                                .padding(vertical = 4.dp), verticalArrangement = Arrangement.Center) {
                                Text(country.code ?: "…", fontFamily = KoneSerif, fontSize = 21.sp, lineHeight = 24.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) giltInk() else ink.copy(alpha = 0.74f))
                                if (chinese || country.code == null) Text(country.name, fontSize = 11.sp, lineHeight = 15.sp,
                                    color = ink.copy(alpha = if (active) 1f else 0.74f))
                            }
                        }
                    }
                }
                key(place.code) {
                    val cities = remember(place.nodes, place.code) { cityRoutes(place.nodes, place.code) }
                    val selectedCity = remember(cities, selectedId) {
                        cities.indexOfFirst { city -> city.routes.any { it.profile.id == selectedId } }
                    }
                    val list = rememberLazyListState(initialFirstVisibleItemIndex = selectedCity.coerceAtLeast(0))
                    LaunchedEffect(revealNodeId, cities) {
                        val id = revealNodeId ?: return@LaunchedEffect
                        val index = cities.indexOfFirst { city -> city.routes.any { it.profile.id == id } }
                        if (index >= 0) {
                            val viewport = rail.layoutInfo
                            val countryVisible = viewport.visibleItemsInfo.any { entry ->
                                entry.index == countryIndex && entry.offset >= viewport.viewportStartOffset &&
                                    entry.offset + entry.size <= viewport.viewportEndOffset
                            }
                            if (places.size > 1 && !countryVisible) {
                                rail.requestScrollToItem((countryIndex - 2).coerceAtLeast(0))
                            }
                            list.scrollToItem(index + 1)
                        }
                        onRevealNode()
                    }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = list,
                        contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)) {
                        item {
                            DirectoryFastest(place.nodes, editing, ::choose)
                        }
                        items(cities, key = { it.routes.first().profile.id }) { city ->
                            CityEntry(city, selectedId, editing) { id ->
                                haptics.confirm()
                                if (editing) onEdit(id) else choose(id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryFastest(nodes: List<Profile>, editing: Boolean, onSelect: (Long) -> Unit) {
    if (editing) {
        Text(stringResource(R.string.kone_atlas_edit), style = MaterialTheme.typography.labelMedium, color = giltInk())
        return
    }
    val fastest by remember(nodes) {
        derivedStateOf {
            var best: Pair<Long, Int>? = null
            for (node in nodes) {
                val ms = NodeLatency[node.id]?.ms ?: continue
                if (ms < (best?.second ?: Int.MAX_VALUE)) best = node.id to ms
            }
            best
        }
    }
    fastest?.let { (id, ms) ->
        Text(stringResource(R.string.kone_places_fastest) + " · " + ms + " ms",
            modifier = Modifier.heightIn(min = 48.dp).pressable({ onSelect(id) }).wrapContentHeight(),
            style = MaterialTheme.typography.labelLarge, color = giltInk())
    }
}

private val panoramas by lazy {
    object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
}

/** Decode only the skyline strip. The full portrait painting is several times taller than this header. */
@Suppress("DEPRECATION")
private fun loadPanorama(context: android.content.Context, path: String, wide: Boolean): Bitmap? {
    panoramas.get(path)?.let { return it }
    return runCatching {
        context.assets.open(path).use { stream ->
            if (wide) BitmapFactory.decodeStream(stream) else {
                val decoder = BitmapRegionDecoder.newInstance(stream, false) ?: return@use null
                try {
                    val width = decoder.width
                    val height = (width / 2.35f).toInt().coerceIn(1, decoder.height)
                    val top = (decoder.height * 0.34f - height / 2f).toInt().coerceIn(0, decoder.height - height)
                    decoder.decodeRegion(Rect(0, top, width, top + height), BitmapFactory.Options().apply {
                        inSampleSize = if (width >= 1200) 2 else 1
                    })
                } finally {
                    decoder.recycle()
                }
            }
        }?.also { panoramas.put(path, it) }
    }.getOrNull()
}

private class LastLandmark {
    var profileId: Long? = null
    var artId: String? = null
}

@Composable
private fun CountryMasthead(place: NodePlace, selectedId: Long, compact: Boolean, showArt: Boolean, editing: Boolean,
                            panoramaMode: Boolean, toggleArt: () -> Unit, onSearch: (Offset) -> Unit,
                            coveredBySearch: Boolean, onEditMode: () -> Unit) {
    val ink = LocalContentColor.current
    val context = LocalContext.current.applicationContext
    val night = ink.luminance() > 0.5f
    val wide = place.code == "US" || place.code == "JP"
    val path = remember(place.code, night, context) {
        if (wide) "wallpaper/directory/${place.code!!.lowercase(java.util.Locale.ROOT)}.webp"
        else CityWallpapers.sceneFor(context, place.code)?.let { scene ->
            "wallpaper/images/$scene-${if (night) "night" else "day"}.webp"
        }
    }
    val index = place.landmarks
    val selectedHere = selectedId.takeIf { index?.get(it) != null }
    val last = remember(place.code) { LastLandmark() }
    val baseArt = index?.preview(selectedHere)
    val landmark = remember(place.code, selectedHere, baseArt?.id) {
        val avoid = last.artId.takeIf { selectedHere != null && last.profileId != null && selectedHere != last.profileId }
        index?.preview(selectedHere, avoidId = avoid)
    }
    SideEffect {
        last.profileId = selectedHere
        last.artId = landmark?.id
    }
    val showLandmark = landmark != null && (!panoramaMode || path == null)
    val print = if (showArt && showLandmark && landmark != null) rememberLandmarkPrint(landmark) else null
    if (showArt && showLandmark && landmark != null) {
        LandmarkIllustration(print, compact)
    } else if (showArt && path != null) {
        key(path) {
            var unavailable by remember { mutableStateOf(false) }
            val picture by produceState<Bitmap?>(panoramas.get(path), path) {
                if (value == null) {
                    value = withContext(Dispatchers.IO) { loadPanorama(context, path, wide) }
                    unavailable = value == null
                }
            }
            if (!unavailable) CityPanorama(picture, place.name, compact)
        }
    }

    val count = pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size)
    val title = if (showLandmark && landmark != null) stringResource((print?.landmark ?: landmark).nameRes) else place.name
    val subtitle = if (showLandmark) "${place.name} · $count" else count
    @Composable fun Title(modifier: Modifier = Modifier) {
        Text(title, modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
            fontFamily = KoneSerif, fontSize = if (compact) 21.sp else 26.sp,
            lineHeight = if (compact) 27.sp else 32.sp, color = ink)
    }
    @Composable fun Subtitle(modifier: Modifier = Modifier) {
        Text(subtitle, modifier, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.74f))
    }
    @Composable fun Actions() {
        if (showArt && landmark != null && path != null) {
            TextButton(onClick = toggleArt, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(stringResource(if (showLandmark) R.string.kone_show_panorama else R.string.kone_show_landmark),
                    style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
        var searchCenter by remember { mutableStateOf(Offset.Unspecified) }
        IconButton(onClick = { onSearch(searchCenter) }, enabled = !coveredBySearch,
            modifier = Modifier.onGloballyPositioned { searchCenter = it.boundsInRoot().center }) {
            Icon(Icons.Outlined.Search, stringResource(R.string.kone_places_search_open),
                Modifier.size(20.dp).graphicsLayer { alpha = if (coveredBySearch) 0f else 1f })
        }
        IconButton(onClick = onEditMode) {
            Icon(if (editing) Icons.Outlined.Check else Icons.Outlined.Edit,
                stringResource(if (editing) R.string.kone_atlas_done else R.string.kone_atlas_edit), Modifier.size(18.dp))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 5.dp, top = 4.dp, bottom = 4.dp)) {
        if (!compact && (showLandmark || (maxWidth < 360.dp && LocalDensity.current.fontScale >= 1.24f))) {
            Column {
                Title(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Subtitle(Modifier.weight(1f))
                    Actions()
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Title(); Subtitle() }
                Actions()
            }
        }
    }
}

@Composable
private fun CityPanorama(picture: Bitmap?, country: String, compact: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val viewport = maxWidth
        val height = if (compact) 72.dp else (viewport * 0.46f).coerceIn(118.dp, 224.dp)
        Box(Modifier.fillMaxWidth().height(height)) {
            if (picture == null) return@Box
            val overscan = if (compact || viewport >= 600.dp) 1.10f else 1.32f
            val imageWidth = maxOf(viewport * overscan, height * (picture.width.toFloat() / picture.height))
            val halfTravel = with(LocalDensity.current) { ((imageWidth - viewport) / 2).roundToPx() }
            val scroll = key(halfTravel) { rememberScrollState(halfTravel) }
            // Feather only the sky and near edge into the page. Buildings and horizon retain their colours.
            Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val edge = (7.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(0.12f)
                    val mask = Brush.verticalGradient(0f to Color.Transparent, edge to Color.Black,
                        (1f - edge) to Color.Black, 1f to Color.Transparent)
                    onDrawWithContent { drawContent(); drawRect(mask, blendMode = BlendMode.DstIn) }
                }.horizontalScroll(scroll)) {
                Image(picture.asImageBitmap(), stringResource(R.string.kone_city_panorama_description, country),
                    modifier = Modifier.width(imageWidth).fillMaxHeight(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun CityEntry(city: CityRoutes, selectedId: Long, editing: Boolean, act: (Long) -> Unit) {
    val target = city.titleRoute(selectedId).profile
    val current = target.id == selectedId
    val solo = city.routes.size == 1
    val edit = stringResource(R.string.kone_node_edit)
    val ink = LocalContentColor.current
    val fontScale = LocalDensity.current.fontScale
    val citySize = if (current) 31.sp else 26.sp
    val title: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.heightIn(min = 48.dp)
            .pressable({ act(target.id) }, onClickLabel = if (editing) edit else target.name)
            .semantics { selected = current; heading(); if (solo) contentDescription = target.name },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(city.title, Modifier.weight(1f, fill = false), fontFamily = KoneSerif, fontSize = citySize,
                lineHeight = if (current) 38.sp else 33.sp, color = ink)
            if (solo && current) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = giltInk())
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        val shortTitle = city.title.sumOf { if (it.code in 0x2E80..0xFFFF) 2L else 1L } <= 7
        val inline = !solo && city.routes.size == 2 && fontScale <= 1.10f && maxWidth >= 212.dp && shortTitle
        if (inline) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                title(Modifier.weight(1f))
                Row(Modifier.selectableGroup()) {
                    city.routes.forEach { RouteNumber(it, selectedId, editing, act) }
                }
            }
        } else {
            Column {
                title(Modifier.fillMaxWidth())
                if (solo) {
                    NodeLatency[target.id]?.let { ReadingCaption(it) }
                } else {
                    LazyRow(Modifier.fillMaxWidth().selectableGroup()) {
                        items(city.routes, key = { it.profile.id }) { RouteNumber(it, selectedId, editing, act) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteNumber(route: CityRoute, selectedId: Long, editing: Boolean, act: (Long) -> Unit) {
    val active = route.profile.id == selectedId
    val reading = NodeLatency[route.profile.id]
    val label = if (editing) stringResource(R.string.kone_node_edit) else stringResource(R.string.kone_atlas_route, route.number.orEmpty())
    Column(Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
        .pressable({ act(route.profile.id) }, role = if (editing) Role.Button else Role.RadioButton, onClickLabel = label)
        .semantics { selected = active; contentDescription = route.profile.name }.padding(horizontal = 2.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(route.number.orEmpty(), fontFamily = KoneSerif, fontSize = 22.sp, lineHeight = 28.sp,
                style = TextStyle(fontFeatureSettings = "lnum, tnum"), color = if (active) giltInk() else LocalContentColor.current.copy(alpha = 0.82f))
            if (active) Icon(Icons.Outlined.Check, null, Modifier.size(12.dp), tint = giltInk())
        }
        if (reading != null) ReadingCaption(reading)
    }
}

@Composable
private fun ReadingCaption(reading: NodeReading) {
    Text(if (reading.failed) stringResource(R.string.kone_latency_unanswered) else reading.label,
        style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.78f))
}
