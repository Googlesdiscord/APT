package com.main.apt.ui

import android.content.Context
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.main.apt.R

data class AppPalette(
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val input: Color,
    val border: Color,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val onAccent: Color,
    val backdrop: List<Color>,
    val surfaceTones: List<Color>,
    val glass: Boolean = false,
    val monochrome: Boolean = false
)

enum class AppAppearance(val id: String) {
    DARK("dark"), LIGHT("light"), GLASS("glass"), MONO("mono");
    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: DARK
    }
}

data class AppThemeOption(
    val id: String,
    val name: String,
    val group: String,
    val accent: Color,
    val onAccent: Color,
    val darkBackground: Color,
    val darkSurface: Color,
    val darkElevated: Color,
    val darkInput: Color,
    val darkBorder: Color
)

private val DarkInk = Color(0xFF07101D)

val AppThemes = listOf(
    AppThemeOption("electric-cobalt", "Electric Cobalt", "BOLD & CLASSIC", Color(0xFF168BFF), DarkInk, Color(0xFF050B14), Color(0xFF0A1524), Color(0xFF102039), Color(0xFF091321), Color(0xFF17416A)),
    AppThemeOption("emerald-stealth", "Emerald Stealth", "BOLD & CLASSIC", Color(0xFF31D69A), DarkInk, Color(0xFF06110E), Color(0xFF0C1B16), Color(0xFF112820), Color(0xFF091610), Color(0xFF1C503C)),
    AppThemeOption("crimson-tactical", "Crimson Tactical", "BOLD & CLASSIC", Color(0xFFFF596E), DarkInk, Color(0xFF10080C), Color(0xFF1D1015), Color(0xFF2A171E), Color(0xFF160C11), Color(0xFF5A303A)),
    AppThemeOption("cyber-cyan", "Cyber Cyan", "BOLD & CLASSIC", Color(0xFF20D3E8), DarkInk, Color(0xFF061116), Color(0xFF0B1B21), Color(0xFF102832), Color(0xFF08171C), Color(0xFF19505D)),
    AppThemeOption("solar-amber", "Solar Amber", "BOLD & CLASSIC", Color(0xFFFFBF47), DarkInk, Color(0xFF120E07), Color(0xFF20190C), Color(0xFF2D2412), Color(0xFF171205), Color(0xFF60491F)),
    AppThemeOption("royal-violet", "Royal Violet", "BOLD & CLASSIC", Color(0xFFB28AFF), DarkInk, Color(0xFF0D0917), Color(0xFF181326), Color(0xFF231B36), Color(0xFF110D1E), Color(0xFF4B3471)),
    AppThemeOption("titanium-slate", "Titanium Slate", "BOLD & CLASSIC", Color(0xFFAAB9CC), DarkInk, Color(0xFF0B0F14), Color(0xFF161C24), Color(0xFF202833), Color(0xFF10151C), Color(0xFF3B4A5D)),
    AppThemeOption("rose-quartz", "Rose Quartz", "VIBRANT & ELEGANT", Color(0xFFFF9FC2), DarkInk, Color(0xFF130910), Color(0xFF20111A), Color(0xFF2A1722), Color(0xFF180C14), Color(0xFF5B3448)),
    AppThemeOption("orchid-lavender", "Orchid Lavender", "VIBRANT & ELEGANT", Color(0xFFD09AFF), DarkInk, Color(0xFF0F0A17), Color(0xFF1B1427), Color(0xFF271B38), Color(0xFF130D1D), Color(0xFF513871)),
    AppThemeOption("coral-blush", "Coral Blush", "VIBRANT & ELEGANT", Color(0xFFFF9688), DarkInk, Color(0xFF130A09), Color(0xFF211210), Color(0xFF2D1A17), Color(0xFF180D0C), Color(0xFF5D3932))
)

object AppThemePreferences {
    const val FILE_NAME = "better-lock.preferences"
    const val THEME_KEY = "theme"
    const val APPEARANCE_KEY = "appearance"
    const val DEFAULT_THEME = "electric-cobalt"

    fun themeId(context: Context): String = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        .getString(THEME_KEY, DEFAULT_THEME)
        ?.takeIf { candidate -> AppThemes.any { it.id == candidate } }
        ?: DEFAULT_THEME

    fun appearance(context: Context): AppAppearance = AppAppearance.fromId(
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE).getString(APPEARANCE_KEY, "dark")
    )

    fun isLightMode(context: Context): Boolean = appearance(context) == AppAppearance.LIGHT

    fun theme(context: Context): AppThemeOption = AppThemes.firstOrNull { it.id == themeId(context) } ?: AppThemes.first()
}

private val LocalAppPalette = staticCompositionLocalOf {
    resolveAppPalette(AppThemes.first(), lightMode = false)
}

val appPalette: AppPalette @Composable get() = LocalAppPalette.current

