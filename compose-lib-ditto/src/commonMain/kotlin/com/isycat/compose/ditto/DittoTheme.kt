package com.isycat.compose.ditto

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The text styles, by what they are for. */
@Immutable
public class DittoType internal constructor(public val fonts: DittoFonts, private val touch: Boolean) {
    private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, family: FontFamily = fonts.sans) = TextStyle(
        fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    /** What a drag is changing, large over the view. */
    public val headsUp: TextStyle = style(28, 34, FontWeight.Medium)
    /** A settings page's sections. */
    public val headline: TextStyle = style(22, 28, FontWeight.SemiBold, fonts.sansWider)
    /** A dialog's title. */
    public val title: TextStyle = style(16, 22, FontWeight.SemiBold, fonts.sansWider)
    public val panelTitle: TextStyle = style(14, 20, FontWeight.SemiBold, fonts.sansWide)
    /** A section's name within a panel. */
    public val heading: TextStyle = style(12, 16, FontWeight.SemiBold)
    /** Values, rows and labels in panels. */
    public val body: TextStyle = if (touch) style(16, 24) else style(13, 18)
    /** Text to be read on a page. */
    public val page: TextStyle = style(14, 20)
    /** What stands on a button, a choice, a tab. */
    public val label: TextStyle = if (touch) style(14, 20, FontWeight.Medium) else style(13, 18, FontWeight.Medium)
    /** A tooltip, a shortcut, a search box in a bar. */
    public val small: TextStyle = style(12, 16)
    /** Details and hints: the smallest there is. */
    public val caption: TextStyle = style(11, 14)
    public val key: TextStyle = style(11, 14, family = fonts.mono)
    public val code: TextStyle = style(13, 20, family = fonts.code)
}

/** One size for each part, and one for narrow windows, as on a phone. A part takes no height from the app that uses it. */
public enum class DittoSizes(
    /** A button's height. */
    public val button: Dp,
    /** A field, a choice, an icon button. */
    public val control: Dp,
    /** A row of a tree. */
    public val row: Dp,
    /** A row of a menu. */
    public val menuRow: Dp,
    /** A piece of an item list. */
    public val item: Dp,
    /** An icon on its own. */
    public val icon: Dp,
    /** An icon in a row or beside a word. */
    public val smallIcon: Dp,
    /** The least a press may fall on. */
    public val press: Dp,
    /** Between the rows of a panel. */
    public val gap: Dp,
    /** A panel's padding at its sides. */
    public val padding: Dp,
    /** A field's padding at its sides. */
    public val fieldPadding: Dp,
    public val fieldRadius: Dp,
    public val buttonPadding: Dp,
    /** The column a row's name stands in. */
    public val label: Dp,
    /** How far each level of a tree stands in. */
    public val indent: Dp,
) {
    Desktop(32.dp, 28.dp, 28.dp, 32.dp, 36.dp, 18.dp, 16.dp, 28.dp, 6.dp, 12.dp, 8.dp, 8.dp, 14.dp, 96.dp, 16.dp),
    Touch(40.dp, 48.dp, 48.dp, 48.dp, 48.dp, 24.dp, 20.dp, 48.dp, 12.dp, 16.dp, 16.dp, 12.dp, 18.dp, 140.dp, 20.dp),
}

/** How long things take, in milliseconds. With reduced motion everything that moves does so at once. */
@Immutable
public class DittoMotion(public val reduced: Boolean) {
    public val fast: Int = if (reduced) 0 else 120
    public val standard: Int = if (reduced) 0 else 200
    public val slow: Int = if (reduced) 0 else 320

    public companion object {
        /** A press held this long opens what is under a tool, or lifts a row by touch. */
        public const val HOLD: Long = 280
        /** The pointer resting this long shows a tooltip... */
        public const val TIP: Long = 350
        /** ...and this long where another closed within the last [TIP_WARM_FOR]. */
        public const val TIP_WARM: Long = 50
        public const val TIP_WARM_FOR: Long = 600
    }
}

public enum class Scheme(public val colors: DittoColors) { Dark(DarkColors), Light(LightColors), Contrast(ContrastColors) }

/**
 * What a part lies on. The same fill reads as a grey slab on see-through glass and as nothing on the window, so
 * resting fills are fainter on glass, and never two tiers above it.
 */
public enum class Ground { Window, Card, Glass }

internal val LocalColors = staticCompositionLocalOf { DarkColors }
internal val LocalType = staticCompositionLocalOf { DittoType(carriedFonts() ?: DittoFonts.System, touch = false) }
internal val LocalSizes = staticCompositionLocalOf { DittoSizes.Desktop }
internal val LocalMotion = staticCompositionLocalOf { DittoMotion(reduced = false) }
internal val LocalWords = staticCompositionLocalOf { OwnWords }

