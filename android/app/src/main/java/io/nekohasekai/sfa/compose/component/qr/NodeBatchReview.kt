package io.nekohasekai.sfa.compose.component.qr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanResult
import io.nekohasekai.sfa.compose.theme.KoneSerif
import java.util.Locale

@Composable
internal fun NodeBatchReview(
    batch: QRScanResult.NodeBatch,
    saving: Boolean,
    error: String?,
    colors: ScannerColors,
    onClose: () -> Unit,
    onConfirm: (Set<Int>) -> Unit,
) {
    // Only row indices enter saved state. Credentials remain in the view model.
    var excluded by rememberSaveable { mutableStateOf(intArrayOf()) }
    val omitted = remember(excluded) { excluded.toSet() }
    val total = batch.nodes.size
    val checked = total - omitted.count { it in batch.nodes.indices }
    @Composable fun Summary() {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.kone_scan_selection, checked, total), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = colors.secondary)
                TextButton(enabled = !saving, onClick = {
                    excluded = if (checked == total) batch.nodes.indices.toList().toIntArray() else intArrayOf()
                }) {
                    Text(stringResource(if (checked == total) R.string.kone_scan_deselect else R.string.kone_scan_select_all))
                }
            }
            if (batch.rejected > 0) Text(
                pluralStringResource(R.plurals.kone_scan_rejected, batch.rejected, batch.rejected),
                style = MaterialTheme.typography.bodySmall, color = colors.secondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }

    @Composable fun Rows(modifier: Modifier) {
        LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 24.dp)) {
            itemsIndexed(batch.nodes, key = { index, _ -> index }) { index, node ->
                val selected = index !in omitted
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .toggleable(value = selected, enabled = !saving, role = Role.Checkbox) { on ->
                        excluded = (if (on) omitted - index else omitted + index).toIntArray()
                    }.padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val name = node.name?.takeIf(String::isNotBlank) ?: stringResource(R.string.kone_scan_unnamed, index + 1)
                        Text(name, color = colors.ink, style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = KoneSerif, fontSize = 21.sp, lineHeight = 27.sp, fontFeatureSettings = "lnum, tnum"),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(protocolLabel(node.outbound.optString("type")),
                            style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                    }
                    Checkbox(checked = selected, onCheckedChange = null, enabled = !saving,
                        colors = CheckboxDefaults.colors(checkedColor = colors.ink, checkmarkColor = colors.paper))
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.ink.copy(alpha = 0.14f))
            }
        }
    }

    @Composable fun Commit() {
        if (error != null) Text(error, Modifier.padding(vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, color = colors.ink)
        Button(
            onClick = { onConfirm(batch.nodes.indices.filterNot(omitted::contains).toSet()) },
            enabled = checked > 0 && !saving, shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.paper),
        ) {
            Text(if (saving) stringResource(R.string.kone_scan_saving)
                 else pluralStringResource(R.plurals.kone_scan_commit, checked, checked), fontWeight = FontWeight.SemiBold)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScannerHeading(stringResource(R.string.knine_import_nodes_title), colors, onClose, colors.paper) {}
        HorizontalDivider(Modifier.padding(horizontal = 24.dp), thickness = 0.5.dp, color = colors.ink.copy(alpha = 0.22f))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            if (maxWidth >= 540.dp && maxHeight < 360.dp) {
                val controlsWidth = (maxWidth * 0.33f).coerceAtMost(280.dp)
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(controlsWidth).fillMaxHeight()
                        .verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 12.dp)) {
                        Summary()
                        Commit()
                    }
                    Rows(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.align(Alignment.TopCenter).widthIn(max = 620.dp).fillMaxSize()) {
                    Column(Modifier.padding(horizontal = 24.dp)) { Summary() }
                    Rows(Modifier.fillMaxWidth().weight(1f))
                    Column(Modifier.padding(horizontal = 24.dp)) { Commit() }
                }
            }
        }
    }
}

private fun protocolLabel(type: String): String = when (type) {
    "trojan" -> "Trojan"
    "vmess" -> "VMess"
    "shadowsocks" -> "Shadowsocks"
    "hysteria2" -> "Hysteria2"
    "anytls" -> "AnyTLS"
    else -> type.uppercase(Locale.ROOT)
}
