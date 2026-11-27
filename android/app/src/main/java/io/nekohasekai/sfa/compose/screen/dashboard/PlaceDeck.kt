package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.delay

/*
 * Many nodes, chosen by place. A long list is gathered by the country each node's flag or name
 * says, and the sheet keeps one height whatever the count: a strip of places, fastest first, then
 * the chosen place's nodes, fastest first, in a list three and a half rows tall that scrolls
 * inside the sheet, so the city keeps the top of the screen. Under its place a node drops the
 * country from its name, so "美国 洛杉矶 01" reads "洛杉矶 01". Once the list is long a small
 * search button beside Fastest opens a field in the strip's place. Focusing a place lets the city
 * behind become that country's.
 */

/** From this many nodes the sheet gathers them by place instead of listing them. */
internal const val PLACES_FROM = 13

/** A place card's height. */
private val PLACE_HEIGHT = 64.dp

/** The place strip, for finding it in tests. */
internal const val PLACE_STRIP_TAG = "kone-places"

/** From this many nodes a search card leads the places. */
private const val SEARCH_FROM = 25

/** The node list's height in rows: enough to choose from, never enough to cover the city. */
private const val VISIBLE_ROWS = 3.5f

internal data class NodePlace(val code: String?, val name: String, val nodes: List<Profile>, val best: NodeReading?)

/** A latency to sort by: answering nodes by their time, failed and untested ones last. */
private fun rank(reading: NodeReading?): Int = reading?.takeIf { !it.failed }?.ms ?: Int.MAX_VALUE

/** [profiles] gathered by country, each place's nodes fastest first, the places fastest first and "elsewhere" last. */
internal fun nodePlaces(profiles: List<Profile>, chinese: Boolean, elsewhere: String, reading: (Long) -> NodeReading?): List<NodePlace> =
    profiles.groupBy { FlagIcons.codeFor(it.icon, it.name) }.map { (code, nodes) ->
        val sorted = nodes.sortedWith(compareBy({ rank(reading(it.id)) }, { it.userOrder }))
        val country = Countries.byCode(code)
        NodePlace(code, country?.let { if (chinese) it.zh else it.en } ?: elsewhere, sorted, sorted.firstOrNull()?.let { reading(it.id) }?.takeIf { !it.failed })
    }.sortedWith(compareBy({ it.code == null }, { rank(it.best) }, { it.name }))

private val REGIONAL = Regex("[\\x{1F1E6}-\\x{1F1FF}]")
private const val SEPARATORS = " -_|·:：/\t"

/** [name] without its leading flag and country, when something is left: the place already says it. */
internal fun shortName(name: String, code: String?): String {
    val bare = name.replace(REGIONAL, "").trim()
    val country = Countries.byCode(code) ?: return bare.ifEmpty { name }
    val words = (listOf(country.zh, country.en, country.code) + country.words).filter { it.isNotBlank() }.sortedByDescending { it.length }
    for (word in words) {
        if (bare.startsWith(word, ignoreCase = true)) {
            val rest = bare.substring(word.length).trimStart { it in SEPARATORS }
            if (rest.isNotEmpty() && (word.any { it.code > 0x2E80 } || bare.getOrNull(word.length)?.let { it in SEPARATORS } == true)) return rest
        }
    }
    return bare.ifEmpty { name }
}

/**
 * The node sheet's content for a long list: places, then the chosen place's nodes. [onFocus] is
 * told the focused country (ISO code, or null for nodes of no country) once the eye rests on it.
 */
@Composable
internal fun PlaceDeck(
    profiles: List<Profile>,
    selectedId: Long,
    onSelect: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onFocus: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val elsewhere = stringResource(R.string.kone_places_elsewhere)
    val places = nodePlaces(profiles, chinese, elsewhere) { NodeLatency[it] }
    if (places.isEmpty()) return
    val home = places.firstOrNull { place -> place.nodes.any { it.id == selectedId } }?.code ?: places.first().code
    var focus by rememberSaveable { mutableStateOf(home) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val place = places.firstOrNull { it.code == focus } ?: places.first()
    // The city follows the eye only once it rests, so sweeping along the strip loads nothing.
    LaunchedEffect(place.code) {
        delay(360)
        onFocus(place.code)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (searching) {
            SearchField(query, profiles.size, onQuery = { query = it }, onClose = { searching = false; query = "" })
        }
        // Searching lists every node at once, fastest first, and narrows as the words come.
        if (searching) {
            val words = query.trim()
            val found = profiles.filter { profile ->
                profile.name.contains(words, ignoreCase = true) ||
                    Countries.byCode(FlagIcons.codeFor(profile.icon, profile.name))?.let { it.zh.contains(words) || it.en.contains(words, ignoreCase = true) } == true
            }.sortedBy { rank(NodeLatency[it.id]) }
            NodeRows(found, selectedId, code = null, showFlags = true, onSelect = onSelect, onEdit = onEdit)
        } else if (!searching) {
            PlaceStrip(places, place.code) { focus = it }
            AnimatedContent(
                targetState = place.code,
                transitionSpec = { fadeIn(tween(240, delayMillis = 60)) togetherWith fadeOut(tween(140)) },
                label = "place",
            ) { shownCode ->
                val shown = places.firstOrNull { it.code == shownCode } ?: place
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PlaceHeader(
                        shown,
                        onSearch = if (profiles.size >= SEARCH_FROM) ({ searching = true }) else null,
                    ) { shown.nodes.firstOrNull { rank(NodeLatency[it.id]) != Int.MAX_VALUE }?.let { onSelect(it.id) } }
                    NodeRows(shown.nodes, selectedId, code = shown.code, showFlags = false, onSelect = onSelect, onEdit = onEdit)
                }
            }
        }
    }
}