fun resolveAppPalette(option: AppThemeOption, lightMode: Boolean): AppPalette = if (lightMode) {
    AppPalette(
        background = Color(0xFFF5F7FA),
        surface = Color(0xFFFFFFFF),
        elevated = Color(0xFFFBFCFE),
        input = Color(0xFFEDF1F6),
        border = option.accent.copy(alpha = 0.30f),
        primary = Color(0xFF111B2B),
        secondary = lerp(Color(0xFF46566D), option.accent, .18f),
        accent = option.accent,
        onAccent = option.onAccent,
        backdrop = listOf(Color(0xFFF5F7FA), Color(0xFFEAF0F8), Color(0xFFF8F4FA)),
        surfaceTones = listOf(Color.White, Color(0xFFF4F7FC), Color.White)
    )
} else {
    AppPalette(
        background = option.darkBackground,
        surface = option.darkSurface,
        elevated = option.darkElevated,
        input = option.darkInput,
        border = option.darkBorder,
        primary = Color(0xFFF7F9FC),
        secondary = lerp(Color(0xFFAFBAC9), option.accent, .22f),
        accent = option.accent,
        onAccent = option.onAccent,
        backdrop = listOf(option.darkBackground, option.darkSurface, option.darkBackground, option.darkElevated),
        surfaceTones = listOf(option.darkSurface, option.darkElevated, option.darkSurface)
    )
}

fun resolveAppPalette(option: AppThemeOption, appearance: AppAppearance): AppPalette = when (appearance) {
    AppAppearance.DARK -> resolveAppPalette(option, false)
    AppAppearance.LIGHT -> resolveAppPalette(option, true)
    AppAppearance.GLASS -> {
        AppPalette(
            background = Color(0xFF040B0E),
            surface = Color.White.copy(alpha = .08f),
            elevated = Color.White.copy(alpha = .22f),
            input = Color.White.copy(alpha = .10f),
            border = Color.White.copy(alpha = .24f),
            primary = Color(0xFFF0FBFF),
            secondary = lerp(Color(0xFFC3E8F0), option.accent, .20f),
            accent = option.accent,
            onAccent = option.onAccent,
            backdrop = listOf(Color(0xFF040B0E), Color(0xFF06141A), Color(0xFF071820), Color(0xFF040B0E)),
            surfaceTones = listOf(Color.White.copy(alpha = .16f), option.accent.copy(alpha = .06f), Color.White.copy(alpha = .08f)),
            glass = true
        )
    }
    AppAppearance.MONO -> AppPalette(
        background = Color(0xFF090909), surface = Color(0xFF171717), elevated = Color(0xFF242424),
        input = Color(0xFF101010), border = Color(0xFF555555), primary = Color(0xFFF8F8F8),
        secondary = Color(0xFFB8B8B8), accent = Color(0xFFE8E8E8), onAccent = Color(0xFF111111),
        backdrop = listOf(Color(0xFF050505), Color(0xFF191919), Color(0xFF090909), Color(0xFF242424)),
        surfaceTones = listOf(Color(0xFF161616), Color(0xFF252525), Color(0xFF111111)), monochrome = true
    )
}

@OptIn(ExperimentalTextApi::class)
private val AppFontFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        Font(R.font.dm_sans_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.dm_sans_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.dm_sans_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.dm_sans_variable, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.dm_sans_variable, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
    )
} else FontFamily.SansSerif

private val BaseTypography = Typography()
private val AppTypography = Typography(
    displayLarge = BaseTypography.displayLarge.withAppFont(),
    displayMedium = BaseTypography.displayMedium.withAppFont(),
    displaySmall = BaseTypography.displaySmall.withAppFont(),
    headlineLarge = BaseTypography.headlineLarge.withAppFont(),
    headlineMedium = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = (-0.35).sp),
    titleLarge = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleMedium = BaseTypography.titleMedium.withAppFont(),
    titleSmall = BaseTypography.titleSmall.withAppFont(),
    bodyLarge = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = BaseTypography.bodySmall.withAppFont(),
    labelLarge = BaseTypography.labelLarge.withAppFont(),
    labelMedium = BaseTypography.labelMedium.withAppFont(),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
)

private fun TextStyle.withAppFont(): TextStyle = copy(fontFamily = AppFontFamily)

@Composable
fun BetterLockTheme(themeId: String, appearance: AppAppearance, content: @Composable () -> Unit) {
    val option = AppThemes.firstOrNull { it.id == themeId } ?: AppThemes.first()
    val palette = resolveAppPalette(option, appearance)
    val scheme = if (appearance == AppAppearance.LIGHT) lightColorScheme(
        primary = palette.accent, onPrimary = palette.onAccent, background = palette.background,
        onBackground = palette.primary, surface = palette.surface, onSurface = palette.primary,
        surfaceVariant = palette.elevated, onSurfaceVariant = palette.secondary, outline = palette.border
    ) else darkColorScheme(
        primary = palette.accent, onPrimary = palette.onAccent, background = palette.background,
        onBackground = palette.primary, surface = palette.surface, onSurface = palette.primary,
        surfaceVariant = palette.elevated, onSurfaceVariant = palette.secondary, outline = palette.border
    )
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
