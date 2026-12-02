package io.nekohasekai.sfa.selfuse

import cc.txwd.kone.shared.ShareLinkException
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NodeImportReportTest {
    @Test fun countsOnlyFinishedWritesAndKeepsTheFirstSuccessfulSelection() = runBlocking {
        val report = collectNodeImports(3, rejectedBeforeImport = 1) { index ->
            if (index == 0) throw ShareLinkException("Invalid link format")
            ImportedNode(Profile(id = index.toLong(), name = "test"), isNew = index == 2)
        }
        assertEquals(1L, report.firstId)
        assertEquals(1, report.added)
        assertEquals(1, report.existing)
        assertEquals(2, report.rejected)
    }

    @Test fun cancellationDoesNotTurnIntoASkippedNode() {
        var calls = 0
        assertThrows(CancellationException::class.java) {
            runBlocking {
                collectNodeImports(3) {
                    calls++
                    throw CancellationException("test cancellation")
                }
            }
        }
        assertEquals(1, calls)
    }
}
