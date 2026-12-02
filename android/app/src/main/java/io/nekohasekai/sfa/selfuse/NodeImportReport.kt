package io.nekohasekai.sfa.selfuse

import android.content.Context
import io.nekohasekai.sfa.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A receipt contains display information only. Node URLs and outbound credentials stay out of it. */
class NodeImportReport(
    val firstId: Long?,
    private val firstName: String?,
    val added: Int,
    val existing: Int,
    val rejected: Int,
    private val refusal: String?,
) {
    fun message(context: Context): String {
        if (firstId == null) return refusal?.let { nodeImportMessage(context, it) } ?: context.getString(R.string.kone_import_failed)
        if (added + existing == 1 && rejected == 0) {
            val text = if (added == 1) R.string.kone_import_selected else R.string.kone_import_existing
            return context.getString(text, firstName)
        }
        val resources = context.resources
        return listOfNotNull(
            resources.getQuantityString(R.plurals.kone_import_added, added, added),
            if (existing > 0) resources.getQuantityString(R.plurals.kone_import_kept, existing, existing) else null,
            if (rejected > 0) resources.getQuantityString(R.plurals.kone_import_refused, rejected, rejected) else null,
        ).joinToString(context.getString(R.string.kone_import_separator))
    }
}

internal suspend fun collectNodeImports(count: Int, rejectedBeforeImport: Int = 0, create: suspend (Int) -> ImportedNode): NodeImportReport {
    var first: ImportedNode? = null
    var added = 0
    var existing = 0
    var rejected = rejectedBeforeImport
    var refusal: String? = null
    repeat(count) { index ->
        currentCoroutineContext().ensureActive()
        try {
            val node = create(index)
            if (first == null) first = node
            if (node.isNew) added++ else existing++
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: cc.txwd.kone.shared.ShareLinkException) {
            if (refusal == null) refusal = invalid.message
            rejected++
        } catch (_: Exception) {
            rejected++
        }
    }
    return NodeImportReport(first?.profile?.id, first?.profile?.name, added, existing, rejected, refusal)
}
