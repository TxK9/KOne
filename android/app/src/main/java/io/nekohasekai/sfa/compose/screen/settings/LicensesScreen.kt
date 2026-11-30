package io.nekohasekai.sfa.compose.screen.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.KoneTitleStyle
import io.nekohasekai.sfa.compose.screen.dashboard.DoubleRule
import io.nekohasekai.sfa.compose.screen.dashboard.Fleuron
import io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn
import io.nekohasekai.sfa.compose.screen.dashboard.fadeUnder
import io.nekohasekai.sfa.compose.screen.dashboard.giltColor
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text

/** The route of [LicensesScreen], opened from Settings → App. */
internal const val LICENSES_ROUTE = "settings/licenses"

/**
 * Settings → App → Open-source licenses: the full text of every licence whose terms ask to travel
 * with KOne, one after another, read from assets/licenses. Each is set as a page of a fine book:
 * the licence in gilt small capitals, the work's name in the serif, a double rule, then the terms.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(navController: NavController) {
    OverrideTopBar {
        TopAppBar(
            title = { Text(stringResource(R.string.kone_licenses)) },
            navigationIcon = {
                IconButton(onClick = { navController.navigateUp() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.content_description_back),
                    )
                }
            },
        )
    }

    val context = LocalContext.current
    var notices by remember { mutableStateOf<List<Notice>>(emptyList()) }
    LaunchedEffect(Unit) {
        notices = withContext(Dispatchers.IO) { readNotices(context.applicationContext) }
    }

    val scaffoldPadding = LocalScaffoldPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            // The terms fade out just under the clear top bar instead of running through its title.
            .fadeUnder(scaffoldPadding.calculateTopPadding() + 8.dp)
            .verticalScroll(rememberScrollState())
            .padding(
                top = scaffoldPadding.calculateTopPadding() + 20.dp,
                bottom = scaffoldPadding.calculateBottomPadding() + 32.dp,
                // The rows' own left line elsewhere (group inset plus row inset).
                start = 32.dp,
                end = 32.dp,
            ),
    ) {
        notices.forEachIndexed { index, notice ->
            if (index > 0) {
                Spacer(Modifier.height(36.dp))
                Fleuron(Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(36.dp))
            }
            NoticePage(notice)
        }
    }
}

@Composable
private fun NoticePage(notice: Notice) {
    val gilt = giltColor()
    Column {
        Column(cascadeIn()) {
            if (notice.licence.isNotEmpty()) {
                Text(
                    notice.licence.uppercase(Locale.ROOT),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
                    color = gilt,
                )
                Spacer(Modifier.height(8.dp))
            }
            Text(notice.name, style = KoneTitleStyle.copy(fontSize = 30.sp, lineHeight = 34.sp))
            Spacer(Modifier.height(12.dp))
            DoubleRule(alpha = 0.5f)
        }
        Spacer(Modifier.height(18.dp))
        // The terms can be selected and copied, as a printed licence can be quoted.
        SelectionContainer {
            Column {
                notice.paragraphs.forEachIndexed { index, paragraph ->
                    if (paragraph.heading) {
                        Spacer(Modifier.height(if (index == 0) 0.dp else 16.dp))
                        Text(
                            paragraph.text,
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.alpha(0.86f),
                        )
                        Spacer(Modifier.height(6.dp))
                    } else {
                        if (index > 0 && !notice.paragraphs[index - 1].heading) Spacer(Modifier.height(10.dp))
                        Text(
                            paragraph.text,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            modifier = Modifier.alpha(0.74f),
                        )
                    }
                }
            }
        }
    }
}

private class Notice(val name: String, val licence: String, val paragraphs: List<Paragraph>)

private class Paragraph(val text: String, val heading: Boolean)

/** The works whose licence files KOne ships, by file: their name and the licence's own. */
private val KNOWN_NOTICES = mapOf(
    "cormorant-garamond-OFL.txt" to ("Cormorant Garamond" to "SIL Open Font License 1.1"),
)

private fun readNotices(context: Context): List<Notice> =
    (runCatching { context.assets.list("licenses") }.getOrNull() ?: emptyArray())
        .sorted()
        .mapNotNull { file ->
            val text = runCatching {
                context.assets.open("licenses/$file").bufferedReader().use { it.readText() }
            }.getOrNull() ?: return@mapNotNull null
            val (name, licence) = KNOWN_NOTICES[file]
                ?: (file.substringBeforeLast('.').replace('-', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) } to "")
            Notice(name, licence, paragraphs(text))
        }

/**
 * A licence file's paragraphs, re-flowed for a phone: the file breaks its lines for a terminal's
 * width, which would leave every line ragged here. Rules of dashes are left out; a short line in
 * capitals that opens a paragraph (PREAMBLE, DEFINITIONS) becomes its heading. The words are kept.
 */
private fun paragraphs(text: String): List<Paragraph> {
    val out = mutableListOf<Paragraph>()
    text.replace("\r\n", "\n").split(Regex("\n[ \t]*\n")).forEach { block ->
        val lines = block.lines().map { it.trim() }.filter { line -> line.isNotEmpty() && !line.all { it == '-' } }
        if (lines.isEmpty()) return@forEach
        val first = lines.first()
        val rest = if (isHeading(first)) {
            out += Paragraph(first, heading = true)
            lines.drop(1)
        } else {
            lines
        }
        if (rest.isNotEmpty()) out += Paragraph(rest.joinToString(" "), heading = false)
    }
    return out
}

private fun isHeading(line: String): Boolean =
    line.length <= 40 && line.any { it.isLetter() } && line == line.uppercase(Locale.ROOT)
