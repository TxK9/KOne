package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

private data class SearchNode(val profile: Profile, val code: String?, val terms: NodeSearchQuery.Entry)

@Composable
internal fun SearchableCityDirectory(
    places: List<NodePlace>,
    place: NodePlace,
    selectedId: Long,
    searchOpen: Boolean,
    onSearchChange: (Boolean) -> Unit,
    onFocus: (String?) -> Unit,
    onSelect: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    onCategories: () -> Unit,
    paper: Color,
    keyboardInset: Dp,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var trigger by remember { mutableStateOf<Rect?>(null) }
    var revealNodeId by remember { mutableStateOf<Long?>(null) }
    var backInProgress by remember { mutableStateOf(false) }
    val motion = rememberMotionOn()
    val progress = remember { Animatable(if (searchOpen) 1f else 0f) }
    val covering by remember(searchOpen) { derivedStateOf { searchOpen || progress.value > 0f } }
    val ink = LocalContentColor.current
    val label = stringResource(R.string.kone_places_search_open)
    val index by produceState<List<SearchNode>?>(null, places) {
        value = withContext(Dispatchers.Default) {
            places.flatMap { group ->
                group.nodes.map { node -> SearchNode(node, group.code, NodeSearchQuery.Entry(node.name, group.code)) }
            }.sortedBy { NodeLatency[it.profile.id]?.takeUnless(NodeReading::failed)?.ms ?: Int.MAX_VALUE }
        }
    }

    LaunchedEffect(searchOpen, backInProgress, motion) {
        if (backInProgress) return@LaunchedEffect
        val target = if (searchOpen) 1f else 0f
        if (motion) progress.animateTo(target, tween(if (searchOpen) 210 else 155, easing = FastOutSlowInEasing))
        else progress.snapTo(target)
        if (!searchOpen) {
            query = ""
            trigger = null
        }
    }

    Box(modifier) {
        // Search uses its own keyboard inset while the directory stays at its original size.
        // Search uses its own keyboard inset while the directory stays at its original size.
        CityNodeDirectory(places, place, selectedId, onFocus,
            onSearch = { at -> trigger = at; onSearchChange(true) },
            onSelect = onSelect, onEdit = onEdit, onBack = onBack, onCategories = onCategories, coveredBySearch = covering,
            revealNodeId = revealNodeId, onRevealNode = { revealNodeId = null }, paper = paper)

        if (covering) {
            val matches = remember(index, query) {
                val filter = NodeSearchQuery(query)
                index?.filter { filter.matches(it.terms) }
            }
            val results = remember(matches) { matches?.map(SearchNode::profile) }
            var searchBounds by remember { mutableStateOf(Rect.Zero) }
            var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
            Box(Modifier.matchParentSize()
                .onGloballyPositioned { overlayOrigin = it.positionInRoot() }
                .drawBehind { drawRect(paper.copy(alpha = (progress.value * 1.25f).coerceAtMost(1f))) }
                .pointerInput(Unit) { detectTapGestures {} }
                .semantics {
                    if (searchOpen) paneTitle = label else hideFromAccessibility()
                }) {
                DirectorySearchGlass(trigger, searchBounds, overlayOrigin, paper,
                    progress = { progress.value }, modifier = Modifier.matchParentSize())
                Column(Modifier.align(Alignment.TopCenter).widthIn(max = 620.dp).fillMaxSize().padding(bottom = keyboardInset)) {
                    Box(Modifier.graphicsLayer { alpha = progress.value }) {
                        DirectoryNavigation(stringResource(R.string.kone_node_directory), onBack = { onSearchChange(false) }, paper = paper)
                    }
                    Column(Modifier.padding(horizontal = DirectoryMargin)) {
                        DirectorySearchField(query, searching = searchOpen,
                            trigger = trigger?.center ?: Offset.Unspecified,
                            fraction = { progress.value }, onQuery = { query = it },
                            onBounds = { searchBounds = it },
                            onClose = { onSearchChange(false) })
                        Column(Modifier.fillMaxSize().graphicsLayer {
                            alpha = ((progress.value - 0.22f) / 0.78f).coerceIn(0f, 1f)
                            translationY = (1f - progress.value) * 6.dp.toPx()
                        }) {
                            when {
                                results == null -> Unit
                                results.isEmpty() -> Text(
                                    stringResource(R.string.kone_places_no_match),
                                    Modifier.padding(top = 24.dp),
                                    color = ink.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                else -> {
                                    Text(pluralStringResource(R.plurals.kone_places_nodes, results.size, results.size),
                                        Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
                                        color = ink.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
                                    NodeRows(results, selectedId, code = null, showFlags = true,
                                        onSelect = { id ->
                                            val result = matches?.firstOrNull { it.profile.id == id }
                                            if (searchOpen && result != null) {
                                                revealNodeId = id
                                                onFocus(result.code)
                                                onSelect(id)
                                                onSearchChange(false)
                                            }
                                        },
                                        onEdit = { id -> if (searchOpen) onEdit(id) },
                                        query = query.trim(), fullPage = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    PredictiveBackHandler(enabled = searchOpen) { events ->
        backInProgress = true
        val initial = progress.value
        try {
            events.collect { event ->
                if (motion) progress.snapTo(initial * (1f - event.progress.coerceIn(0f, 1f)))
            }
            onSearchChange(false)
        } finally {
            backInProgress = false
        }
    }
}

@Composable
private fun DirectorySearchField(
    query: String,
    searching: Boolean,
    trigger: Offset,
    fraction: () -> Float,
    onQuery: (String) -> Unit,
    onBounds: (Rect) -> Unit,
    onClose: () -> Unit,
) {
    val ink = LocalContentColor.current
    val accent = giltInk()
    val label = stringResource(R.string.kone_places_search_open)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp)
    var iconDestination by remember { mutableStateOf(Offset.Unspecified) }

    LaunchedEffect(searching) {
        if (searching) {
            withFrameNanos { }
            focus.requestFocus()
            keyboard?.show()
        } else {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }

    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 50.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) },
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(42.dp).height(48.dp)
                .onGloballyPositioned { iconDestination = it.boundsInRoot().center },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Search, null, tint = ink, modifier = Modifier.size(19.dp).graphicsLayer {
                    val delta = if (trigger.isSpecified && iconDestination.isSpecified) trigger - iconDestination else Offset.Zero
                    val remaining = 1f - fraction()
                    translationX = delta.x * remaining
                    translationY = delta.y * remaining
                })
            }
            BasicTextField(
                value = query, onValueChange = onQuery, enabled = searching, singleLine = true,
                textStyle = style.copy(color = ink), cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.weight(1f).graphicsLayer { alpha = fraction() }.focusRequester(focus)
                    .semantics { contentDescription = label },
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(label, color = ink.copy(alpha = 0.74f), style = style,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }, enabled = searching,
                modifier = Modifier.graphicsLayer { alpha = fraction() }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.kone_places_clear), Modifier.size(17.dp))
            } else {
                Spacer(Modifier.width(14.dp))
            }
        }
        TextButton(onClick = onClose, enabled = searching, modifier = Modifier.graphicsLayer { alpha = fraction() }) {
            Text(stringResource(R.string.cancel))
        }
    }
}
