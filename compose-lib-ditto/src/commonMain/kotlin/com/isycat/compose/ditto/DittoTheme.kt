package com.isycat.compose.ditto

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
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
    /** A value in a field, and what stands on a button or a choice, at the standard size. */
    internal val largeBody: TextStyle = style(14, 20)
    internal val largeLabel: TextStyle = style(14, 20, FontWeight.Medium)
    /** A tooltip, a shortcut, a search box in a bar. */
    public val small: TextStyle = style(12, 16)
    /** Details and hints: the smallest there is. */
    public val caption: TextStyle = style(11, 14)
    public val key: TextStyle = style(11, 14, family = fonts.mono)
    public val code: TextStyle = style(13, 20, family = fonts.code)
}

/**
 * The three sizes a part has. The place decides which, and a part takes no height from the app that uses it: [Standard] for
 * what a dialog holds of its own, [Compact] in panels, title bars, menus and rows of settings, in a dialog too, and
 * [Touch] everywhere in a narrow window, as on a phone. What stands on no such place is
 * [Compact]; a page has its own parts at the standard size inside [DittoPage].
 */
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
    /** The size this has as [Compact]. */
    Desktop(32.dp, 32.dp, 32.dp, 32.dp, 36.dp, 18.dp, 16.dp, 28.dp, 6.dp, 12.dp, 8.dp, 8.dp, 14.dp, 96.dp, 22.dp),
    Touch(40.dp, 48.dp, 48.dp, 48.dp, 48.dp, 24.dp, 20.dp, 48.dp, 12.dp, 16.dp, 16.dp, 12.dp, 18.dp, 140.dp, 28.dp),
    /** Rows of trees, lists and menus are as in [Compact]. */
    Standard(40.dp, 40.dp, 32.dp, 32.dp, 36.dp, 20.dp, 16.dp, 40.dp, 8.dp, 12.dp, 12.dp, 8.dp, 18.dp, 96.dp, 22.dp),
    ;

    public companion object {
        /** For dense places: rows of settings, title bars, floating panes. */
        public val Compact: DittoSizes get() = Desktop
    }
}

/**
 * [content] with its parts at the [size] its place has: in a narrow window they keep the touch one. The library's dialogs,
 * rows and popups do so by themselves; for a dialog that is a window of a program's own, [DittoSizes.Standard].
 */
@Composable
public fun DittoSized(size: DittoSizes, content: @Composable () -> Unit) {
    val now = LocalSizes.current
    if (now == DittoSizes.Touch || now == size && !LocalPage.current) content() else CompositionLocalProvider(LocalSizes provides size, LocalPage provides false, content = content)
}

/**
 * [content] as what a page holds of its own, as the filters above its list: at [DittoSizes.Standard], as in a dialog, but its
 * [Chip]s are 32 high, 8 apart, where a dialog's are 40. In a narrow window it keeps the touch size. A dialog, a menu, a panel's
 * rows or a [DittoSized] within it are none of the page.
 */
@Composable
public fun DittoPage(content: @Composable () -> Unit) {
    if (Ditto.touch) content() else CompositionLocalProvider(LocalSizes provides DittoSizes.Standard, LocalPage provides true, content = content)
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

/** Whether what is at the standard size stands on a page ([DittoPage]), not in a dialog. */
internal val LocalPage = staticCompositionLocalOf { false }
internal val LocalMotion = staticCompositionLocalOf { DittoMotion(reduced = false) }
internal val LocalWords = staticCompositionLocalOf { OwnWords }

/** The parts' own words, one object: another each time a theme is composed would compose all in it anew. */
private val OwnWords = DittoWords()
internal val LocalGround = compositionLocalOf { Ground.Window }

/** Whether this is the head or foot of a dialog with a list at its left: what rests there is a step lighter, as its ground is. */
internal val LocalLifted = compositionLocalOf { false }
internal val LocalBlurDialogs = staticCompositionLocalOf { true }

/** Whether this lies on a dialog that blurs what is behind it, whose ground is see-through though the panels' may be solid. */
internal val LocalOnBlur = compositionLocalOf { false }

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
        @Composable @ReadOnlyComposable get() = if (LocalLifted.current) lifted else colors.raised.let { if (ground == Ground.Glass && it.alpha < 1f && (colors.glass.alpha < 1f || LocalOnBlur.current)) it.copy(alpha = it.alpha * GLASS_SHARE) else it }

    /** A resting tile, chip, key or badge: never two tiers above what it lies on. */
    public val tile: Color
        @Composable @ReadOnlyComposable get() = if (ground == Ground.Glass) colors.surfaceHigh else colors.surfaceHighest

    /** [raised] on the head and foot of a dialog with a list, whose ground is a step lighter. */
    private val lifted: Color
        @Composable @ReadOnlyComposable get() = colors.raised.let { if (it.alpha < 1f) it.copy(alpha = it.alpha * 1.5f) else colors.surfaceBright }

    /** One of a row of choices that isn't the one chosen. */
    internal val unchosen: Color
        @Composable @ReadOnlyComposable get() = if (LocalLifted.current) colors.surfaceBright else colors.surfaceHigh

    /** Text and icons here. */
    public val ink: Color
        @Composable @ReadOnlyComposable get() = LocalInk.current.takeIf { it != Color.Unspecified } ?: colors.onSurface

    /** Labels and resting icons here: quieter, unless what they lie on set a colour of its own. */
    public val quietInk: Color
        @Composable @ReadOnlyComposable get() = LocalInk.current.takeIf { it != Color.Unspecified } ?: colors.onSurfaceVariant

    /** A value in a field. */
    internal val fieldText: TextStyle @Composable @ReadOnlyComposable get() = if (sizes == DittoSizes.Standard) type.largeBody else type.body

    /** What stands on a button or a choice. */
    internal val controlLabel: TextStyle @Composable @ReadOnlyComposable get() = if (sizes == DittoSizes.Standard) type.largeLabel else type.label

    /** An icon beside a word in a control. */
    internal val controlIcon: Dp @Composable @ReadOnlyComposable get() = if (sizes == DittoSizes.Standard) 18.dp else sizes.smallIcon

    /** The small icon before a value in a field, or the arrow after it. */
    internal val fieldIcon: Dp @Composable @ReadOnlyComposable get() = if (touch) 20.dp else if (sizes == DittoSizes.Standard) 18.dp else 14.dp

    /** 7% on see-through glass where it is 12% on the window, or on glass that is solid. */
    private const val GLASS_SHARE = 7f / 12f
}

