package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Edit
import io.nekohasekai.sfa.compose.theme.KnineDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as CanvasRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Velocity
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.CityWallpapers
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.controlGlass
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CityNodeDirectory(
    places: List<NodePlace>,
    place: NodePlace,
    selectedId: Long,
    onFocus: (String?) -> Unit,
    onSearch: (CanvasRect) -> Unit,
    onSelect: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    onCategories: () -> Unit,
    coveredBySearch: Boolean,
    revealNodeId: Long?,
    onRevealNode: () -> Unit,
    paper: Color,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var panoramaOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    fun pick(id: Long) {
        panoramaOpen = false
        onSelect(id)
    }
    fun back() {
        if (editing) editing = false else onBack()
    }
    BackHandler(enabled = editing && !coveredBySearch) { back() }

    val context = LocalContext.current.applicationContext
    val ink = LocalContentColor.current
    val night = ink.luminance() > 0.5f
    val motion = rememberMotionOn()
    val haptics = rememberHaptics()
    val activeCountry = places.indexOfFirst { it.code == place.code }.coerceAtLeast(0)
    val index = rememberLazyListState((activeCountry - 1).coerceAtLeast(0))
    val hasIndex = places.size > 1
    val semantics = if (coveredBySearch) Modifier.semantics { hideFromAccessibility() } else Modifier

    BoxWithConstraints(Modifier.fillMaxSize().then(semantics), contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 325.dp
        val code = place.code
        val widePanorama = code == "US" || code == "JP"
        val panoramaPath = remember(code, night, context) {
            when {
                code == null -> null
                widePanorama -> "wallpaper/directory/${code.lowercase(java.util.Locale.ROOT)}.webp"
                else -> CityWallpapers.sceneFor(context, code)?.let { scene ->
                    "wallpaper/images/$scene-${if (night) "night" else "day"}.webp"
                }
            }
        }

        key(place.code) {
            val list = rememberLazyListState()
            val cities = remember(place.nodes, place.code) { cityRoutes(place.nodes, place.code) }
            val collapseDistance = with(LocalDensity.current) { (if (compact) 54.dp else 76.dp).roundToPx() }
            val pullDistance = with(LocalDensity.current) { 76.dp.toPx() }
            val pull = remember { mutableFloatStateOf(0f) }
            var searchAnchor by remember { mutableStateOf(CanvasRect.Zero) }
            val openFromPull by rememberUpdatedState {
                val allowed = !coveredBySearch && !editing && !menuOpen && !panoramaOpen
                if (allowed) onSearch(searchAnchor)
                allowed
            }
            val pullToSearch = remember(list, pullDistance) {
                object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput) {
                            pull.floatValue = if (list.canScrollBackward) 0f
                            else (pull.floatValue + available.y).coerceIn(0f, pullDistance)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        val ready = pull.floatValue >= pullDistance
                        pull.floatValue = 0f
                        return if (ready && openFromPull()) Velocity(0f, available.y) else Velocity.Zero
                    }
                }
            }
            val compactTitle by remember(list, collapseDistance) {
                derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset >= collapseDistance }
            }
            var indexHeight by remember { mutableIntStateOf(0) }
            val visiblePanorama = panoramaPath?.takeIf { panoramaOpen }
            LaunchedEffect(visiblePanorama) {
                if (visiblePanorama != null && list.firstVisibleItemIndex > 0) {
                    if (motion) list.animateScrollToItem(0) else list.scrollToItem(0)
                }
            }
            LaunchedEffect(revealNodeId, cities) {
                val id = revealNodeId ?: return@LaunchedEffect
                val match = cities.indexOfFirst { city -> city.routes.any { it.profile.id == id } }
                if (match >= 0) {
                    panoramaOpen = false
                    // Skip the country title and the status row. A pinned country index still needs space above the match.
                    val firstCity = if (hasIndex) 3 else 2
                    if (visiblePanorama != null) withFrameNanos { }
                    list.scrollToItem(firstCity + match, -indexHeight)
                }
                onRevealNode()
            }

            Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                DirectoryNavigation(
                    title = if (compactTitle) place.name else stringResource(R.string.kone_node_directory),
                    onBack = ::back,
                    paper = paper,
                ) {
                    Row(Modifier.controlGlass(paper, opacity = 0.90f),
                        verticalAlignment = Alignment.CenterVertically) {
                        DirectorySearchButton(paper, covered = coveredBySearch, onOpen = onSearch,
                            onAnchor = { searchAnchor = it }, pullProgress = { pull.floatValue / pullDistance })
                        if (editing) {
                            IconButton(onClick = { editing = false }, enabled = !coveredBySearch) {
                                Icon(Icons.Outlined.Check, stringResource(R.string.kone_atlas_done), Modifier.size(20.dp))
                            }
                        } else {
                            Box {
                                IconButton(onClick = { menuOpen = true }, enabled = !coveredBySearch) {
                                    Icon(Icons.Default.MoreHoriz, stringResource(R.string.title_others), Modifier.size(22.dp))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.categories)) },
                                        leadingIcon = { Icon(Icons.Outlined.AccountTree, null) },
                                        onClick = { menuOpen = false; onCategories() })
                                    DropdownMenuItem(text = { Text(stringResource(R.string.kone_atlas_edit)) },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                        onClick = { menuOpen = false; editing = true })
                                    if (panoramaPath != null) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(if (panoramaOpen) R.string.close else R.string.kone_show_panorama)) },
                                            leadingIcon = { Icon(Icons.Outlined.Landscape, null) },
                                            onClick = { menuOpen = false; panoramaOpen = !panoramaOpen },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().nestedScroll(pullToSearch).drawWithCache {
                        val edge = 20.dp.toPx().coerceAtMost(size.height)
                        val fade = Brush.verticalGradient(
                            listOf(paper.copy(alpha = 0f), paper), startY = size.height - edge, endY = size.height,
                        )
                        onDrawWithContent {
                            drawContent()
                            if (list.canScrollForward && edge > 0f) drawRect(fade,
                                topLeft = Offset(0f, size.height - edge), size = Size(size.width, edge))
                        }
                    },
                    state = list,
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    item(key = "country") { DirectoryCountryTitle(place, compact) }
                    if (visiblePanorama != null) item(key = "panorama") {
                        val picture by produceState<Bitmap?>(panoramas.get(visiblePanorama), visiblePanorama) {
                            if (value == null) value = withContext(Dispatchers.IO) {
                                loadPanorama(context, visiblePanorama, widePanorama)
                            }
                        }
                        if (picture != null) CityPanorama(picture, place.name, compact)
                    }
                    if (hasIndex) stickyHeader(key = "countries") {
                        CountryIndex(places, place.code, index, activeCountry, paper,
                            Modifier.onSizeChanged { indexHeight = it.height }) { country ->
                            panoramaOpen = false
                            onFocus(country)
                        }
                    }
                    item(key = "status") {
                        Box(Modifier.padding(horizontal = DirectoryMargin)) { DirectoryFastest(place.nodes, editing, ::pick) }
                    }
                    items(cities, key = { it.routes.first().profile.id }) { city ->
                        Column(Modifier.padding(horizontal = DirectoryMargin)) {
                            CityEntry(city, selectedId, editing, place.code != null) { id ->
                                haptics.confirm()
                                if (editing) onEdit(id) else pick(id)
                            }
                            if (city !== cities.lastOrNull()) {
                                HorizontalDivider(thickness = 0.5.dp, color = ink.copy(alpha = 0.11f))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal val DirectoryMargin = 24.dp

@Composable
internal fun DirectoryNavigation(title: String, onBack: () -> Unit, paper: Color, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Box(Modifier.size(36.dp).controlGlass(paper, opacity = 0.88f), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.content_description_back), Modifier.size(24.dp))
            }
        }
        Crossfade(title, Modifier.weight(1f), animationSpec = tween(140), label = "directory navigation") { label ->
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
private fun DirectoryCountryTitle(place: NodePlace, compact: Boolean) {
    val ink = LocalContentColor.current
    Column(Modifier.fillMaxWidth().padding(
        start = DirectoryMargin, end = DirectoryMargin, top = if (compact) 2.dp else 7.dp, bottom = if (compact) 9.dp else 17.dp,
    )) {
        Text(place.name, modifier = Modifier.semantics { heading() }, fontFamily = KoneSerif,
            fontSize = if (compact) 32.sp else 40.sp, lineHeight = if (compact) 40.sp else 50.sp)
        Text(pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size),
            style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.66f))
    }
}

