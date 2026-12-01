package io.nekohasekai.sfa.compose.screen.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.util.FlagGlyph
import kotlinx.coroutines.delay

/*
 * The connection card: where the traffic leaves, laid out like the city's own label. The exit's
 * place in the serif, then the address, its network, the node, the time and the speed, each a
 * quiet line. Values roll in like an airport's departure board when they change, never at rest.
 */

/** "203.0.••.••": an IPv4 address keeps its first half, an IPv6 address its first two groups. */
internal fun maskedIp(ip: String): String =
    if (':' in ip) ip.split(':').filter { it.isNotEmpty() }.take(2).joinToString(":") + ":…"
    else ip.split('.').let { parts -> if (parts.size == 4) "${parts[0]}.${parts[1]}.••.••" else "••••" }

/** "AS2914 · NTT America", whichever parts are known. */
internal fun networkLine(info: ExitInfo?): String? = listOfNotNull(info?.asn, info?.operator).joinToString(" · ").ifBlank { null }

/**
 * Text that arrives like a split-flap board: when it changes, each character rolls in from below,
 * one after another, about 25 ms apart. The first showing settles at once.
 */
@Composable
internal fun FlapText(text: String, style: TextStyle, modifier: Modifier = Modifier, fontWeight: FontWeight? = null) {
    // Each character is a cell of its own, which drops the style's letter spacing; it goes back in
    // between the cells, so a flipping line keeps the spacing of a still one.
    // Only positive spacing is handed out; a tightened style (the exit's city) keeps its cells as they come.
    val gap = with(LocalDensity.current) { if (style.letterSpacing.isSp && style.letterSpacing.value > 0f) style.letterSpacing.toDp() else 0.dp }
    val cell = if (gap > 0.dp) style.copy(letterSpacing = 0.sp) else style
    // The board keeps as many cells as it has ever needed: a longer line flips its new letters in
    // cell by cell like the rest, and a shorter one flips the letters it no longer needs to blanks,
    // rather than letters appearing or vanishing ahead of the flip.
    val widest = remember { intArrayOf(0) }
    widest[0] = maxOf(widest[0], text.length)
    val cells = text.padEnd(widest[0])
    // Cells that join after the first showing start blank and flip in; the first showing settles at once.
    val shown = remember { booleanArrayOf(false) }
    SideEffect { shown[0] = true }
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        cells.forEachIndexed { index, char ->
            FlapCell(char, index, startBlank = shown[0], cell, fontWeight, if (index < cells.lastIndex) Modifier.padding(end = gap) else Modifier)
        }
    }
}

@Composable
private fun FlapCell(char: Char, index: Int, startBlank: Boolean, style: TextStyle, fontWeight: FontWeight?, modifier: Modifier) {
    var target by remember { mutableStateOf(if (startBlank) ' ' else char) }
    LaunchedEffect(char) { target = char }
    AnimatedContent(
        targetState = target,
        // Quick and close together, the old letter gone before the new is half in, so a line in the
        // middle of turning never reads as a jumble.
        transitionSpec = {
            (slideInVertically(tween(220, delayMillis = index * 18, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160, delayMillis = 40 + index * 18))) togetherWith
                (slideOutVertically(tween(160, delayMillis = index * 18)) { -it } + fadeOut(tween(90, delayMillis = index * 18)))
        },
        label = "flap",
        modifier = modifier,
    ) { letter -> BText(letter.toString(), style = style, fontWeight = fontWeight, maxLines = 1, softWrap = false) }
}

