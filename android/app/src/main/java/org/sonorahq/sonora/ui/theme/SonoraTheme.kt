package org.sonorahq.sonora.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.sonorahq.sonora.R

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

@Immutable
data class SonoraPalette(
    val id: String,
    val displayName: String,
    val isDark: Boolean,
    val background: Color,
    val foreground: Color,
    val sidebar: Color,
    val sidebarAccent: Color,
    val sidebarBorder: Color,
    val secondary: Color,
    val secondaryHover: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val primary: Color,
    val primaryForeground: Color,
    val popover: Color,
    val progressBar: Color,
    val danger: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusInfo: Color,
    val statusError: Color,
) {
    /**
     * Applies Sonora's subtle adaptive cover-art tint wash over dark or light surfaces,
     * matching the desktop app's `Theme::tinted` aesthetic while maintaining contrast.
     */
    fun tinted(accent: Color?): SonoraPalette {
        if (accent == null) return this
        val washStrength = if (isDark) 0.14f else 0.08f
        val sidebarStrength = if (isDark) 0.10f else 0.06f
        val surfaceStrength = if (isDark) 0.18f else 0.10f
        return copy(
            background = lerp(background, accent, washStrength),
            sidebar = lerp(sidebar, accent, sidebarStrength),
            secondary = lerp(secondary, accent, surfaceStrength),
            popover = lerp(popover, accent, surfaceStrength),
            primary = if (isDark) lerp(Color(0xFFFAFAFA), accent, 0.45f) else lerp(Color(0xFF171717), accent, 0.55f),
            progressBar = lerp(progressBar, accent, 0.65f),
        )
    }
}

object SonoraPalettes {
    val Dark = SonoraPalette(
        id = "dark",
        displayName = "Sonora Dark",
        isDark = true,
        background = Color(0xFF0B0B0B),
        foreground = Color(0xFFFAFAFA),
        sidebar = Color(0xFF070707),
        sidebarAccent = Color(0x66505050),
        sidebarBorder = Color(0xFF181818),
        secondary = Color(0xFF171717),
        secondaryHover = Color(0x66363636),
        muted = Color(0xFF262626),
        mutedForeground = Color(0xFF919191),
        border = Color(0x66505050),
        primary = Color(0xFFFAFAFA),
        primaryForeground = Color(0xFF171717),
        popover = Color(0xFF141414),
        progressBar = Color(0xFFF5F5F5),
        danger = Color(0xFF7F1D1D),
        statusSuccess = Color(0xFF4ADE80),
        statusWarning = Color(0xFFFBBF24),
        statusInfo = Color(0xFF60A5FA),
        statusError = Color(0xFFFF6369),
    )

    val Light = SonoraPalette(
        id = "light",
        displayName = "Sonora Light",
        isDark = false,
        background = Color(0xFFFAFAFA),
        foreground = Color(0xFF171717),
        sidebar = Color(0xFFEDEDED),
        sidebarAccent = Color(0x66CDCDCD),
        sidebarBorder = Color(0xFFE4E4E4),
        secondary = Color(0xFFF0F0F0),
        secondaryHover = Color(0x66D5D5D5),
        muted = Color(0xFFE5E5E5),
        mutedForeground = Color(0xFF5E5E5E),
        border = Color(0x669B9B9B),
        primary = Color(0xFF171717),
        primaryForeground = Color(0xFFFAFAFA),
        popover = Color(0xFFFFFFFF),
        progressBar = Color(0xFF262626),
        danger = Color(0xFFB91C1C),
        statusSuccess = Color(0xFF16A34A),
        statusWarning = Color(0xFFD97706),
        statusInfo = Color(0xFF2563EB),
        statusError = Color(0xFFDC2626),
    )

