package com.farz.smartorganizer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// FARZ Unified Design System Tokens — Extracted directly from Web Master (VaultLens)
// ---------------------------------------------------------------------------

// Primary Brand Blues (Tailwind Blue palette used across Web master)
val FarzBlue50 = Color(0xFFEFF6FF)
val FarzBlue100 = Color(0xFFDBEAFE)
val FarzBlue200 = Color(0xFFBFDBFE)
val FarzBlue400 = Color(0xFF60A5FA)
val FarzBlue600 = Color(0xFF2563EB)
val FarzBlue700 = Color(0xFF1D4ED8)
val FarzBlue800 = Color(0xFF1E40AF)
val FarzBlue900 = Color(0xFF1E3A8A)
val FarzBlue950 = Color(0xFF172554)

// Neutral Canvas & Slate Scale (Tailwind Slate + Web exact hex canvas colors)
val FarzBgLight = Color(0xFFF6F7F9)
val FarzBgDark = Color(0xFF0B0F17)
val FarzChromeDark = Color(0xFF0F141F)
val FarzWhite = Color(0xFFFFFFFF)
val FarzSlate50 = Color(0xFFF8FAFC)
val FarzSlate100 = Color(0xFFF1F5F9)
val FarzSlate200 = Color(0xFFE2E8F0)
val FarzSlate300 = Color(0xFFCBD5E1)
val FarzSlate400 = Color(0xFF94A3B8)
val FarzSlate500 = Color(0xFF64748B)
val FarzSlate600 = Color(0xFF475569)
val FarzSlate700 = Color(0xFF334155)
val FarzSlate800 = Color(0xFF1E293B)
val FarzSlate900 = Color(0xFF0F172A)

// Semantic Accents (Emerald / Red / Amber)
val FarzEmerald50 = Color(0xFFECFDF5)
val FarzEmerald200 = Color(0xFFA7F3D0)
val FarzEmerald400 = Color(0xFF34D399)
val FarzEmerald600 = Color(0xFF059669)
val FarzEmerald700 = Color(0xFF047857)
val FarzEmerald900 = Color(0xFF064E3B)
val FarzEmerald950 = Color(0xFF022C22)

val FarzRed50 = Color(0xFFFEF2F2)
val FarzRed200 = Color(0xFFFECACA)
val FarzRed400 = Color(0xFFF87171)
val FarzRed600 = Color(0xFFDC2626)
val FarzRed700 = Color(0xFFB91C1C)
val FarzRed900 = Color(0xFF7F1D1D)
val FarzRed950 = Color(0xFF450A0A)

val FarzAmber50 = Color(0xFFFFFBEB)
val FarzAmber200 = Color(0xFFFDE68A)
val FarzAmber400 = Color(0xFFFBBF24)
val FarzAmber600 = Color(0xFFD97706)
val FarzAmber700 = Color(0xFFB45309)
val FarzAmber900 = Color(0xFF78350F)
val FarzAmber950 = Color(0xFF451A03)

// Shared Spacing & Radii Tokens (Web exact equivalents)
object FarzTokens {
    val CardRadius = 16.dp        // rounded-2xl
    val TileRadius = 12.dp        // rounded-xl
    val ControlRadius = 8.dp      // rounded-lg
    val SheetTopRadius = 24.dp    // rounded-t-3xl
    val TopBarHeight = 52.dp      // h-[52px]
    val BottomBarHeight = 56.dp   // h-14
    val ControlMinHeight = 40.dp  // min-h-[40px]
    val ScreenPadding = 16.dp     // px-4
    val ScreenPaddingWide = 24.dp // px-6 / px-8 on tablet & desktop
    val CardPadding = 16.dp       // p-4
    val CardPaddingLg = 20.dp     // p-5
    val SectionGap = 16.dp        // space-y-4 / space-y-5
    val SidebarWidth = 256.dp     // lg:w-64
    val MaxContentWidth = 1152.dp // max-w-6xl
    val WideBreakpoint = 840.dp   // responsive sidebar breakpoint
}

@Immutable
data class FarzSemanticColors(
    val isDark: Boolean,
    val background: Color,
    val chromeBackground: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val inputBorder: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val accentFill: Color,
    val accentSoftBg: Color,
    val accentSoftBorder: Color,
    val successText: Color,
    val successBg: Color,
    val successBorder: Color,
    val successBar: Color,
    val dangerText: Color,
    val dangerFill: Color,
    val dangerBg: Color,
    val dangerBorder: Color,
    val warningText: Color,
    val warningBg: Color,
    val warningBorder: Color
)

