package com.metrodialer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Official Windows Phone 8 SDK (ThemeResources.xaml) & WVGA 480px -> 360dp unit converter.
 */
object MetroSpec {
    /** WP8 WVGA (480px) -> Android (360dp) exact ratio. */
    const val PX_SCALE = 0.75f

    /** WP8.1 WinRT effective pixels (400epx) -> Android (360dp). */
    const val EPX_SCALE = 0.90f

    fun dp(wpPx: Float): Dp = (wpPx * PX_SCALE).dp
    fun sp(wpPx: Float): TextUnit = (wpPx * PX_SCALE).sp

    // Official WP8 ThemeResources.xaml PhoneFontSize* (in WP8 px)
    const val FONT_NORMAL_PX = 20f           // -> 15.0 sp
    const val FONT_MEDIUM_PX = 22.667f       // -> 17.0 sp
    const val FONT_MEDIUM_LARGE_PX = 25.333f // -> 19.0 sp
    const val FONT_LARGE_PX = 32f            // -> 24.0 sp
    const val FONT_EXTRA_LARGE_PX = 42.667f  // -> 32.0 sp
    const val FONT_EXTRA_EXTRA_LARGE_PX = 72f // -> 54.0 sp (Pivot header)

    // Official WP8 layout constants
    val PAGE_PAD: Dp = dp(24f)               // 18.dp (ContentPanel 12 + Margin 12)
    val BORDER_THICKNESS: Dp = dp(3f)        // 2.25.dp (PhoneBorderThickness)
    val APP_BAR_HEIGHT: Dp = dp(72f)         // 54.dp (Official AppBar height)
    val APP_BAR_CIRCLE: Dp = dp(48f)         // 36.dp (Official AppBar button circle)
    val TILE_GAP: Dp = dp(12f)               // 9.dp (Official WP8 Start Tile gap)
    val PIVOT_ITEM_GAP: Dp = dp(22f)         // 16.5.dp (PivotHeaderItem padding 21+1)

    // Segoe WP typographic metrics
    const val SEGOE_LINE_EM = 1.33f
    const val SEGOE_ASCENT_EM = 1.0791f

    // Official WP8 ThemeResources.xaml Dark & Light colors
    val DARK_BG = Color(0xFF000000)
    val DARK_FG = Color(0xFFFFFFFF)
    val DARK_CHROME = Color(0xFF1F1F1F)
    val DARK_SURFACE_ELEVATED = Color(0xFF292929)
    val DARK_DISABLED = Color(0xFF666666)
    val DARK_DIVIDER = Color(0xFF2B2B2B)
    val DARK_UNSELECTED_PIVOT = Color(0x66FFFFFF) // PhonePivotUnselectedItemOpacity = 0.40

    val LIGHT_BG = Color(0xFFFFFFFF)
    val LIGHT_FG = Color(0xFF212121)              // #DE000000 over white
    val LIGHT_CHROME = Color(0xFFDDDDDD)
    val LIGHT_SURFACE_ELEVATED = Color(0xFFEBEBEB)
    val LIGHT_DISABLED = Color(0xFFB3B3B3)
    val LIGHT_DIVIDER = Color(0xFFD6D6D6)
    val LIGHT_UNSELECTED_PIVOT = Color(0x33000000) // 0.23144 * 0.87 ≈ 0.20

    val SUBTLE = Color(0xFF999999)                // PhoneSubtleColor in both Dark & Light
}

/**
 * All 20 official Windows Phone 8 Theme Settings Accent Colors (in exact WP8 Settings order).
 */