    val CatppuccinMocha = SonoraPalette(
        id = "catppuccin_mocha",
        displayName = "Catppuccin Mocha",
        isDark = true,
        background = Color(0xFF1E1E2E),
        foreground = Color(0xFFCDD6F4),
        sidebar = Color(0xFF181825),
        sidebarAccent = Color(0x66585B70),
        sidebarBorder = Color(0xFF313244),
        secondary = Color(0xFF313244),
        secondaryHover = Color(0x6645475A),
        muted = Color(0xFF3F4153),
        mutedForeground = Color(0xFFA6ADC8),
        border = Color(0x66585B70),
        primary = Color(0xFFCBA6F7),
        primaryForeground = Color(0xFF11111B),
        popover = Color(0xFF181825),
        progressBar = Color(0xFFCBA6F7),
        danger = Color(0xFFF38BA8),
        statusSuccess = Color(0xFFA6E3A1),
        statusWarning = Color(0xFFF9E2AF),
        statusInfo = Color(0xFF89B4FA),
        statusError = Color(0xFFF38BA8),
    )

    val CatppuccinLatte = SonoraPalette(
        id = "catppuccin_latte",
        displayName = "Catppuccin Latte",
        isDark = false,
        background = Color(0xFFEFF1F5),
        foreground = Color(0xFF484B64),
        sidebar = Color(0xFFE6E9EF),
        sidebarAccent = Color(0x66BCC0CC),
        sidebarBorder = Color(0xFFCCD0DA),
        secondary = Color(0xFFE6E9EF),
        secondaryHover = Color(0x66CCD0DA),
        muted = Color(0xFFCED2DB),
        mutedForeground = Color(0xFF53556D),
        border = Color(0x66ACB0BE),
        primary = Color(0xFF8839EF),
        primaryForeground = Color(0xFFEFF1F5),
        popover = Color(0xFFEFF1F5),
        progressBar = Color(0xFF8839EF),
        danger = Color(0xFFD20F39),
        statusSuccess = Color(0xFF3F9E2A),
        statusWarning = Color(0xFFC27B19),
        statusInfo = Color(0xFF1E66F5),
        statusError = Color(0xFFD20F39),
    )

    val Dracula = SonoraPalette(
        id = "dracula",
        displayName = "Dracula",
        isDark = true,
        background = Color(0xFF282A36),
        foreground = Color(0xFFF8F8F2),
        sidebar = Color(0xFF21222C),
        sidebarAccent = Color(0x666272A4),
        sidebarBorder = Color(0xFF343746),
        secondary = Color(0xFF343746),
        secondaryHover = Color(0x6644475A),
        muted = Color(0xFF44475A),
        mutedForeground = Color(0xFFB4BCCF),
        border = Color(0x666272A4),
        primary = Color(0xFFBD93F9),
        primaryForeground = Color(0xFF282A36),
        popover = Color(0xFF21222C),
        progressBar = Color(0xFFBD93F9),
        danger = Color(0xFFFF5555),
        statusSuccess = Color(0xFF50FA7B),
        statusWarning = Color(0xFFF1FA8C),
        statusInfo = Color(0xFF8BE9FD),
        statusError = Color(0xFFFF5555),
    )

    val Nord = SonoraPalette(
        id = "nord",
        displayName = "Nord",
        isDark = true,
        background = Color(0xFF2E3440),
        foreground = Color(0xFFEDF0F5),
        sidebar = Color(0xFF272C36),
        sidebarAccent = Color(0x664C566A),
        sidebarBorder = Color(0xFF3B4252),
        secondary = Color(0xFF3B4252),
        secondaryHover = Color(0x664C566A),
        muted = Color(0xFF434C5E),
        mutedForeground = Color(0xFFCBD0D8),
        border = Color(0x664C566A),
        primary = Color(0xFF88C0D0),
        primaryForeground = Color(0xFF2E3440),
        popover = Color(0xFF3B4252),
        progressBar = Color(0xFF88C0D0),
        danger = Color(0xFFBF616A),
        statusSuccess = Color(0xFFA3BE8C),
        statusWarning = Color(0xFFEBCB8B),
        statusInfo = Color(0xFF81A1C1),
        statusError = Color(0xFFBF616A),
    )