/** The parts' own words, one object: another each time a theme is composed would compose all in it anew. */
private val OwnWords = DittoWords()
internal val LocalGround = compositionLocalOf { Ground.Window }
internal val LocalBlurDialogs = staticCompositionLocalOf { true }

/** The colour text and icons are drawn in where nothing says otherwise: a button, a chosen row and the like set it. */
public val LocalInk: ProvidableCompositionLocal<Color> = compositionLocalOf { Color.Unspecified }

/** The theme, read where a part is drawn. */
public object Ditto {
    public val colors: DittoColors @Composable @ReadOnlyComposable get() = LocalColors.current
    public val type: DittoType @Composable @ReadOnlyComposable get() = LocalType.current
    public val sizes: DittoSizes @Composable @ReadOnlyComposable get() = LocalSizes.current
    public val motion: DittoMotion @Composable @ReadOnlyComposable get() = LocalMotion.current
    /** The words the parts themselves say, which a program translates. */
    public val words: DittoWords @Composable @ReadOnlyComposable get() = LocalWords.current
    public val ground: Ground @Composable @ReadOnlyComposable get() = LocalGround.current
    public val touch: Boolean @Composable @ReadOnlyComposable get() = sizes == DittoSizes.Touch

    /** A resting button or a piece of a list, for the ground it lies on. */
    public val raised: Color
        @Composable @ReadOnlyComposable get() = colors.raised.let { if (ground == Ground.Glass && it.alpha < 1f) it.copy(alpha = it.alpha * GLASS_SHARE) else it }

    /** A resting tile, chip, key or badge: never two tiers above what it lies on. */
    public val tile: Color
        @Composable @ReadOnlyComposable get() = if (ground == Ground.Glass) colors.surfaceHigh else colors.surfaceHighest

    /** Text and icons here. */
    public val ink: Color
        @Composable @ReadOnlyComposable get() = LocalInk.current.takeIf { it != Color.Unspecified } ?: colors.onSurface

    /** Labels and resting icons here: quieter, unless what they lie on set a colour of its own. */
    public val quietInk: Color
        @Composable @ReadOnlyComposable get() = LocalInk.current.takeIf { it != Color.Unspecified } ?: colors.onSurfaceVariant

    /** 7% on glass where it is 12% on the window. */
    private const val GLASS_SHARE = 7f / 12f
}

/**
 * The look every ditto part is drawn in. A window's content goes inside one.
 *
 * [colors] are the [scheme]'s, but in a program that still has some of its own. [blurDialogs] is Preferences' "Blur
 * dialog backgrounds": off, dialogs take the panels' ground.
 *
 * [touch] gives every part its larger size, for a window under 600 wide, whatever points at it. A program asks once, as it
 * opens. At the smaller size a finger still has 48 to press: what is drawn does not grow for it.
 */
@Composable
public fun DittoTheme(
    scheme: Scheme = Scheme.Dark,
    touch: Boolean = false,
    fonts: DittoFonts = carriedFonts() ?: DittoFonts.System,
    reduceMotion: Boolean = false,
    blurDialogs: Boolean = true,
    words: DittoWords = OwnWords,
    colors: DittoColors = scheme.colors,
    content: @Composable () -> Unit,
) {
    val escapes = remember { Escapes() }
    // The outermost theme's: a press beside one of its own is a press elsewhere too.
    val around = LocalPresses.current
    val presses = around ?: remember { Presses() }
    val telling = remember(presses) { if (around == null) Modifier.tellsPresses(presses) else Modifier }
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalType provides remember(fonts, touch) { DittoType(fonts, touch) },
        LocalSizes provides if (touch) DittoSizes.Touch else DittoSizes.Desktop,
        LocalMotion provides remember(reduceMotion) { DittoMotion(reduceMotion) },
        LocalWords provides words,
        LocalGround provides Ground.Window,
        LocalInk provides Color.Unspecified,
        LocalBlurDialogs provides blurDialogs,
        LocalIndication provides StateLayer(colors),
        LocalTextSelectionColors provides TextSelectionColors(colors.primary, colors.primary.copy(alpha = 0.4f)),
        LocalEscapes provides escapes,
        LocalPresses provides presses,
        LocalCarries provides if (around == null) remember { Carries() } else LocalCarries.current,
        // Those of the theme round it, so what opens in one of its own finds the lines and shadows it had before.
        LocalLines provides (LocalLines.current ?: rememberLines()),
        LocalShadows provides (LocalShadows.current ?: remember { Shadows() }),
        LocalIconPictures provides (LocalIconPictures.current ?: remember { IconPictures() }),
        LocalPictures provides (LocalPictures.current ?: remember { Pictures() }),
    ) {
        Box(
            telling.onPreviewKeyEvent { it.type == KeyEventType.KeyDown && it.key == Key.Escape && escapes.escape() },
            propagateMinConstraints = true,
        ) { content() }
    }
}