enum class MetroAccent(
    val displayName: String,
    val englishName: String,
    val color: Color
) {
    LIME("라임", "lime", Color(0xFFA4C400)),
    GREEN("그린", "green", Color(0xFF60A917)),
    EMERALD("에메랄드", "emerald", Color(0xFF008A00)),
    TEAL("틸", "teal", Color(0xFF00ABA9)),
    CYAN("시안", "cyan", Color(0xFF1BA1E2)),
    COBALT("코발트", "cobalt", Color(0xFF0050EF)),
    INDIGO("인디고", "indigo", Color(0xFF6A00FF)),
    VIOLET("바이올렛", "violet", Color(0xFFAA00FF)),
    PINK("핑크", "pink", Color(0xFFF472D0)),
    MAGENTA("마젠타", "magenta", Color(0xFFD80073)),
    CRIMSON("크림슨", "crimson", Color(0xFFA20025)),
    RED("레드", "red", Color(0xFFE51400)),
    ORANGE("오렌지", "orange", Color(0xFFFA6800)),
    AMBER("앰버", "amber", Color(0xFFF0A30A)),
    YELLOW("옐로우", "yellow", Color(0xFFE3C800)),
    BROWN("브라운", "brown", Color(0xFF825A2C)),
    OLIVE("올리브", "olive", Color(0xFF6D8764)),
    STEEL("스틸", "steel", Color(0xFF647687)),
    MAUVE("모브", "mauve", Color(0xFF76608A)),
    TAUPE("토프", "taupe", Color(0xFF87794E));

    /** Slightly darkened shade for pressed highlight on accent-filled tiles. */
    val darkShade: Color
        get() = Color(
            red = (color.red * 0.72f).coerceIn(0f, 1f),
            green = (color.green * 0.72f).coerceIn(0f, 1f),
            blue = (color.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 1f
        )

    /** Official WP8 rule: all 20 official accent tiles always use crisp white ink. */
    val onAccent: Color
        get() = Color.White

    companion object {
        fun fromName(name: String?): MetroAccent =
            entries.firstOrNull { it.name == name } ?: COBALT
    }
}

enum class MetroThemeMode(val displayName: String) {
    DARK("다크"),
    LIGHT("라이트");

    companion object {
        fun fromName(name: String?): MetroThemeMode =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

enum class DesignStyle(val displayName: String, val badgeLabel: String) {
    METRO("Windows Phone", "WP 8.1"),
    HARMONY("HarmonyOS", "HarmonyOS");

    companion object {
        fun fromName(name: String?): DesignStyle =
            entries.firstOrNull { it.name == name } ?: METRO
    }
}

val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.METRO }

/**
 * Authentic HarmonyOS 4 / NEXT Design System color tokens.
 */
object HarmonySpec {
    val BRAND_BLUE_LIGHT = Color(0xFF0A59F7)
    val BRAND_BLUE_DARK = Color(0xFF317AF7)
    val CALL_GREEN = Color(0xFF64BB5C)
    val CALL_GREEN_PRESSED = Color(0xFF4EA247)
    val END_CALL_RED = Color(0xFFE84026)
    val END_CALL_RED_PRESSED = Color(0xFFC53019)

    val LIGHT_BG = Color(0xFFF1F3F5)
    val LIGHT_CARD = Color(0xFFFFFFFF)
    val LIGHT_ELEVATED = Color(0xFFE6E8EC)
    val LIGHT_DIVIDER = Color(0x14000000)
    val LIGHT_TEXT_PRIMARY = Color(0xFF182431)
    val LIGHT_TEXT_SECONDARY = Color(0xFF66707C)
    val LIGHT_TEXT_MUTED = Color(0xFF99A2AD)

    val DARK_BG = Color(0xFF000000)
    val DARK_CARD = Color(0xFF1C1C1E)
    val DARK_ELEVATED = Color(0xFF2B2B2F)
    val DARK_DIVIDER = Color(0x18FFFFFF)
    val DARK_TEXT_PRIMARY = Color(0xFFEAECEF)
    val DARK_TEXT_SECONDARY = Color(0xFF9A9FA8)
    val DARK_TEXT_MUTED = Color(0xFF686D76)

    val CARD_RADIUS = 22.dp
    val BUTTON_RADIUS = 20.dp
    val PAGE_PAD = 16.dp

    val AVATAR_PALETTE = listOf(
        Color(0xFF0A59F7),
        Color(0xFF46B1E3),
        Color(0xFF64BB5C),
        Color(0xFFF9A01E),
        Color(0xFFE84026),
        Color(0xFF8A63D2),
        Color(0xFF00A8A3),
        Color(0xFFEB6B97)
    )

    fun avatarColorFor(seed: String): Color {
        val idx = (seed.hashCode() and 0x7FFFFFFF) % AVATAR_PALETTE.size
        return AVATAR_PALETTE[idx]
    }
}

@Immutable
data class MetroColors(
    val isDark: Boolean = true,
    val background: Color = MetroSpec.DARK_BG,
    val foreground: Color = MetroSpec.DARK_FG,
    val chrome: Color = MetroSpec.DARK_CHROME,
    val surface: Color = Color(0xFF1A1A1A),
    val surfaceElevated: Color = MetroSpec.DARK_SURFACE_ELEVATED,
    val divider: Color = MetroSpec.DARK_DIVIDER,
    val textPrimary: Color = MetroSpec.DARK_FG,
    val textSecondary: Color = MetroSpec.SUBTLE,
    val textMuted: Color = MetroSpec.DARK_DISABLED,
    val pivotUnselected: Color = MetroSpec.DARK_UNSELECTED_PIVOT,
    val accent: Color = MetroAccent.COBALT.color,
    val accentDark: Color = MetroAccent.COBALT.darkShade,
    val onAccent: Color = Color.White,
    val callGreen: Color = Color(0xFF008A00),
    val endCallRed: Color = Color(0xFFE51400),
    val missedRed: Color = Color(0xFFE51400),
    val textBoxIdleBg: Color = Color(0xFFBFBFBF),
    val textBoxFocusBg: Color = Color(0xFFFFFFFF),
    val textBoxInk: Color = Color(0xFF000000)
)

val LocalMetroColors = staticCompositionLocalOf { MetroColors() }

@Suppress("DEPRECATION")
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

/**
 * Windows Phone 8 Segoe WP typographic scale with tight line metrics (includeFontPadding = false).
 */
val MetroTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraLight,
        fontSize = MetroSpec.sp(MetroSpec.FONT_EXTRA_EXTRA_LARGE_PX), // 54.sp
        lineHeight = (54f * MetroSpec.SEGOE_LINE_EM).sp,
        letterSpacing = (-1.2).sp,
        platformStyle = NoFontPadding
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = MetroSpec.sp(MetroSpec.FONT_EXTRA_LARGE_PX), // 32.sp
        lineHeight = (32f * MetroSpec.SEGOE_LINE_EM).sp,
        letterSpacing = (-0.5).sp,
        platformStyle = NoFontPadding
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = MetroSpec.sp(MetroSpec.FONT_LARGE_PX), // 24.sp
        lineHeight = (24f * MetroSpec.SEGOE_LINE_EM).sp,
        platformStyle = NoFontPadding
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = MetroSpec.sp(MetroSpec.FONT_MEDIUM_LARGE_PX), // 19.sp
        lineHeight = (19f * MetroSpec.SEGOE_LINE_EM).sp,
        platformStyle = NoFontPadding
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = MetroSpec.sp(MetroSpec.FONT_MEDIUM_LARGE_PX), // 19.sp
        lineHeight = (19f * MetroSpec.SEGOE_LINE_EM).sp,
        platformStyle = NoFontPadding
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium, // Segoe WP Semibold equivalent
        fontSize = MetroSpec.sp(MetroSpec.FONT_MEDIUM_PX), // 17.sp
        lineHeight = (17f * MetroSpec.SEGOE_LINE_EM).sp,
        platformStyle = NoFontPadding
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = MetroSpec.sp(MetroSpec.FONT_NORMAL_PX), // 15.sp
        lineHeight = (15f * MetroSpec.SEGOE_LINE_EM).sp,
        platformStyle = NoFontPadding
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        platformStyle = NoFontPadding
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp,
        platformStyle = NoFontPadding
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        platformStyle = NoFontPadding
    )
)