private val LightSemanticColors = FarzSemanticColors(
    isDark = false,
    background = FarzBgLight,
    chromeBackground = FarzWhite.copy(alpha = 0.96f),
    surface = FarzWhite,
    surfaceSubtle = FarzSlate50,
    border = FarzSlate200,
    inputBorder = FarzSlate200,
    divider = FarzSlate100,
    textPrimary = FarzSlate900,
    textSecondary = FarzSlate600,
    textMuted = FarzSlate500,
    textSubtle = FarzSlate400,
    accent = FarzBlue700,
    accentFill = FarzBlue700,
    accentSoftBg = FarzBlue50,
    accentSoftBorder = FarzBlue200,
    successText = FarzEmerald700,
    successBg = FarzEmerald50,
    successBorder = FarzEmerald200,
    successBar = FarzEmerald600,
    dangerText = FarzRed600,
    dangerFill = FarzRed600,
    dangerBg = FarzRed50,
    dangerBorder = FarzRed200,
    warningText = FarzAmber700,
    warningBg = FarzAmber50,
    warningBorder = FarzAmber200
)

private val DarkSemanticColors = FarzSemanticColors(
    isDark = true,
    background = FarzBgDark,
    chromeBackground = FarzChromeDark.copy(alpha = 0.96f),
    surface = FarzSlate900,
    surfaceSubtle = FarzSlate800.copy(alpha = 0.65f),
    border = FarzSlate800,
    inputBorder = FarzSlate700,
    divider = FarzSlate800,
    textPrimary = FarzSlate50,
    textSecondary = FarzSlate300,
    textMuted = FarzSlate400,
    textSubtle = FarzSlate500,
    accent = FarzBlue400,
    accentFill = FarzBlue600,
    accentSoftBg = FarzBlue950.copy(alpha = 0.65f),
    accentSoftBorder = FarzBlue900,
    successText = FarzEmerald400,
    successBg = FarzEmerald950.copy(alpha = 0.60f),
    successBorder = FarzEmerald900,
    successBar = FarzEmerald400,
    dangerText = FarzRed400,
    dangerFill = FarzRed600,
    dangerBg = FarzRed950.copy(alpha = 0.50f),
    dangerBorder = FarzRed900,
    warningText = FarzAmber400,
    warningBg = FarzAmber950.copy(alpha = 0.50f),
    warningBorder = FarzAmber900
)

val LocalFarzColors = staticCompositionLocalOf { LightSemanticColors }

val FarzLightColorScheme = lightColorScheme(
    primary = FarzBlue700,
    onPrimary = FarzWhite,
    primaryContainer = FarzBlue50,
    onPrimaryContainer = FarzBlue700,
    secondary = FarzSlate700,
    onSecondary = FarzWhite,
    secondaryContainer = FarzSlate100,
    onSecondaryContainer = FarzSlate900,
    tertiary = FarzAmber700,
    onTertiary = FarzWhite,
    tertiaryContainer = FarzAmber50,
    onTertiaryContainer = FarzAmber700,
    background = FarzBgLight,
    onBackground = FarzSlate900,
    surface = FarzWhite,
    onSurface = FarzSlate900,
    surfaceVariant = FarzSlate100,
    onSurfaceVariant = FarzSlate600,
    outline = FarzSlate200,
    outlineVariant = FarzSlate100,
    error = FarzRed600,
    onError = FarzWhite,
    errorContainer = FarzRed50,
    onErrorContainer = FarzRed700
)

val FarzDarkColorScheme = darkColorScheme(
    primary = FarzBlue400,
    onPrimary = FarzBlue950,
    primaryContainer = FarzBlue950,
    onPrimaryContainer = FarzBlue400,
    secondary = FarzSlate300,
    onSecondary = FarzSlate900,
    secondaryContainer = FarzSlate800,
    onSecondaryContainer = FarzSlate100,
    tertiary = FarzAmber400,
    onTertiary = FarzAmber950,
    tertiaryContainer = FarzAmber950,
    onTertiaryContainer = FarzAmber400,
    background = FarzBgDark,
    onBackground = FarzSlate50,
    surface = FarzSlate900,
    onSurface = FarzSlate50,
    surfaceVariant = FarzSlate800,
    onSurfaceVariant = FarzSlate400,
    outline = FarzSlate700,
    outlineVariant = FarzSlate800,
    error = FarzRed400,
    onError = FarzRed950,
    errorContainer = FarzRed950,
    onErrorContainer = FarzRed400
)

// Tabular numeric text style matching Web `font-mono tabular-nums`
val FarzMonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

val FarzTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val FarzShapes = Shapes(
    small = RoundedCornerShape(FarzTokens.ControlRadius),
    medium = RoundedCornerShape(FarzTokens.TileRadius),
    large = RoundedCornerShape(FarzTokens.CardRadius),
    extraLarge = RoundedCornerShape(FarzTokens.SheetTopRadius)
)

object FarzTheme {
    val colors: FarzSemanticColors
        @Composable get() = LocalFarzColors.current
}

@Composable
fun FarzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalFarzColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) FarzDarkColorScheme else FarzLightColorScheme,
            typography = FarzTypography,
            shapes = FarzShapes,
            content = content
        )
    }
}
