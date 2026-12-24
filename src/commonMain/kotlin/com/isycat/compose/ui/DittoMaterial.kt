package com.isycat.compose.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoColors
import com.isycat.compose.theme.DittoType

/**
 * Gives Material's own components the colours, type and corners of the DittoTheme around it, so that what an app still has of
 * Material looks right while the ditto parts take its place. Ditto's parts within look as they do outside it.
 */
@Composable
fun DittoMaterial(content: @Composable () -> Unit) {
    val colors = Ditto.colors
    val type = Ditto.type
    val indication = LocalIndication.current
    MaterialTheme(remember(colors) { materialColors(colors) }, SHAPES, remember(type) { materialType(type) }) {
        // Material puts its ripple here, which ditto's parts would then have too.
        CompositionLocalProvider(LocalIndication provides indication, content = content)
    }
}

internal fun materialColors(of: DittoColors): ColorScheme = (if (of.surface.luminance() < 0.5f) darkColorScheme() else lightColorScheme()).copy(
    primary = of.primary,
    onPrimary = of.onPrimary,
    primaryContainer = of.primaryContainer,
    onPrimaryContainer = of.onPrimaryContainer,
    secondary = of.primary,
    onSecondary = of.onPrimary,
    secondaryContainer = of.secondaryContainer,
    onSecondaryContainer = of.onSecondaryContainer,
    tertiary = of.tertiary,
    onTertiary = of.surface,
    tertiaryContainer = of.tertiaryContainer,
    onTertiaryContainer = of.onTertiaryContainer,
    background = of.surface,
    onBackground = of.onSurface,
    surface = of.surface,
    onSurface = of.onSurface,
    surfaceVariant = of.surfaceHighest,
    onSurfaceVariant = of.onSurfaceVariant,
    surfaceTint = of.primary,
    surfaceDim = of.surface,
    surfaceBright = of.surfaceBright,
    surfaceContainerLowest = of.surfaceLowest,
    surfaceContainerLow = of.surfaceLow,
    surfaceContainer = of.surfaceContainer,
    surfaceContainerHigh = of.surfaceHigh,
    surfaceContainerHighest = of.surfaceHighest,
    inverseSurface = of.inverseSurface,
    inverseOnSurface = of.inverseOnSurface,
    error = of.error,
    onError = of.surface,
    errorContainer = of.errorContainer,
    onErrorContainer = of.onErrorContainer,
    outline = of.outline,
    outlineVariant = of.outlineVariant,
    scrim = of.scrim,
)

internal fun materialType(of: DittoType): Typography = Typography().copy(
    headlineLarge = of.headsUp, headlineMedium = of.headsUp, headlineSmall = of.headline,
    titleLarge = of.headline, titleMedium = of.title, titleSmall = of.panelTitle,
    bodyLarge = of.page, bodyMedium = of.body, bodySmall = of.small,
    labelLarge = of.label, labelMedium = of.small, labelSmall = of.caption,
)

private val SHAPES = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(18.dp),
)
