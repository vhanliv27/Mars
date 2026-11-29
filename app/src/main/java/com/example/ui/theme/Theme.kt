package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

data class BentoColors(
    val isDark: Boolean,
    val amberCard: Color,
    val mintCard: Color,
    val aquaCard: Color,
    val lavenderCard: Color,
    val cyanCard: Color,
    val creamCard: Color,
    val roseCard: Color,
    val cardBorder: Color,
    val specularTop: Color,
    val shadowColor: Color,
    val positive: Color,
    val warning: Color,
    val negative: Color
)

private val LightBentoColors = BentoColors(
    isDark = false,
    amberCard = PastelAmberLight,
    mintCard = PastelMintLight,
    aquaCard = PastelAquaLight,
    lavenderCard = PastelLavenderLight,
    cyanCard = PastelCyanLight,
    creamCard = PastelCreamLight,
    roseCard = PastelRoseLight,
    cardBorder = BorderLight,
    specularTop = Color.White.copy(alpha = 0.9f),
    shadowColor = Color(0xFF141B34).copy(alpha = 0.08f),
    positive = EmeraldOk,
    warning = AmberGold,
    negative = CoralAccent
)

private val DarkBentoColors = BentoColors(
    isDark = true,
    amberCard = PastelAmberDark,
    mintCard = PastelMintDark,
    aquaCard = PastelAquaDark,
    lavenderCard = PastelLavenderDark,
    cyanCard = PastelCyanDark,
    creamCard = PastelCreamDark,
    roseCard = PastelRoseDark,
    cardBorder = BorderDark,
    specularTop = Color.White.copy(alpha = 0.14f),
    shadowColor = Color.Black.copy(alpha = 0.5f),
    positive = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    negative = Color(0xFFF87171)
)

val LocalBentoColors = staticCompositionLocalOf { LightBentoColors }

private val DarkColorScheme = darkColorScheme(
    primary = IndigoBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E2E68),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = VioletAccent,
    onSecondary = Color.White,
    tertiary = AmberGold,
    background = BgDark,
    onBackground = InkDark,
    surface = SurfaceDark,
    onSurface = InkDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = MutedDark,
    outline = BorderDark
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4EBFF),
    onPrimaryContainer = IndigoPrimary,
    secondary = VioletAccent,
    onSecondary = Color.White,
    tertiary = AmberGold,
    background = BgLight,
    onBackground = InkLight,
    surface = SurfaceLight,
    onSurface = InkLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = MutedLight,
    outline = BorderLight
)

@Composable
private fun animColor(target: Color): Color {
    val c by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 300),
        label = "theme_color"
    )
    return c
}

@Composable
fun MarsSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val targetScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val animatedScheme: ColorScheme = targetScheme.copy(
        primary = animColor(targetScheme.primary),
        primaryContainer = animColor(targetScheme.primaryContainer),
        onPrimaryContainer = animColor(targetScheme.onPrimaryContainer),
        background = animColor(targetScheme.background),
        onBackground = animColor(targetScheme.onBackground),
        surface = animColor(targetScheme.surface),
        onSurface = animColor(targetScheme.onSurface),
        surfaceVariant = animColor(targetScheme.surfaceVariant),
        onSurfaceVariant = animColor(targetScheme.onSurfaceVariant),
        outline = animColor(targetScheme.outline)
    )

    val targetBento = if (darkTheme) DarkBentoColors else LightBentoColors
    val animatedBento = targetBento.copy(
        amberCard = animColor(targetBento.amberCard),
        mintCard = animColor(targetBento.mintCard),
        aquaCard = animColor(targetBento.aquaCard),
        lavenderCard = animColor(targetBento.lavenderCard),
        cyanCard = animColor(targetBento.cyanCard),
        creamCard = animColor(targetBento.creamCard),
        roseCard = animColor(targetBento.roseCard),
        cardBorder = animColor(targetBento.cardBorder),
        specularTop = animColor(targetBento.specularTop),
        shadowColor = animColor(targetBento.shadowColor)
    )

    CompositionLocalProvider(LocalBentoColors provides animatedBento) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = AppTypography,
            content = content
        )
    }
}
