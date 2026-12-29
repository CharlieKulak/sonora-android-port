package org.sonorahq.sonora.ui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test
    fun compact4x3LandscapeClassifiesCompactRailAndSideBySide() {
        // 1280x960 at 320dpi (640x480dp) and 420dpi (~488x366dp)
        for ((w, h) in listOf(640f to 480f, 569f to 427f, 488f to 366f)) {
            val metrics = computeLayoutMetrics(w, h)
            assertEquals("Expected CompactLandscape4x3 for ${w}x${h}", ScreenForm.CompactLandscape4x3, metrics.form)
            assertTrue(metrics.useSidebar)
            assertTrue(metrics.useCompactRail)
            assertTrue(metrics.nowPlayingSideBySide)
            assertTrue(metrics.gridColumns in 3..4)
        }
    }

    @Test
    fun wide16x9LandscapeClassifiesWideSidebar() {
        // 1920x1080 at 360dpi (~853x480dp) and 420dpi (~731x411dp)
        for ((w, h) in listOf(853f to 480f, 731f to 411f)) {
            val metrics = computeLayoutMetrics(w, h)
            assertEquals("Expected WideLandscape16x9 for ${w}x${h}", ScreenForm.WideLandscape16x9, metrics.form)
            assertTrue(metrics.useSidebar)
            assertFalse(metrics.useCompactRail)
            assertTrue(metrics.nowPlayingSideBySide)
            assertTrue(metrics.gridColumns in 4..5)
        }
    }

    @Test
    fun portraitPhoneUsesBottomNavigation() {
        val metrics = computeLayoutMetrics(393f, 851f)
        assertEquals(ScreenForm.PortraitPhone, metrics.form)
        assertFalse(metrics.useSidebar)
        assertFalse(metrics.nowPlayingSideBySide)
    }

    @Test
    fun autoScaleTightensOnHighDpi4x3() {
        val highDpi4x3 = autoScaleForViewport(488f, 366f, ScreenForm.CompactLandscape4x3)
        assertTrue("Expected slight tightening on high-DPI 4:3, got $highDpi4x3", highDpi4x3 < 1.0f)
    }
}
