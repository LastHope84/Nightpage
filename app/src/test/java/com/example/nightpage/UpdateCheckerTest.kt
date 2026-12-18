package com.example.nightpage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun comparesVersionNumbersNumerically() {
        assertTrue(UpdateChecker.isNewer("0.3.0", "0.2.2"))
        assertTrue(UpdateChecker.isNewer("0.2.10", "0.2.9"))
        assertTrue(UpdateChecker.isNewer("v1.0.0", "0.9.9"))
        assertFalse(UpdateChecker.isNewer("0.2.2", "0.2.2"))
        assertFalse(UpdateChecker.isNewer("0.2.1", "0.2.2"))
    }

    @Test
    fun ignoresBlankOrNonsenseVersions() {
        assertFalse(UpdateChecker.isNewer("", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("abc", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", ""))
    }

    @Test
    fun readsThisProjectsUpdateFile() {
        // The night sky app must ask its own repository, not LivreCat's.
        assertTrue(UpdateChecker.INDEX_URL.contains("LastHope84/Nightpage"))
        assertTrue(UpdateChecker.INDEX_URL.startsWith("https://"))
    }
}
