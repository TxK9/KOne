package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.CityWallpapers
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.controlGlass
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/*
 * Every node, as a deck of city postcards. Each country is a postcard of its own city's painting
 * in a gilt frame, and the cards stand in a shallow arc: the one in front square to the eye, those
 * beside it turned away and dimmed. Swiping turns the deck, and the whole screen behind it becomes
 * that city, dissolving in with a slow settle; each card that comes to rest gives a soft click.
 * The country's nodes wait on a strip of glass under the deck: choosing one lights it, runs a band
 * of light across it and sets a gilt dot on it, with a firmer tap.
 */

/** One painting, small enough to slide about freely; kept while the page is open. */
@Composable
private fun rememberPainting(scene: String?, night: Boolean, sample: Int): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val picture by produceState<ImageBitmap?>(null, scene, night, sample) {
        if (scene == null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("wallpaper/images/$scene-${if (night) "night" else "day"}.webp").use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return picture
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CityPostcards(
    places: List<NodePlace>,
    place: NodePlace,
    selectedId: Long,
    onFocus: (String?) -> Unit,
    onSearch: (Rect) -> Unit,
    onSelect: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    onCategories: () -> Unit,
    coveredBySearch: Boolean,
    paper: Color,
) {
    val context = LocalContext.current.applicationContext
    val ink = LocalContentColor.current
    val night = ink.luminance() > 0.5f
    val haptics = rememberHaptics()
    val motion = rememberMotionOn()
    val scope = rememberCoroutineScope()
    val scenes = remember(places) { places.map { CityWallpapers.sceneFor(context, it.code) } }
    val cities = remember(places) {
        val choices = CityWallpapers.choices(context)
        scenes.mapIndexed { i, scene -> choices.firstOrNull { it.id == scene }?.city ?: places[i].name }
    }
    val start = places.indexOfFirst { it.code == place.code }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { places.size }
    // The card at rest decides the country; each card that comes to rest gives a soft click.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().drop(1).collect { page ->
            haptics.tick()
            onFocus(places.getOrNull(page)?.code)
        }
    }
    val semantics = if (coveredBySearch) Modifier.semantics { hideFromAccessibility() } else Modifier
    val shown = pager.currentPage.coerceIn(0, (places.size - 1).coerceAtLeast(0))

    BoxWithConstraints(Modifier.fillMaxSize().background(paper).then(semantics)) {
        val pageWidth = maxWidth
        // The city of the card in front fills the screen, dissolving in with a slow settle.
        Crossfade(targetState = shown, animationSpec = tween(if (motion) 650 else 0), label = "postcardCity") { page ->
            val art = rememberPainting(scenes.getOrNull(page), night, sample = 2)
            val settle = remember { Animatable(if (motion) 1.06f else 1f) }
            LaunchedEffect(art) { if (art != null && motion) settle.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
            if (art != null) {
                Image(
                    art, null, Modifier.fillMaxSize().graphicsLayer { scaleX = settle.value; scaleY = settle.value },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        // A veil in the page's own tone, light at the top for the title, deeper under the glass.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to paper.copy(alpha = 0.55f),
                    0.22f to paper.copy(alpha = 0.05f),
                    0.62f to paper.copy(alpha = 0.10f),
                    1f to paper.copy(alpha = 0.78f),
                ),
            ),
        )

        Column(Modifier.fillMaxSize().widthIn(max = 620.dp).align(Alignment.TopCenter)) {
            var menuOpen by remember { mutableStateOf(false) }
            DirectoryNavigation(title = stringResource(R.string.kone_node_directory), onBack = onBack, paper = paper) {
                Row(Modifier.controlGlass(paper, opacity = 0.90f), verticalAlignment = Alignment.CenterVertically) {
                    DirectorySearchButton(paper, covered = coveredBySearch, onOpen = onSearch, onAnchor = {}, pullProgress = { 0f })
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !coveredBySearch) {
                            Icon(Icons.Default.MoreHoriz, stringResource(R.string.title_others), Modifier.size(22.dp))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.categories)) },
                                leadingIcon = { Icon(Icons.Outlined.AccountTree, null) },
                                onClick = { menuOpen = false; onCategories() },
                            )
                        }
                    }
                }
            }

            // The country and its city, set as the home page sets them.
            val focused = places.getOrNull(shown)
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp)) {
                Text(
                    (focused?.name ?: "").uppercase(LocalConfiguration.current.locales[0]),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.6.sp),
                    color = ink.copy(alpha = 0.78f),
                )
                Crossfade(targetState = cities.getOrNull(shown) ?: "", animationSpec = tween(320), label = "postcardTitle") { city ->
                    Text(
                        city,
                        style = TextStyle(fontFamily = KoneSerif, fontSize = 50.sp, lineHeight = 54.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "lnum"),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // The deck.
            Spacer(Modifier.height(14.dp))
            val cardWidth = 214.dp
            val side = (pageWidth.coerceAtMost(620.dp) - cardWidth) / 2
            HorizontalPager(
                state = pager,
                pageSize = PageSize.Fixed(cardWidth),
                contentPadding = PaddingValues(horizontal = side),
                pageSpacing = 0.dp,
                beyondViewportPageCount = 2,
                // The deck gives up height before the strip of nodes does, on a short screen.
                modifier = Modifier.fillMaxWidth().weight(1f).heightIn(max = 306.dp),
            ) { page ->
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Postcard(
                    place = places[page],
                    city = cities[page],
                    scene = scenes[page],
                    night = night,
                    front = abs(offset) < 0.5f,
                    modifier = Modifier.graphicsLayer {
                        val o = offset.coerceIn(-2f, 2f)
                        val a = abs(o)
                        cameraDistance = 14f * density
                        rotationY = o * 26f
                        scaleX = 1f - a * 0.06f
                        scaleY = 1f - a * 0.06f
                        // Drawn in towards the front card, so the deck overlaps like a fanned hand.
                        translationX = o * 46.dp.toPx()
                        alpha = 1f - (a - 1f).coerceIn(0f, 1f)
                    },
                    shade = { (abs((pager.currentPage - page) + pager.currentPageOffsetFraction)).coerceAtMost(1f) },
                    onClick = { if (page != pager.currentPage) scope.launch { pager.animateScrollToPage(page) } },
                )
            }

            Spacer(Modifier.height(16.dp))
            // The country's nodes, on a strip of glass.
            if (focused != null) NodeStrip(focused, selectedId, night, onSelect = onSelect, onEdit = onEdit)
        }
    }
}

