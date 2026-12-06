package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Large libraries use a country index, with a list and search across countries. */
internal const val PLACES_FROM = 13

/** The place index, for finding it in tests. */
internal const val PLACE_STRIP_TAG = "kone-places"

/** From this many nodes a search button joins the place's heading. */
private const val SEARCH_FROM = PLACES_FROM

/** The node list's height in rows: enough to choose from, never enough to cover the city. */
private const val VISIBLE_ROWS = 3.5f

/** One node's row in the index. */
private val ROW_HEIGHT = 56.dp

/** The number column at the left of every row, where the node in use wears its dot. */
private val NUMBER_COLUMN = 36.dp

internal data class NodePlace(val code: String?, val name: String, val nodes: List<Profile>, val best: NodeReading?)

/** A latency to sort by: answering nodes by their time, failed and untested ones last. */
private fun rank(reading: NodeReading?): Int = reading?.takeIf { !it.failed }?.ms ?: Int.MAX_VALUE

/** [profiles] gathered by country, each place's nodes fastest first, the places fastest first and "elsewhere" last. */
internal fun nodePlaces(profiles: List<Profile>, chinese: Boolean, elsewhere: String, reading: (Long) -> NodeReading?): List<NodePlace> {
    val readings = profiles.associate { it.id to reading(it.id) }
    return profiles.groupBy { FlagIcons.codeFor(it.icon, it.name) }.map { (code, nodes) ->
        val sorted = nodes.sortedWith(compareBy({ rank(readings[it.id]) }, { it.userOrder }))
        val country = Countries.byCode(code)
        NodePlace(code, country?.let { if (chinese) it.zh else it.en } ?: elsewhere, sorted,
            sorted.firstOrNull()?.let { readings[it.id] }?.takeUnless { it.failed })
    }.sortedWith(compareBy({ it.code == null }, { rank(it.best) }, { it.name }))
}

/** Match every word across the node name and its country without matching unrelated cities. */
internal class NodeSearchQuery(query: String) {
    private val terms = normalized(query).split(WHITESPACE).filter { it.isNotEmpty() }

    fun matches(name: String, code: String?): Boolean = matches(Entry(name, code))

    fun matches(entry: Entry): Boolean = terms.all { term ->
        entry.name.contains(term) || term == entry.code || entry.countries.any { it.contains(term) }
    }

    class Entry(name: String, code: String?) {
        private val country = Countries.byCode(code)
        val name = normalized(name)
        val code = country?.code?.lowercase(java.util.Locale.ROOT)
        val countries = country?.let { listOf(it.en, it.zh).map(::normalized) }.orEmpty()
    }

    private companion object {
        fun normalized(text: String): String =
            java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC).lowercase(java.util.Locale.ROOT)

        val WHITESPACE = Regex("""\s+""")
    }
}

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