    val GruvboxDark = SonoraPalette(
        id = "gruvbox_dark",
        displayName = "Gruvbox Dark",
        isDark = true,
        background = Color(0xFF282828),
        foreground = Color(0xFFEBDBB2),
        sidebar = Color(0xFF1D2021),
        sidebarAccent = Color(0x66665C54),
        sidebarBorder = Color(0xFF3C3836),
        secondary = Color(0xFF32302F),
        secondaryHover = Color(0x66504945),
        muted = Color(0xFF3C3836),
        mutedForeground = Color(0xFFC0B197),
        border = Color(0x66665C54),
        primary = Color(0xFFFE8019),
        primaryForeground = Color(0xFF282828),
        popover = Color(0xFF32302F),
        progressBar = Color(0xFFFE8019),
        danger = Color(0xFFFB4934),
        statusSuccess = Color(0xFFB8BB26),
        statusWarning = Color(0xFFFABD2F),
        statusInfo = Color(0xFF83A598),
        statusError = Color(0xFFFB4934),
    )

    val RosePine = SonoraPalette(
        id = "rose_pine",
        displayName = "Rosé Pine",
        isDark = true,
        background = Color(0xFF191724),
        foreground = Color(0xFFE0DEF4),
        sidebar = Color(0xFF16141F),
        sidebarAccent = Color(0x66524F67),
        sidebarBorder = Color(0xFF403D52),
        secondary = Color(0xFF1F1D2E),
        secondaryHover = Color(0x66403D52),
        muted = Color(0xFF383549),
        mutedForeground = Color(0xFFAEACC3),
        border = Color(0x66524F67),
        primary = Color(0xFFC4A7E7),
        primaryForeground = Color(0xFF191724),
        popover = Color(0xFF26233A),
        progressBar = Color(0xFFC4A7E7),
        danger = Color(0xFFEB6F92),
        statusSuccess = Color(0xFF9CCFD8),
        statusWarning = Color(0xFFF6C177),
        statusInfo = Color(0xFF31748F),
        statusError = Color(0xFFEB6F92),
    )

    val SolarizedDark = SonoraPalette(
        id = "solarized_dark",
        displayName = "Solarized Dark",
        isDark = true,
        background = Color(0xFF002B36),
        foreground = Color(0xFFB2BCBC),
        sidebar = Color(0xFF00212B),
        sidebarAccent = Color(0x53586E75),
        sidebarBorder = Color(0xFF073642),
        secondary = Color(0xFF073642),
        secondaryHover = Color(0x33586E75),
        muted = Color(0xFF163F49),
        mutedForeground = Color(0xFFA0ACAC),
        border = Color(0x66586E75),
        primary = Color(0xFF268BD2),
        primaryForeground = Color(0xFF00212B),
        popover = Color(0xFF073642),
        progressBar = Color(0xFF268BD2),
        danger = Color(0xFFDA2825),
        statusSuccess = Color(0xFF859900),
        statusWarning = Color(0xFFB58900),
        statusInfo = Color(0xFF2AA198),
        statusError = Color(0xFFDC322F),
    )

    val All = listOf(
        Dark,
        Light,
        CatppuccinMocha,
        CatppuccinLatte,
        Dracula,
        Nord,
        GruvboxDark,
        RosePine,
        SolarizedDark,
    )

    fun byId(id: String, systemDark: Boolean): SonoraPalette = when (id) {
        "system" -> if (systemDark) Dark else Light
        else -> All.firstOrNull { it.id == id } ?: Dark
    }
}

val LocalSonoraPalette = staticCompositionLocalOf { SonoraPalettes.Dark }

private val SonoraTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
    ),
)

@Composable
fun SonoraTheme(
    themeId: String = "dark",
    adaptiveTint: Color? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val palette = SonoraPalettes.byId(themeId, systemDark).tinted(adaptiveTint)
    val colorScheme: ColorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.primaryForeground,
            secondary = palette.secondary,
            onSecondary = palette.foreground,
            background = palette.background,
            onBackground = palette.foreground,
            surface = palette.secondary,
            onSurface = palette.foreground,
            surfaceVariant = palette.muted,
            onSurfaceVariant = palette.mutedForeground,
            outline = palette.border,
            error = palette.statusError,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.primaryForeground,
            secondary = palette.secondary,
            onSecondary = palette.foreground,
            background = palette.background,
            onBackground = palette.foreground,
            surface = palette.secondary,
            onSurface = palette.foreground,
            surfaceVariant = palette.muted,
            onSurfaceVariant = palette.mutedForeground,
            outline = palette.border,
            error = palette.statusError,
        )
    }

    CompositionLocalProvider(LocalSonoraPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SonoraTypography,
            content = content,
        )
    }
}
