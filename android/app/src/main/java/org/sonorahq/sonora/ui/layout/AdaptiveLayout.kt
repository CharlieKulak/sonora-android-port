package org.sonorahq.sonora.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sonora's Android layout ladder, adapting cleanly across compact 4:3 displays,
 * wide 16:9 / tablet displays, and portrait phones:
 *
 * - [CompactLandscape4x3]: 4:3 / near-square landscape screens (e.g. 1280x960). Uses a compact
 *   left icon rail to preserve vertical space, dense crisp grids, compact 54dp mini-player bar,
 *   and side-by-side Now Playing + Lyrics/Queue split.
 * - [WideLandscape16x9]: Wide landscape screens (e.g. 1920x1080, tablets). Uses a desktop-style
 *   labeled sidebar rail, spacious grids, and roomy Now Playing + large synced lyrics split.
 * - [PortraitPhone]: Vertical portrait screens. Uses a bottom navigation bar + stacked Now Playing.
 */
enum class ScreenForm {
    CompactLandscape4x3,
    WideLandscape16x9,
    PortraitPhone,
}

@Immutable
data class SonoraLayoutMetrics(
    val form: ScreenForm,
    val widthDp: Float,
    val heightDp: Float,
    val aspectRatio: Float,
    val useSidebar: Boolean,
    val useCompactRail: Boolean,
    val sidebarWidth: Dp,
    val miniPlayerHeight: Dp,
    val topBarHeight: Dp,
    val gridColumns: Int,
    val cardWidth: Dp,
    val horizontalPadding: Dp,
    val itemSpacing: Dp,
    val rowHeight: Dp,
    val nowPlayingSideBySide: Boolean,
    val nowPlayingArtFraction: Float,
)

val LocalSonoraLayout = compositionLocalOf {
    computeLayoutMetrics(widthDp = 560f, heightDp = 420f)
}

fun classifyScreenForm(widthDp: Float, heightDp: Float): ScreenForm {
    if (heightDp <= 0f || widthDp <= 0f) return ScreenForm.CompactLandscape4x3
    val ratio = widthDp / heightDp
    return when {
        ratio < 1.05f -> ScreenForm.PortraitPhone
        ratio >= 1.52f && widthDp >= 620f -> ScreenForm.WideLandscape16x9
        else -> ScreenForm.CompactLandscape4x3
    }
}

/**
 * Computes an automatic density multiplier for compact landscape screens so 4:3 (1280x960)
 * and 16:9 (1920x1080) displays feel crisp, balanced, and touch-friendly without cramping.
 */
fun autoScaleForViewport(rawWidthDp: Float, rawHeightDp: Float, form: ScreenForm): Float {
    return when (form) {
        ScreenForm.CompactLandscape4x3 -> {
            when {
                rawHeightDp < 350f -> 0.84f
                rawHeightDp < 410f -> 0.90f
                rawHeightDp > 560f -> 1.06f
                else -> 0.96f
            }
        }
        ScreenForm.WideLandscape16x9 -> {
            when {
                rawHeightDp < 360f -> 0.88f
                rawHeightDp < 420f -> 0.94f
                else -> 1.00f
            }
        }
        ScreenForm.PortraitPhone -> 1.00f
    }
}

fun computeLayoutMetrics(widthDp: Float, heightDp: Float): SonoraLayoutMetrics {
    val safeHeight = heightDp.coerceAtLeast(240f)
    val safeWidth = widthDp.coerceAtLeast(300f)
    val ratio = safeWidth / safeHeight
    val form = classifyScreenForm(safeWidth, safeHeight)

    return when (form) {
        ScreenForm.CompactLandscape4x3 -> {
            val railWidth = 60.dp
            val contentWidth = (safeWidth - 60f).coerceAtLeast(260f)
            val cols = when {
                contentWidth >= 560f -> 4
                contentWidth >= 380f -> 3
                else -> 2
            }
            SonoraLayoutMetrics(
                form = form,
                widthDp = safeWidth,
                heightDp = safeHeight,
                aspectRatio = ratio,
                useSidebar = true,
                useCompactRail = true,
                sidebarWidth = railWidth,
                miniPlayerHeight = 54.dp,
                topBarHeight = 44.dp,
                gridColumns = cols,
                cardWidth = if (contentWidth >= 500f) 128.dp else 112.dp,
                horizontalPadding = 12.dp,
                itemSpacing = 10.dp,
                rowHeight = 52.dp,
                nowPlayingSideBySide = true,
                nowPlayingArtFraction = 0.45f,
            )
        }
        ScreenForm.WideLandscape16x9 -> {
            val sidebarWidth = if (safeWidth >= 780f) 172.dp else 148.dp
            val contentWidth = (safeWidth - sidebarWidth.value).coerceAtLeast(360f)
            val cols = when {
                contentWidth >= 720f -> 5
                contentWidth >= 520f -> 4
                else -> 3
            }
            SonoraLayoutMetrics(
                form = form,
                widthDp = safeWidth,
                heightDp = safeHeight,
                aspectRatio = ratio,
                useSidebar = true,
                useCompactRail = false,
                sidebarWidth = sidebarWidth,
                miniPlayerHeight = 58.dp,
                topBarHeight = 46.dp,
                gridColumns = cols,
                cardWidth = 142.dp,
                horizontalPadding = 16.dp,
                itemSpacing = 12.dp,
                rowHeight = 54.dp,
                nowPlayingSideBySide = true,
                nowPlayingArtFraction = 0.40f,
            )
        }
        ScreenForm.PortraitPhone -> {
            val cols = if (safeWidth >= 460f) 3 else 2
            SonoraLayoutMetrics(
                form = form,
                widthDp = safeWidth,
                heightDp = safeHeight,
                aspectRatio = ratio,
                useSidebar = false,
                useCompactRail = false,
                sidebarWidth = 0.dp,
                miniPlayerHeight = 58.dp,
                topBarHeight = 48.dp,
                gridColumns = cols,
                cardWidth = 136.dp,
                horizontalPadding = 14.dp,
                itemSpacing = 10.dp,
                rowHeight = 56.dp,
                nowPlayingSideBySide = false,
                nowPlayingArtFraction = 1.0f,
            )
        }
    }
}

@Composable
fun screenFormLabel(form: ScreenForm): String = when (form) {
    ScreenForm.CompactLandscape4x3 -> "4:3 Compact Landscape"
    ScreenForm.WideLandscape16x9 -> "16:9 Wide Landscape"
    ScreenForm.PortraitPhone -> "Portrait"
}