/** The card's content, for the sheet that rises from the status line. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExitCard(uiState: DashboardUiState, exit: ExitIpUi, host: KnineHost, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val info = exit.info
    val country = Countries.byCode(info?.country)
    val countryName = country?.let { if (chinese) it.zh else it.en }
    val city = info?.city
    // The city in the serif, its country beside "Exit" above it: a long "City, Country" never runs off the card.
    val place = when {
        city != null -> city
        countryName != null -> countryName
        exit.detecting -> stringResource(R.string.kone_card_finding)
        else -> stringResource(R.string.kone_card_unknown)
    }
    val overline = listOfNotNull(stringResource(R.string.kone_card_exit), countryName?.takeIf { city != null }).joinToString("  ·  ")
    val selected = uiState.profiles.firstOrNull { it.id == uiState.selectedProfileId }
    val uptime = rememberUptime(uiState.serviceStartTime)
    var revealed by remember(info?.ip) { mutableStateOf(false) }
    LaunchedEffect(revealed) {
        if (revealed) {
            delay(3_000)
            revealed = false
        }
    }
    val copied = stringResource(R.string.kone_card_copied)
    Column(modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.padding(bottom = 8.dp).rise(entrance(60, 620), 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val code = info?.country
            if (code != null && country != null) FlagGlyph(code, size = 28.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(26.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // "Exit" and the country in gilt, as an engraved card names its sender.
                BText(
                    overline.uppercase(LocalConfiguration.current.locales[0]),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
                    color = giltInk(),
                    adaptive = false,
                    maxLines = 1,
                )
                FlapText(place, TextStyle(fontFamily = KoneSerif, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp, fontFeatureSettings = "lnum"))
            }
        }
        DoubleRule(Modifier.padding(bottom = 4.dp))
        CardLine(
            appearAfter = 180,
            label = stringResource(R.string.kone_card_ip),
            value = info?.ip?.let { if (revealed) it else maskedIp(it) } ?: if (exit.detecting) "…" else "—",
            flap = true,
            modifier = if (info != null) {
                Modifier.combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.kone_card_reveal),
                    onLongClickLabel = copied,
                    onLongClick = {
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("IP", info.ip))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    },
                    onClick = { revealed = !revealed },
                )
            } else Modifier,
        )
        CardLine(stringResource(R.string.kone_card_network), networkLine(info) ?: if (exit.detecting) "…" else "—", flap = true, appearAfter = 230)
        CardLine(
            stringResource(R.string.kone_card_node),
            listOfNotNull(selected?.name, selected?.let { NodeLatency[it.id] }?.takeIf { !it.failed }?.label).joinToString("  ·  ").ifBlank { "—" },
            appearAfter = 280,
        )
        if (uptime.isNotEmpty()) CardLine(stringResource(R.string.kone_card_time), uptime, appearAfter = 330)
        CardLine(stringResource(R.string.kone_card_speed), "↓ ${uiState.downlink}   ↑ ${uiState.uplink}", rule = host.homeState != HomeState.None, appearAfter = 380)
        if (host.homeState != HomeState.None) {
            // Only here does Home lead to its own page, and only when asked: the whole line opens it,
            // so its state is read in full rather than cut short beside a button.
            Row(
                Modifier
                    .rise(entrance(430), 10.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.kone_card_open), onClick = host.openHome)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardLabel(stringResource(R.string.kone_card_home))
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeDot(host.homeState)
                    FitText(host.homeStatus, MaterialTheme.typography.bodyMedium, minSp = 11f, lines = 2, modifier = Modifier.weight(1f, fill = false))
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp).graphicsLayer { alpha = 0.6f })
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private val LABEL_WIDTH: Dp = 96.dp

@Composable
private fun CardLabel(text: String) {
    BText(
        text.uppercase(LocalConfiguration.current.locales[0]),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
        maxLines = 1,
        modifier = Modifier.width(LABEL_WIDTH).graphicsLayer { alpha = 0.6f },
    )
}

/**
 * One line of the card: a small-capitals label and its value, the value whole, never cut, over a
 * hairline like the rows of the node index ([rule] off for the last line).
 */
@Composable
private fun CardLine(label: String, value: String, modifier: Modifier = Modifier, flap: Boolean = false, rule: Boolean = true, appearAfter: Long = 0L) {
    val ink = LocalContentColor.current
    // Each line rises into place a beat after the one above it as the card opens.
    val appear = entrance(appearAfter, 520)
    Row(
        Modifier
            .rise(appear, 10.dp)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (rule) Modifier.drawBehind {
                    val line = 0.6.dp.toPx()
                    drawRect(ink.copy(alpha = 0.12f), topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
                } else Modifier,
            )
            .clip(RoundedCornerShape(10.dp))
            .then(modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardLabel(label)
        val style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
        if (flap) {
            Box(Modifier.weight(1f)) { FlapText(value, style) }
        } else {
            FitText(value, style, minSp = 11f, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Home's state as a mark, never a link: a small house with a dot, green when online, a breathing
 * amber while it settles, red when it needs a hand.
 */
@Composable
internal fun HomeDot(state: HomeState, modifier: Modifier = Modifier) {
    if (state == HomeState.None) return
    val ink = LocalContentColor.current
    val moving = rememberMotionOn()
    val breath by rememberInfiniteTransition(label = "homeDot").animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "homeBreath")
    val dot = when (state) {
        HomeState.Online -> okColor(ink)
        HomeState.NeedsAction -> Color(0xFFE0674F)
        else -> Color(0xFFE2A93B)
    }
    Box(modifier.size(18.dp)) {
        Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(16.dp).align(Alignment.Center))
        Canvas(Modifier.size(6.dp).align(Alignment.BottomEnd)) {
            val alpha = if (state == HomeState.Settling && moving) breath else 1f
            drawCircle(dot.copy(alpha = alpha))
        }
    }
}