@Composable
private fun CountryIndex(
    places: List<NodePlace>,
    selectedCode: String?,
    state: LazyListState,
    activeCountry: Int,
    paper: Color,
    modifier: Modifier,
    onFocus: (String?) -> Unit,
) {
    val haptics = rememberHaptics()
    val ink = LocalContentColor.current
    val accent = giltInk()
    val motion = rememberMotionOn()
    LaunchedEffect(activeCountry) {
        withFrameNanos { }
        val viewport = state.layoutInfo
        if (viewport.visibleItemsInfo.none { item ->
                item.index == activeCountry && item.offset >= viewport.viewportStartOffset &&
                    item.offset + item.size <= viewport.viewportEndOffset
            }) {
            val start = (activeCountry - 1).coerceAtLeast(0)
            if (motion) state.animateScrollToItem(start) else state.scrollToItem(start)
        }
    }
    LazyRow(
        Modifier.fillMaxWidth().background(paper).selectableGroup().testTag(PLACE_STRIP_TAG).then(modifier),
        state = state,
        contentPadding = PaddingValues(horizontal = DirectoryMargin - 9.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(places, key = { it.code.orEmpty() }) { country ->
            val active = country.code == selectedCode
            val emphasis by animateFloatAsState(if (active) 1f else 0f, tween(160), label = "country selection")
            Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 49.dp)
                .pressable({
                    if (!active) {
                        haptics.tick()
                        onFocus(country.code)
                    }
                }, role = Role.Tab, pressedScale = 0.97f)
                .semantics { selected = active }
                .padding(horizontal = 9.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(country.name, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    color = lerp(ink.copy(alpha = 0.69f), accent, emphasis))
                Canvas(Modifier.align(Alignment.BottomCenter).size(16.dp, 2.dp)) {
                    if (emphasis > 0f) drawRoundRect(accent.copy(alpha = emphasis),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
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
private fun CityEntry(city: CityRoutes, selectedId: Long, editing: Boolean, hasCountry: Boolean, act: (Long) -> Unit) {
    val target = city.titleRoute(selectedId).profile
    val active = target.id == selectedId
    val edit = stringResource(R.string.kone_node_edit)
    val ink = LocalContentColor.current
    val titleStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 28.sp)
    val titleWeight = if (active) FontWeight.SemiBold else FontWeight.Normal

    if (city.routes.size == 1) {
        val series = if (hasCountry) remember(city.title) {
            numberedName.matchEntire(city.title)?.takeIf { it.groupValues[2].length == 2 }
        } else null
        val title = series?.groupValues?.get(1) ?: city.title
        val number = series?.groupValues?.get(2)
        val reading = NodeLatency[target.id]
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .pressable({ act(target.id) }, onClickLabel = if (editing) edit else target.name)
                .semantics { selected = active; contentDescription = target.name }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, Modifier.weight(1f), style = titleStyle, fontWeight = titleWeight, color = ink)
            if (number != null || reading != null || active) {
                Column(horizontalAlignment = Alignment.End) {
                    if (number != null || active) RouteMark(number, active)
                    if (reading != null) ReadingCaption(reading)
                }
            }
        }
        return
    }

    val heading: @Composable (Modifier) -> Unit = { modifier ->
        Text(city.title, modifier.heightIn(min = 48.dp)
            .pressable({ act(target.id) }, onClickLabel = if (editing) edit else target.name)
            .semantics { selected = active; heading() }.wrapContentHeight(Alignment.CenterVertically),
            style = titleStyle, fontWeight = titleWeight, color = ink)
    }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val shortTitle = city.title.sumOf { if (it.code in 0x2E80..0xFFFF) 2L else 1L } <= 13
        if (city.routes.size == 2 && fontScale <= 1.12f && maxWidth >= 224.dp && shortTitle) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                heading(Modifier.weight(1f))
                Row(Modifier.selectableGroup()) {
                    city.routes.forEach { RouteNumber(it, selectedId, editing, act) }
                }
            }
        } else {
            Column {
                heading(Modifier.fillMaxWidth())
                LazyRow(Modifier.fillMaxWidth().selectableGroup()) {
                    items(city.routes, key = { it.profile.id }) { RouteNumber(it, selectedId, editing, act) }
                }
            }
        }
    }
}

@Composable
private fun RouteMark(number: String?, active: Boolean) {
    val tint = if (active) giltInk() else LocalContentColor.current.copy(alpha = 0.73f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (number != null) Text(number, color = tint,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "lnum, tnum"))
        if (active) Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = tint)
    }
}

@Composable
private fun RouteNumber(route: CityRoute, selectedId: Long, editing: Boolean, act: (Long) -> Unit) {
    val active = route.profile.id == selectedId
    val reading = NodeLatency[route.profile.id]
    val label = if (editing) stringResource(R.string.kone_node_edit) else stringResource(R.string.kone_atlas_route, route.number.orEmpty())
    Column(Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
        .pressable({ act(route.profile.id) }, role = if (editing) Role.Button else Role.RadioButton, onClickLabel = label)
        .semantics { selected = active; contentDescription = route.profile.name }.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.End) {
        RouteMark(route.number, active)
        if (reading != null) ReadingCaption(reading)
    }
}

@Composable
private fun ReadingCaption(reading: NodeReading) {
    Text(if (reading.failed) stringResource(R.string.kone_latency_unanswered) else reading.label,
        style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.78f))
}
