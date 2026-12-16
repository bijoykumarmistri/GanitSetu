package com.ganitsetu.app.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BugReportManagerTest {

    @Test
    fun formatBugReport_truncatesToMaxLinesAndPreservesHeader() {
        val header = "=== GanitSetu Bug Report ===\nPackage: com.ganitsetu.app"
        val logs = (1..15).map { "line-$it" }

        val report = BugReportManager.formatBugReport(
            header = header,
            logLines = logs,
            maxLines = 5,
        )

        assertTrue(report.contains("Package: com.ganitsetu.app"))
        assertTrue(report.contains("last 5 lines"))
        assertFalse(report.contains("line-10\n"))
        assertTrue(report.contains("line-11"))
        assertTrue(report.contains("line-15"))
    }

    @Test
    fun formatBugReport_handlesEmptyLogLinesGracefully() {
        val report = BugReportManager.formatBugReport(
            header = "Header",
            logLines = emptyList(),
            maxLines = 100,
        )

        assertTrue(report.contains("last 0 lines"))
        assertTrue(report.contains("No logcat entries captured"))
    }
}
