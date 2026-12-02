package io.nekohasekai.sfa.selfuse

import cc.txwd.kone.shared.ShareLinks
import cc.txwd.kone.shared.SharedNode
import cc.txwd.kone.shared.ShareLinkException
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.VisualTransformation
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.KnineGlassAlertDialog as AlertDialog
import androidx.compose.material3.MaterialTheme
import io.nekohasekai.sfa.compose.theme.BackdropOutlinedTextField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import io.nekohasekai.libbox.Libbox
import org.json.JSONObject
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** A node from a link: the profile that holds it, and whether this import created it. */
class ImportedNode(val profile: Profile, val isNew: Boolean)

/**
 * Builds and stores a paired profile from a share link (see [ShareLinks]). The link's name
 * becomes the node name, so category recognition works right away; without one the server
 * names it. A name that points to exactly one country also gives the node that flag. A node
 * that is already here is returned instead of a copy. Throws [ShareLinkException] for a link
 * that cannot be imported.
 */
suspend fun createPairedProfile(context: Context, link: String): ImportedNode = createPairedProfile(context, ShareLinks.parse(link))

private val pairedImportLock = Mutex()

/** [createPairedProfile] for a node already read, from a link or a Clash profile. */
suspend fun createPairedProfile(context: Context, shared: SharedNode): ImportedNode = withContext(Dispatchers.IO) {
    pairedImportLock.withLock {
        existingProfile(shared.outbound)?.let { return@withLock ImportedNode(it, isNew = false) }
        val content = PairedProfile.build(shared.outbound, HomeSettings.current(), InitialRuleSets.ensure(context))
        Libbox.checkConfig(content)
        // Commit the config and its row together even when the sheet is dismissed during an import.
        withContext(NonCancellable) {
            val directory = File(context.filesDir, "configs").also { it.mkdirs() }
            val file = File.createTempFile("node-", ".json", directory)
            try {
                file.writeText(content)
                file.setReadable(false, false)
                file.setReadable(true, true)
                val typed = TypedProfile().apply { type = TypedProfile.Type.Local; path = file.absolutePath }
                val name = shared.name ?: shared.outbound.optString("server").ifBlank { "Node" }
                val country = Countries.all.filter { it.matches(name) }.singleOrNull()
                val profile = Profile(name = name, typed = typed).apply {
                    userOrder = ProfileManager.nextOrder()
                    country?.let { icon = FlagIcons.idFor(it.code) }
                }
                ImportedNode(ProfileManager.create(profile, andSelect = false), isNew = true)
            } catch (failure: Exception) {
                // An observer can fail after Room has already committed.
                val committed = try {
                    ProfileManager.list().firstOrNull { it.typed.path == file.absolutePath }
                } catch (_: Exception) {
                    throw failure
                }
                if (committed == null) {
                    file.delete()
                    throw failure
                }
                ImportedNode(committed, isNew = true)
            }
        }
    }
}

/** A local profile already carrying this node, read from its stored configuration. */
private suspend fun existingProfile(outbound: JSONObject): Profile? {
    val key = PairedProfile.nodeKey(outbound) ?: return null
    return ProfileManager.list().firstOrNull { profile ->
        profile.typed.type == TypedProfile.Type.Local && runCatching {
            val outbounds = JSONObject(File(profile.typed.path).readText()).optJSONArray("outbounds")
            outbounds != null && (0 until outbounds.length()).any { PairedProfile.nodeKey(outbounds.optJSONObject(it)) == key }
        }.getOrDefault(false)
    }
}

@Composable
fun PairedProfileDialog(onDismiss: () -> Unit, onCreated: (Profile) -> Unit, initialLink: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember(initialLink) { mutableStateOf(initialLink) }
    var revealLink by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.knine_import_nodes_title)) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.knine_import_nodes_supported), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; error = null },
                    label = { Text(stringResource(R.string.knine_import_link_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    isError = error != null,
                    visualTransformation = if (revealLink) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealLink = !revealLink }) {
                            Icon(if (revealLink) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                stringResource(if (revealLink) R.string.knine_conceal_link else R.string.knine_reveal_link))
                        }
                    },
                    singleLine = true,
                    enabled = !busy,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text(stringResource(R.string.knine_import_steps), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && link.isNotBlank(),
                onClick = {
                    busy = true
                    val input = link
                    scope.launch {
                        try {
                            val created = createPairedProfile(context, input).profile
                            link = ""
                            onCreated(created)
                            Toast.makeText(context, R.string.knine_import_done, Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } catch (failure: ShareLinkException) {
                            error = nodeImportMessage(context, failure.message)
                        } catch (_: Exception) {
                            error = context.getString(R.string.knine_import_save_failed)
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(stringResource(if (busy) R.string.knine_import_busy else R.string.knine_import_confirm)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