/**
 * The look every ditto part is drawn in. A window's content goes inside one.
 *
 * [colors] are the [scheme]'s, but in a program that still has some of its own. [blurDialogs] is Preferences' "Blur
 * dialog backgrounds": off, dialogs take the panels' ground. [seeThroughPanels] is its "See-through panels": off, that
 * ground is solid, as it always is in [Scheme.Contrast]; a dialog that blurs what is behind it stays as it is.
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
    seeThroughPanels: Boolean = true,
    content: @Composable () -> Unit,
) {
    val drawn = if (seeThroughPanels || colors.glass.alpha == 1f) colors else remember(colors) { colors.copy(glass = colors.glass.copy(alpha = 1f)) }
    val escapes = remember { Escapes() }
    // The outermost theme's: a press beside one of its own is a press elsewhere too.
    val around = LocalPresses.current
    val presses = around ?: remember { Presses() }
    val cuts = remember { CutTexts() }
    val place = remember { KeysPlace() }
    val telling = remember(presses) { if (around == null) Modifier.tellsPresses(presses) else Modifier }
    val past = LocalOverscrollFactory.current
    CompositionLocalProvider(
        LocalOverscrollFactory provides remember(past) { past as? MiddleScrollEverywhere ?: MiddleScrollEverywhere(past) },
        LocalColors provides drawn,
        LocalType provides remember(fonts, touch) { DittoType(fonts, touch) },
        LocalSizes provides if (touch) DittoSizes.Touch else DittoSizes.Desktop,
        LocalPage provides false,
        LocalMotion provides remember(reduceMotion) { DittoMotion(reduceMotion) },
        LocalWords provides words,
        LocalGround provides Ground.Window,
        LocalOnBlur provides false,
        LocalInk provides Color.Unspecified,
        LocalLifted provides false,
        LocalBlurDialogs provides blurDialogs,
        LocalIndication provides StateLayer(drawn),
        LocalTextSelectionColors provides TextSelectionColors(colors.primary, colors.primary.copy(alpha = 0.4f)),
        LocalEscapes provides escapes,
        LocalPresses provides presses,
        LocalCutTexts provides cuts,
        LocalKeysPlace provides place,
        LocalQuestions provides (LocalQuestions.current ?: remember { Questions() }),
        LocalDialogsOver provides if (around == null) remember { DialogsOver() } else LocalDialogsOver.current,
        LocalOpeners provides if (around == null) remember { Openers() } else LocalOpeners.current,
        LocalCarries provides if (around == null) remember { Carries() } else LocalCarries.current,
        // Those of the theme round it, so what opens in one of its own finds the lines and shadows it had before.
        LocalLines provides (LocalLines.current ?: rememberLines()),
        LocalShadows provides (LocalShadows.current ?: remember { Shadows() }),
        LocalIconPictures provides (LocalIconPictures.current ?: remember { IconPictures() }),
        LocalPictures provides (LocalPictures.current ?: remember { Pictures() }),
    ) {
        val keys = remember { FocusRequester() }
        val focus = LocalFocusManager.current
        // Whether the keyboard is in the theme, and whether it is only here, for the time of a drag.
        val has = remember { booleanArrayOf(false, false) }
        SideEffect {
            escapes.listens = { drags -> if (drags) { if (!has[0]) keys.requestFocus() } else if (has[1]) focus.clearFocus() }
        }
        Box(
            telling.onPreviewKeyEvent { it.type == KeyEventType.KeyDown && it.key == Key.Escape && escapes.escape() }
                .onFocusChanged { has[0] = it.hasFocus; has[1] = it.isFocused; place.free = !it.hasFocus }.focusRequester(keys).focusProperties { canFocus = escapes.any || has[1] }.focusTarget(),
            propagateMinConstraints = true,
        ) {
            content()
            CutTextTip(cuts)
        }
        val back = place.back
        if (back != null) LaunchedEffect(back) {
            if (!has[0]) back.take()
            place.back = null
        }
    }
}

@Deprecated("Kept for programs built against 1.0.61", level = DeprecationLevel.HIDDEN)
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
): Unit = DittoTheme(scheme, touch, fonts, reduceMotion, blurDialogs, words, colors, true, content)
