package com.farz.smartorganizer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// Official FARZ Brand Palette
val FarzPrimary = Color(0xFFCA2851)
val FarzSecondary = Color(0xFFFF6766)
val FarzAccent = Color(0xFFFFB173)
val FarzWarmSurface = Color(0xFFFFE3B3)

val PearlWhite = Color(0xFFFAF9F7)
val PearlCard = Color(0xFFFFFFFF)
val DeepCharcoal = Color(0xFF121316)
val CharcoalSurface = Color(0xFF1C1E23)

private val FarzLightColors = lightColorScheme(
    primary = FarzPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E1),
    onPrimaryContainer = Color(0xFF3E0014),
    secondary = FarzSecondary,
    onSecondary = Color.White,
    secondaryContainer = FarzWarmSurface,
    onSecondaryContainer = Color(0xFF3B1A00),
    tertiary = FarzAccent,
    onTertiary = Color(0xFF3E2200),
    background = PearlWhite,
    onBackground = Color(0xFF1C1B1F),
    surface = PearlCard,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF3EFEA),
    onSurfaceVariant = Color(0xFF544B4E),
    outline = Color(0xFFE2D9D6)
)

private val FarzDarkColors = darkColorScheme(
    primary = FarzSecondary,
    onPrimary = Color(0xFF470016),
    primaryContainer = Color(0xFF7D1633),
    onPrimaryContainer = Color(0xFFFFD9E1),
    secondary = FarzAccent,
    onSecondary = Color(0xFF3A1E00),
    secondaryContainer = Color(0xFF56320F),
    onSecondaryContainer = FarzWarmSurface,
    tertiary = FarzWarmSurface,
    background = DeepCharcoal,
    onBackground = Color(0xFFF1ECEB),
    surface = CharcoalSurface,
    onSurface = Color(0xFFF1ECEB),
    surfaceVariant = Color(0xFF262830),
    onSurfaceVariant = Color(0xFFC4B9BC),
    outline = Color(0xFF353842)
)

@Composable
fun FarzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isRtl: Boolean = true, // Arabic RTL by default
    content: @Composable () -> Unit
) {
    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = if (darkTheme) FarzDarkColors else FarzLightColors,
            typography = Typography(),
            content = content
        )
    }
}