/** A city's postcard: its painting in a gilt double frame, the flag, the city and its figures. */
@Composable
private fun Postcard(
    place: NodePlace,
    city: String,
    scene: String?,
    night: Boolean,
    front: Boolean,
    modifier: Modifier,
    shade: () -> Float,
    onClick: () -> Unit,
) {
    val art = rememberPainting(scene, night, sample = 4)
    val gilt = Color(0xFFD9BE87)
    val shape = RoundedCornerShape(18.dp)
    // A band of light crosses the card that comes to the front.
    val shine = remember { Animatable(1f) }
    LaunchedEffect(front) { if (front) { shine.snapTo(0f); shine.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) } }
    val count = pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size)
    Box(
        modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(vertical = 6.dp)
            .shadow(22.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.6f))
            .clip(shape)
            .background(Color(0xFF1B2420))
            .pressable(onClick = onClick, pressedScale = 0.975f, role = Role.Button)
            .drawWithContent {
                drawContent()
                // Dimmed as it turns away.
                drawRect(Color.Black.copy(alpha = 0.42f * shade()))
                val p = shine.value
                if (p < 1f) {
                    val x = size.width * (-0.6f + 2.2f * p)
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.22f), 1f to Color.Transparent,
                            start = Offset(x - size.width * 0.3f, 0f), end = Offset(x + size.width * 0.3f, size.height),
                        ),
                    )
                }
                // One fine gilt edge; the painting runs to it, with no second frame boxing it in.
                drawRoundRect(gilt.copy(alpha = 0.6f), cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(0.8.dp.toPx()))
            },
    ) {
        if (art != null) Image(art, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.42f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.74f))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
            CompositionLocalProvider(LocalContentColor provides Color(0xFFF4F1E8)) {
                place.code?.let { FlagGlyph(it, size = 18.dp) }
                Text(
                    city,
                    style = TextStyle(fontFamily = KoneSerif, fontSize = 28.sp, lineHeight = 31.sp, fontFeatureSettings = "lnum"),
                    color = Color(0xFFF4F1E8),
                    maxLines = 2,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    (listOfNotNull(count, place.best?.takeUnless { it.failed }?.label)).joinToString(" · ").uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp, fontFeatureSettings = "tnum"),
                    color = Color(0xFFF4F1E8).copy(alpha = 0.82f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** The focused country's nodes as pills on a strip of glass; the one in use lit and marked in gilt. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NodeStrip(place: NodePlace, selectedId: Long, night: Boolean, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val ink = LocalContentColor.current
    val shape = RoundedCornerShape(26.dp)
    val count = pluralStringResource(R.plurals.kone_places_nodes, place.nodes.size, place.nodes.size)
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 18.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(if (night) Color(0xFF0C1613).copy(alpha = 0.55f) else Color(0xFFF7F3EA).copy(alpha = 0.62f))
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (night) 0.10f else 0.34f), 0.5f to Color.Transparent))
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = if (night) 0.5f else 0.95f), Color.White.copy(alpha = 0.1f))),
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(0.9.dp.toPx()),
                )
            }
            .padding(top = 14.dp, bottom = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                place.name,
                style = TextStyle(fontFamily = KoneSerif, fontSize = 21.sp, fontFeatureSettings = "lnum"),
                color = ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(count.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp), color = ink.copy(alpha = 0.7f))
        }
        Spacer(Modifier.height(10.dp))
        // The node in use first, then the fastest.
        val nodes = remember(place.nodes, selectedId) {
            place.nodes.sortedWith(
                compareBy<Profile>({ it.id != selectedId }, { NodeLatency[it.id]?.takeUnless(NodeReading::failed)?.ms ?: Int.MAX_VALUE }),
            )
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(nodes, key = { it.id }) { node -> NodePill(node, node.id == selectedId, night, onSelect, onEdit) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NodePill(node: Profile, selected: Boolean, night: Boolean, onSelect: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val ink = LocalContentColor.current
    val haptics = rememberHaptics()
    val gilt = giltColor()
    val reading = NodeLatency[node.id]
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "pillPress")
    val lit by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "pillLit")
    val sweep = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (selected && seen) { sweep.snapTo(0f); sweep.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
        seen = true
    }
    val shape = RoundedCornerShape(17.dp)
    Column(
        Modifier
            .widthIn(min = 112.dp)
            .graphicsLayer { val s = 1f - 0.04f * press; scaleX = s; scaleY = s }
            .clip(shape)
            .drawBehind {
                val base = if (night) 0.07f else 0.32f
                val top = if (night) 0.24f else 0.78f
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = base + (top - base) * lit),
                            Color.White.copy(alpha = base * 0.6f + (top * 0.5f - base * 0.6f) * lit),
                        ),
                    ),
                )
                val p = sweep.value
                if (p < 1f) {
                    val x = size.width * (-0.4f + 1.8f * p)
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.4f), 1f to Color.Transparent,
                            startX = x - size.width * 0.35f, endX = x + size.width * 0.35f,
                        ),
                    )
                }
                drawRoundRect(
                    Color.White.copy(alpha = (if (night) 0.18f else 0.6f) + 0.3f * lit),
                    cornerRadius = CornerRadius(17.dp.toPx()),
                    style = Stroke(0.7.dp.toPx()),
                )
                if (lit > 0.01f) {
                    val r = 3.6.dp.toPx() * lit
                    drawCircle(gilt.copy(alpha = 0.35f * lit), radius = r * 2.4f, center = Offset(size.width - 13.dp.toPx(), 13.dp.toPx()))
                    drawCircle(gilt, radius = r, center = Offset(size.width - 13.dp.toPx(), 13.dp.toPx()))
                }
            }
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClick = { haptics.press(); onEdit(node.id) },
                onClick = {
                    if (!selected) haptics.confirm()
                    onSelect(node.id)
                },
            )
            .semantics { this.selected = selected }
            .padding(start = 14.dp, end = 26.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Text(
            node.name,
            style = TextStyle(fontFamily = KoneSerif, fontSize = 19.sp, lineHeight = 23.sp, fontFeatureSettings = "lnum"),
            color = ink,
            maxLines = 1,
        )
        Text(
            if (reading == null) "—" else if (reading.failed) stringResource(R.string.kone_latency_unanswered) else reading.label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = if (reading?.failed == true) Color(0xFFE8765A) else ink.copy(alpha = 0.74f),
            fontWeight = if (reading?.failed == true) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