/**
 * Pure sharp 0.dp geometry across all standard Metro UI elements.
 */
val MetroShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

/**
 * Smooth rounded geometry for HarmonyOS style.
 */
val HarmonyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MetroTheme(
    accent: MetroAccent = MetroAccent.COBALT,
    themeMode: MetroThemeMode = MetroThemeMode.DARK,
    designStyle: DesignStyle = DesignStyle.METRO,
    content: @Composable () -> Unit
) {
    val isDark = themeMode == MetroThemeMode.DARK
    val isHarmony = designStyle == DesignStyle.HARMONY

    val metroColors = when {
        isHarmony && isDark -> {
            val hAccent = if (accent == MetroAccent.COBALT) HarmonySpec.BRAND_BLUE_DARK else accent.color
            MetroColors(
                isDark = true,
                background = HarmonySpec.DARK_BG,
                foreground = HarmonySpec.DARK_TEXT_PRIMARY,
                chrome = HarmonySpec.DARK_CARD,
                surface = HarmonySpec.DARK_CARD,
                surfaceElevated = HarmonySpec.DARK_ELEVATED,
                divider = HarmonySpec.DARK_DIVIDER,
                textPrimary = HarmonySpec.DARK_TEXT_PRIMARY,
                textSecondary = HarmonySpec.DARK_TEXT_SECONDARY,
                textMuted = HarmonySpec.DARK_TEXT_MUTED,
                pivotUnselected = HarmonySpec.DARK_TEXT_MUTED,
                accent = hAccent,
                accentDark = Color(
                    red = (hAccent.red * 0.78f).coerceIn(0f, 1f),
                    green = (hAccent.green * 0.78f).coerceIn(0f, 1f),
                    blue = (hAccent.blue * 0.78f).coerceIn(0f, 1f),
                    alpha = 1f
                ),
                onAccent = Color.White,
                callGreen = HarmonySpec.CALL_GREEN,
                endCallRed = HarmonySpec.END_CALL_RED,
                missedRed = HarmonySpec.END_CALL_RED,
                textBoxIdleBg = HarmonySpec.DARK_CARD,
                textBoxFocusBg = HarmonySpec.DARK_ELEVATED,
                textBoxInk = HarmonySpec.DARK_TEXT_PRIMARY
            )
        }
        isHarmony && !isDark -> {
            val hAccent = if (accent == MetroAccent.COBALT) HarmonySpec.BRAND_BLUE_LIGHT else accent.color
            MetroColors(
                isDark = false,
                background = HarmonySpec.LIGHT_BG,
                foreground = HarmonySpec.LIGHT_TEXT_PRIMARY,
                chrome = HarmonySpec.LIGHT_CARD,
                surface = HarmonySpec.LIGHT_CARD,
                surfaceElevated = HarmonySpec.LIGHT_ELEVATED,
                divider = HarmonySpec.LIGHT_DIVIDER,
                textPrimary = HarmonySpec.LIGHT_TEXT_PRIMARY,
                textSecondary = HarmonySpec.LIGHT_TEXT_SECONDARY,
                textMuted = HarmonySpec.LIGHT_TEXT_MUTED,
                pivotUnselected = HarmonySpec.LIGHT_TEXT_MUTED,
                accent = hAccent,
                accentDark = Color(
                    red = (hAccent.red * 0.80f).coerceIn(0f, 1f),
                    green = (hAccent.green * 0.80f).coerceIn(0f, 1f),
                    blue = (hAccent.blue * 0.80f).coerceIn(0f, 1f),
                    alpha = 1f
                ),
                onAccent = if (hAccent.luminance() > 0.72f) Color(0xFF182431) else Color.White,
                callGreen = HarmonySpec.CALL_GREEN,
                endCallRed = HarmonySpec.END_CALL_RED,
                missedRed = HarmonySpec.END_CALL_RED,
                textBoxIdleBg = HarmonySpec.LIGHT_CARD,
                textBoxFocusBg = HarmonySpec.LIGHT_CARD,
                textBoxInk = HarmonySpec.LIGHT_TEXT_PRIMARY
            )
        }
        isDark -> {
            MetroColors(
                isDark = true,
                background = MetroSpec.DARK_BG,
                foreground = MetroSpec.DARK_FG,
                chrome = MetroSpec.DARK_CHROME,
                surface = Color(0xFF1A1A1A),
                surfaceElevated = MetroSpec.DARK_SURFACE_ELEVATED,
                divider = MetroSpec.DARK_DIVIDER,
                textPrimary = MetroSpec.DARK_FG,
                textSecondary = MetroSpec.SUBTLE,
                textMuted = MetroSpec.DARK_DISABLED,
                pivotUnselected = MetroSpec.DARK_UNSELECTED_PIVOT,
                accent = accent.color,
                accentDark = accent.darkShade,
                onAccent = accent.onAccent,
                textBoxIdleBg = Color(0xFFBFBFBF),
                textBoxFocusBg = Color(0xFFFFFFFF),
                textBoxInk = Color(0xFF000000)
            )
        }
        else -> {
            MetroColors(
                isDark = false,
                background = MetroSpec.LIGHT_BG,
                foreground = MetroSpec.LIGHT_FG,
                chrome = MetroSpec.LIGHT_CHROME,
                surface = Color(0xFFEAEAEA),
                surfaceElevated = MetroSpec.LIGHT_SURFACE_ELEVATED,
                divider = MetroSpec.LIGHT_DIVIDER,
                textPrimary = MetroSpec.LIGHT_FG,
                textSecondary = Color(0xFF6E6E6E),
                textMuted = MetroSpec.LIGHT_DISABLED,
                pivotUnselected = MetroSpec.LIGHT_UNSELECTED_PIVOT,
                accent = accent.color,
                accentDark = accent.darkShade,
                onAccent = if (accent.color.luminance() > 0.72f) Color(0xFF1D1E21) else Color.White,
                textBoxIdleBg = Color(0xFFD9D9D9),
                textBoxFocusBg = Color(0xFFFFFFFF),
                textBoxInk = Color(0xDE000000)
            )
        }
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = metroColors.accent,
            onPrimary = metroColors.onAccent,
            secondary = metroColors.accent,
            onSecondary = metroColors.onAccent,
            background = metroColors.background,
            onBackground = metroColors.textPrimary,
            surface = metroColors.surface,
            onSurface = metroColors.textPrimary,
            surfaceVariant = metroColors.surfaceElevated,
            onSurfaceVariant = metroColors.textSecondary,
            error = metroColors.endCallRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = metroColors.accent,
            onPrimary = metroColors.onAccent,
            secondary = metroColors.accent,
            onSecondary = metroColors.onAccent,
            background = metroColors.background,
            onBackground = metroColors.textPrimary,
            surface = metroColors.surface,
            onSurface = metroColors.textPrimary,
            surfaceVariant = metroColors.surfaceElevated,
            onSurfaceVariant = metroColors.textSecondary,
            error = metroColors.endCallRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalMetroColors provides metroColors,
        LocalDesignStyle provides designStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MetroTypography,
            shapes = if (isHarmony) HarmonyShapes else MetroShapes,
            content = content
        )
    }
}