/** The index's small capitals: places, counts, numbers and figures; the node sheet's labels too. */
internal val indexCaps: TextStyle
    @Composable get() = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp, fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium)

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
    fullPage: Boolean = false,
    directorySearchOpen: Boolean = false,
    onDirectorySearchChange: (Boolean) -> Unit = {},
    onDirectoryBack: () -> Unit = {},
    onDirectoryCategories: () -> Unit = {},
    searchKeyboardInset: Dp = 0.dp,
    directorySurface: Color? = null,
) {
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val elsewhere = stringResource(R.string.kone_places_elsewhere)
    // Pin the row order for this visit so a probe finishing under the finger cannot change the choice.
    val places = if (fullPage) {
        val loaded by produceState(emptyList<NodePlace>(), profiles, chinese, elsewhere) {
            value = withContext(Dispatchers.Default) {
                nodePlaces(profiles, chinese, elsewhere) { NodeLatency[it] }
            }
        }
        loaded
    } else {
        remember(profiles, chinese, elsewhere) { nodePlaces(profiles, chinese, elsewhere) { NodeLatency[it] } }
    }
    if (places.isEmpty()) return
    val home = (places.firstOrNull { place -> place.nodes.any { it.id == selectedId } } ?: places.first()).code
    var focus by rememberSaveable { mutableStateOf(home) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val place = places.firstOrNull { it.code == focus } ?: places.first()
    if (fullPage) {
        SearchableCityDirectory(places, place, selectedId, directorySearchOpen, onDirectorySearchChange,
            onFocus = { focus = it }, onSelect = onSelect, onEdit = onEdit,
            onBack = onDirectoryBack, onCategories = onDirectoryCategories,
            paper = directorySurface ?: knineTone(), keyboardInset = searchKeyboardInset, modifier = modifier)
        return
    }

    // The board follows the eye only once it rests, so sweeping along the index flips nothing; a
    // search across every place announces none.
    LaunchedEffect(place.code, searching) {
        if (searching) {
            onFocus(null)
        } else {
            delay(360)
            onFocus(place.code)
        }
    }
    Column(modifier) {
        if (searching) {
            val ordered = remember(places) {
                places.flatMap { place -> place.nodes.map { it to place.code } }.sortedBy { rank(NodeLatency[it.first.id]) }
            }
            val words = query.trim()
            val found = remember(ordered, words) {
                val search = NodeSearchQuery(words)
                ordered.filter { (node, code) -> search.matches(node.name, code) }.map { it.first }
            }
            fun closeSearch() { query = ""; searching = false }
            BackHandler { closeSearch() }
            SearchField(query, profiles.size, onQuery = { query = it }, onClose = ::closeSearch)
            if (found.isEmpty()) {
                Column(Modifier.fillMaxWidth().heightIn(min = 114.dp).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    BText(stringResource(R.string.kone_places_no_match), style = io.nekohasekai.sfa.compose.theme.KoneType.Heading)
                    TextButton(onClick = { query = "" }) { BText(stringResource(R.string.kone_places_clear)) }
                }
            } else {
                BText(pluralStringResource(R.plurals.kone_places_nodes, found.size, found.size),
                    style = indexCaps, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                NodeRows(found, selectedId, code = null, showFlags = true, onSelect = onSelect,
                    onEdit = onEdit, query = words)
            }
        } else {
            PlaceIndex(places, place.code) { focus = it }
            AnimatedContent(
                targetState = place.code,
                transitionSpec = { fadeIn(tween(240, delayMillis = 60)) togetherWith fadeOut(tween(140)) },
                label = "place",
            ) { shownCode ->
                val shown = places.firstOrNull { it.code == shownCode } ?: place
                Column {
                    // The explicit Fastest action uses the latest successful probe even while rows stay put.
                    val fastest = shown.nodes.minByOrNull { rank(NodeLatency[it.id]) }
                    val best = fastest?.let { NodeLatency[it.id] }?.takeUnless { it.failed || it.ms == null }
                    PlaceHeader(shown.copy(best = best),
                        onSearch = if (profiles.size >= SEARCH_FROM) ({ searching = true }) else null,
                    ) { if (fastest != null && best != null) onSelect(fastest.id) }
                    Spacer(Modifier.height(8.dp))
                    NodeRows(shown.nodes, selectedId, code = shown.code, showFlags = false, onSelect = onSelect, onEdit = onEdit)
                }
            }
        }
    }
}

/**
 * The places as a line of words in small capitals, fastest first, each with its flag and its
 * count raised beside it. The one in view is in full ink with a rule under it; the rest step back.
 */
@Composable
private fun PlaceIndex(places: List<NodePlace>, focus: String?, onFocus: (String?) -> Unit) {
    val gilt = giltColor()
    val haptics = rememberHaptics()
    val locale = LocalConfiguration.current.locales[0]
    val state = rememberLazyListState()
    val index = places.indexOfFirst { it.code == focus }.coerceAtLeast(0)
    LaunchedEffect(index) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
    // The index runs to both edges of the sheet, and its first word starts on the rows' left line.
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().testTag(PLACE_STRIP_TAG),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        items(places, key = { it.code ?: "" }) { place ->
            val on = place.code == focus
            val shade by animateFloatAsState(if (on) 1f else 0.5f, tween(220), label = "placeShade")
            val rule by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "placeRule")
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .pressable(onClick = {
                        if (!on) haptics.tick()
                        onFocus(place.code)
                    }, role = Role.Tab, pressedScale = 0.95f)
                    .semantics { selected = on }
                    .padding(start = 4.dp, end = 14.dp)
                    .graphicsLayer { alpha = shade },
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier.drawBehind {
                        // A gilt rule grows out from the word's start, a little under its baseline.
                        val y = size.height + 7.dp.toPx()
                        drawRect(gilt, topLeft = Offset(0f, y), size = Size(size.width * rule, 1.4.dp.toPx()))
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (place.code != null) FlagGlyph(place.code, size = 14.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(14.dp))
                    Row {
                        BText(place.name.uppercase(locale), style = indexCaps, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
                        BText(
                            " ${place.nodes.size}",
                            style = indexCaps.copy(fontSize = 8.sp, letterSpacing = 0.4.sp, baselineShift = BaselineShift(0.7f)),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** The focused place in the serif with its count and best time, a way to search every node, and one tap for its fastest. */
@Composable
private fun PlaceHeader(place: NodePlace, onSearch: (() -> Unit)?, onFastest: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val count = pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size)
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FitText(place.name, TextStyle(fontFamily = KoneSerif, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp), minSp = 22f)
            BText(
                (place.best?.let { "$count · ${it.label}" } ?: count).uppercase(locale),
                style = indexCaps,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer { alpha = 0.6f },
            )
        }
        if (onSearch != null) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.kone_places_search_open), modifier = Modifier.size(19.dp))
            }
        }
        if (place.best != null) {
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onFastest)
                    .padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(15.dp), tint = giltColor())
                BText(stringResource(R.string.kone_places_fastest).uppercase(locale), style = indexCaps, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Nodes in a list of its own height that scrolls inside the sheet, its edges fading when there is more. */
@Composable
internal fun NodeRows(nodes: List<Profile>, selectedId: Long, code: String?, showFlags: Boolean, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit, query: String? = null, fullPage: Boolean = false) {
    val state = rememberLazyListState()
    val more = nodes.size > VISIBLE_ROWS
    // Rows that come in with the list rise into place one after another; rows scrolled to later simply show.
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    val cascade = remember { intArrayOf(0) }
    LaunchedEffect(code, query) {
        val index = if (query.isNullOrEmpty()) nodes.indexOfFirst { it.id == selectedId } else 0
        if (index > 2) state.scrollToItem(index - 2) else state.scrollToItem(0)
    }
    LazyColumn(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            // One height whatever the place holds, so the sheet never jumps between places.
            .then(if (fullPage) Modifier.fillMaxSize() else Modifier.height(ROW_HEIGHT * VISIBLE_ROWS))
            .then(if (!fullPage && more) Modifier.fadeEdges(top = state.canScrollBackward, bottom = state.canScrollForward) else Modifier),
    ) {
        itemsIndexed(nodes, key = { _, it -> it.id }) { index, node ->
            val step = remember { if (!fullPage && android.os.SystemClock.uptimeMillis() - openedAt < 450) cascade[0]++ else -1 }
            NodeLine(index.takeUnless { fullPage }, node, node.id == selectedId, code, showFlags, last = index == nodes.lastIndex, step = step, { onSelect(node.id) }, { onEdit(node.id) })
        }
    }
}

/**
 * One node in the index: its number, its name in the serif, its time, and its edit button, over a
 * hairline. The node in use is in full ink and wears a dot of ink where its number was.
 */
@Composable
private fun NodeLine(index: Int?, node: Profile, selected: Boolean, code: String?, showFlag: Boolean, last: Boolean, step: Int, onSelect: () -> Unit, onEdit: () -> Unit) {
    val ink = LocalContentColor.current
    val gilt = giltColor()
    val haptics = rememberHaptics()
    val reading = NodeLatency[node.id]
    val flag = if (showFlag) FlagIcons.codeFor(node.icon, node.name) else null
    val mark by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), label = "nodeMark")
    val shade by animateFloatAsState(if (selected) 1f else 0.8f, tween(240), label = "nodeShade")
    val motion = rememberMotionOn()
    val appear = remember { Animatable(if (step >= 0 && motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            delay(90L + step.coerceAtMost(7) * 48L)
            appear.animateTo(1f, tween(520, easing = KnineArrive))
        }
    }
    // Chosen, the row becomes a brighter strip of glass and a band of light runs across it once,
    // as light crosses a pane turned in the hand. The row already chosen when the list opens is
    // simply lit, without the sweep.
    val dark = ink.luminance() > 0.5f
    val sweep = remember { Animatable(1f) }
    var seen by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (selected && seen && motion) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(760, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
        seen = true
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14.dp.toPx()
            }
            .drawBehind {
                val lit = mark.coerceIn(0f, 1f)
                if (lit <= 0f) return@drawBehind
                val corner = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx())
                val strip = Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 3.dp.toPx(), size.width, size.height - 3.dp.toPx(), corner))
                }
                clipPath(strip) {
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = (if (dark) 0.12f else 0.50f) * lit),
                                Color.White.copy(alpha = (if (dark) 0.05f else 0.26f) * lit),
                            ),
                        ),
                    )
                    val p = sweep.value
                    if (p < 1f) {
                        val center = size.width * (-0.3f + 1.6f * p)
                        val half = size.width * 0.22f
                        drawRect(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.5f to (if (dark) Color.White.copy(alpha = 0.26f) else gilt.copy(alpha = 0.30f)),
                                1f to Color.Transparent,
                                startX = center - half,
                                endX = center + half,
                            ),
                        )
                    }
                }
                drawPath(strip, Color.White.copy(alpha = (if (dark) 0.28f else 0.85f) * lit), style = Stroke(0.7.dp.toPx()))
            },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .pressable(onClick = {
                    haptics.confirm()
                    onSelect()
                }, pressedScale = 0.985f)
                .semantics { this.selected = selected },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val markerWidth = if (index == null) 18.dp else NUMBER_COLUMN
            Box(Modifier.width(markerWidth).padding(start = 4.dp), contentAlignment = Alignment.CenterStart) {
                // The number in an italic serif, as a catalogue numbers its plates; the node in use wears a gilt dot.
                if (index != null) BText(
                    "%02d".format(index + 1),
                    style = TextStyle(fontFamily = KoneSerif, fontStyle = FontStyle.Italic, fontSize = 17.sp, fontFeatureSettings = "lnum, tnum"),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer { alpha = 0.5f * (1f - mark.coerceIn(0f, 1f)) },
                )
                Box(
                    Modifier
                        .padding(start = 3.dp)
                        .size(8.dp)
                        .graphicsLayer {
                            scaleX = mark
                            scaleY = mark
                        }
                        .clip(CircleShape)
                        .background(gilt),
                )
            }
            if (showFlag) {
                Box(Modifier.width(26.dp)) {
                    if (flag != null) FlagGlyph(flag, size = 16.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            FitText(
                if (showFlag) node.name else shortName(node.name, code),
                TextStyle(fontFamily = KoneSerif, fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.1).sp, fontFeatureSettings = "lnum"),
                minSp = 13f,
                modifier = Modifier.weight(1f).graphicsLayer { alpha = shade },
            )
            Spacer(Modifier.width(8.dp))
            if (reading != null) IndexTime(reading)
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(R.string.kone_places_more), modifier = Modifier.size(18.dp).graphicsLayer { alpha = 0.5f })
            }
        }
        if (!last) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = NUMBER_COLUMN)
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(ink.copy(alpha = 0.12f)),
            )
        }
    }
}

