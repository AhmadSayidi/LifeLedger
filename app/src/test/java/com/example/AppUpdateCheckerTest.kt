package com.example

import com.example.data.update.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateCheckerTest {
    @Test
    fun normalizeVersionName_stripsPrefixAndWhitespace() {
        assertEquals("1.4", AppUpdateChecker.normalizeVersionName("v1.4"))
        assertEquals("1.4", AppUpdateChecker.normalizeVersionName(" V1.4 "))
        assertEquals("1.4.0", AppUpdateChecker.normalizeVersionName("1.4.0"))
        assertEquals("debug-apk-build-12-1", AppUpdateChecker.normalizeVersionName("debug-apk-build-12-1"))
    }

    @Test
    fun compareVersionNames_handlesPrefixedAndPlainSemver() {
        assertEquals(1, AppUpdateChecker.compareVersionNames("v1.4", "1.3"))
        assertEquals(1, AppUpdateChecker.compareVersionNames("1.4", "1.3"))
        assertEquals(0, AppUpdateChecker.compareVersionNames("v1.4", "1.4"))
        assertEquals(0, AppUpdateChecker.compareVersionNames("1.4.0", "v1.4"))
        assertEquals(1, AppUpdateChecker.compareVersionNames("v1.10", "1.4"))
        assertEquals(-1, AppUpdateChecker.compareVersionNames("v1.4", "1.4.1"))
        assertEquals(1, AppUpdateChecker.compareVersionNames("V2.0", "1.9.9"))
        assertNull(AppUpdateChecker.compareVersionNames("debug-apk-build-12-1", "1.4"))
    }
}