/** The places side by side, fastest first; the focused one filled. */
@Composable
private fun PlaceStrip(places: List<NodePlace>, focus: String?, onFocus: (String?) -> Unit) {
    val ink = LocalContentColor.current
    val state = rememberLazyListState()
    val index = places.indexOfFirst { it.code == focus }.coerceAtLeast(0)
    LaunchedEffect(index) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
    LazyRow(state = state, modifier = Modifier.testTag(PLACE_STRIP_TAG), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
        items(places, key = { it.code ?: "" }) { place ->
            val on = place.code == focus
            val fill by animateColorAsState(ink.copy(alpha = if (on) 0.12f else 0.04f), tween(220), label = "placeFill")
            val edge by animateColorAsState(ink.copy(alpha = if (on) 0.34f else 0.1f), tween(220), label = "placeEdge")
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier
                    .size(width = 96.dp, height = PLACE_HEIGHT)
                    .clip(shape)
                    .background(fill)
                    .border(0.8.dp, edge, shape)
                    .clickable(role = Role.Tab) { onFocus(place.code) }
                    .semantics { selected = on }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (place.code != null) FlagGlyph(place.code, size = 20.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.weight(1f))
                    BText(
                        place.best?.let { "${place.nodes.size} · ${it.label.removeSuffix(" ms")}" } ?: "${place.nodes.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = 0.66f },
                    )
                }
                FitText(place.name, MaterialTheme.typography.labelLarge.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium), minSp = 10f)
            }
        }
    }
}

/** The focused place in the serif, its count, a way to search every node, and one tap for its fastest node. */
@Composable
private fun PlaceHeader(place: NodePlace, onSearch: (() -> Unit)?, onFastest: () -> Unit) {
    val ink = LocalContentColor.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The count keeps its whole width; a long country name steps down a little instead.
            FitText(
                place.name,
                TextStyle(fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 28.sp),
                minSp = 17f,
                modifier = Modifier.weight(1f, fill = false),
            )
            BText(
                pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 3.dp).graphicsLayer { alpha = 0.6f },
            )
        }
        if (onSearch != null) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.kone_places_search_open), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
        }
        if (place.best != null) {
            Row(
                Modifier
                    .heightIn(min = 36.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.08f))
                    .clickable(role = Role.Button, onClick = onFastest)
                    .padding(start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                BText(stringResource(R.string.kone_places_fastest), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** Nodes in a list of its own height that scrolls inside the sheet, its edges fading when there is more. */
@Composable
private fun NodeRows(nodes: List<Profile>, selectedId: Long, code: String?, showFlags: Boolean, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val state = rememberLazyListState()
    val rowHeight = 52.dp
    val more = nodes.size > VISIBLE_ROWS
    LaunchedEffect(code) {
        val index = nodes.indexOfFirst { it.id == selectedId }
        if (index > 2) state.scrollToItem(index - 2) else state.scrollToItem(0)
    }
    LazyColumn(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = rowHeight * VISIBLE_ROWS)
            .then(if (more) Modifier.fadeEdges(top = state.canScrollBackward, bottom = state.canScrollForward) else Modifier),
    ) {
        itemsIndexed(nodes, key = { _, it -> it.id }) { _, node ->
            NodeLine(node, node.id == selectedId, code, showFlags, rowHeight, { onSelect(node.id) }, { onEdit(node.id) })
        }
    }
}

@Composable
private fun NodeLine(node: Profile, selected: Boolean, code: String?, showFlag: Boolean, height: androidx.compose.ui.unit.Dp, onSelect: () -> Unit, onEdit: () -> Unit) {
    val reading = NodeLatency[node.id]
    val flag = if (showFlag) FlagIcons.codeFor(node.icon, node.name) else null
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onSelect)
            .semantics { this.selected = selected }
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showFlag) {
            Box(Modifier.width(30.dp)) { if (flag != null) FlagGlyph(flag, size = 18.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp)) }
        }
        FitText(
            if (showFlag) node.name else shortName(node.name, code),
            MaterialTheme.typography.bodyLarge.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            minSp = 12f,
            modifier = Modifier.weight(1f),
            measureAs = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.width(8.dp))
        if (reading != null) HealthLabel(reading, unit = false)
        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) { AnimatedCheck(selected) }
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(R.string.kone_places_more), modifier = Modifier.size(18.dp).graphicsLayer { alpha = 0.7f })
        }
    }
}

/** A quiet search field in the sheet's own ink. */
@Composable
private fun SearchField(query: String, total: Int, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val ink = LocalContentColor.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(ink.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp).graphicsLayer { alpha = 0.7f })
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                BText(stringResource(R.string.kone_places_search, total), style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.graphicsLayer { alpha = 0.55f })
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = ink),
                cursorBrush = SolidColor(ink),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        Box(Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.kone_places_clear), modifier = Modifier.size(16.dp))
        }
    }
}

/** Fades the top and bottom of a scrolling list where more waits beyond the edge. */
private fun Modifier.fadeEdges(top: Boolean, bottom: Boolean): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = 28.dp.toPx() / size.height
        drawRect(
            Brush.verticalGradient(
                0f to if (top) Color.Transparent else Color.Black,
                edge to Color.Black,
                1f - edge to Color.Black,
                1f to if (bottom) Color.Transparent else Color.Black,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