/**
 * A node's time as a figure in the index's column: quiet in ink when it answers well, in the
 * weather's colour when slow, and a dash in that colour when it does not answer.
 */
@Composable
internal fun IndexTime(reading: NodeReading) {
    val ink = LocalContentColor.current
    val good = !reading.failed && reading.health == NodeHealth.Good
    Box(Modifier.widthIn(min = 36.dp), contentAlignment = Alignment.CenterEnd) {
        BText(
            if (reading.failed) stringResource(R.string.kone_latency_unanswered) else reading.label,
            style = indexCaps.copy(fontSize = 12.sp, letterSpacing = 0.2.sp),
            color = if (good) ink else healthColor(reading.health, ink),
            fontWeight = if (good) FontWeight.Medium else FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer { alpha = if (good) 0.7f else 1f },
        )
    }
}

/** A search line in the sheet's own ink: no box, a hairline under the words. */
@Composable
private fun SearchField(query: String, total: Int, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val ink = LocalContentColor.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val label = stringResource(R.string.kone_places_search_open)
    val style = TextStyle(fontFamily = KoneSerif, fontSize = 21.sp, lineHeight = 26.sp, fontFeatureSettings = "lnum")
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack,
                stringResource(R.string.content_description_back), Modifier.size(20.dp)) }
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = style.copy(color = ink), cursorBrush = SolidColor(giltInk()),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = label },
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) BText(stringResource(R.string.kone_places_search, total), style = style,
                            maxLines = 1, modifier = Modifier.graphicsLayer { alpha = 0.65f })
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) {
                Icon(Icons.Default.Close, stringResource(R.string.kone_places_clear), Modifier.size(18.dp))
            }
        }
        DoubleRule(alpha = 0.55f)
    }
}

/** Fades the top and bottom of a scrolling list where more waits beyond the edge. */
private fun Modifier.fadeEdges(top: Boolean, bottom: Boolean): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (size.height <= 0f) return@drawWithContent
        val edge = (28.dp.toPx() / size.height).coerceAtMost(0.5f)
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
