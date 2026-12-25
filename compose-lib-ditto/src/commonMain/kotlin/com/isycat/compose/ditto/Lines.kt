package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrain

/**
 * Single lines of text, each laid out once for all that show the same: a panel of numbers that change as time goes on
 * shows few that were not there a moment ago. The colour is given as they are drawn, except for a part with its own.
 */
internal class Lines(private val measurer: TextMeasurer, private val direction: LayoutDirection) {
    private data class Asked(val text: AnnotatedString, val style: TextStyle, val room: Int, val density: Float, val fonts: Float, val direction: LayoutDirection)

    private val made = LinkedHashMap<Asked, TextLayoutResult>()

    /** How many lines were laid out, which costs more than all else in a list of them: for tests to count. */
    internal var laidOut = 0
        private set

    /** How many were asked for, as each time a row of a list is drawn: for tests to count too. */
    internal var askedFor = 0
        private set

    /** [text] on one line, ended by an ellipsis where it is wider than [room]. */
    fun of(text: AnnotatedString, style: TextStyle, density: Density, room: Int = Constraints.Infinity, direction: LayoutDirection = this.direction): TextLayoutResult {
        askedFor++
        val asked = Asked(text, style, room, density.density, density.fontScale, direction)
        // Taken out and put back last, so the ones long unused are the first to go. A line keeps the density it was laid out
        // with, and [density] is often the part that draws, which holds its whole page: the line gets the numbers alone.
        val laid = made.remove(asked) ?: measurer.measure(
            text, style, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = room), layoutDirection = direction,
            density = Density(density.density, density.fontScale), skipCache = true,
        ).also { laidOut++ }
        made[asked] = laid
        if (made.size > MOST) made.remove(made.keys.first())
        return laid
    }

    /** [text] as wide as it is, or cut to [room]: asked for by itself first, so that another room is seldom another line. */
    fun within(room: Int, text: AnnotatedString, style: TextStyle, density: Density, direction: LayoutDirection = this.direction): TextLayoutResult =
        of(text, style, density, direction = direction).let { if (it.size.width <= room) it else of(text, style, density, room.coerceAtLeast(0), direction) }
}

private const val MOST = 1024

/** The lines a [DittoTheme] keeps, for the fonts it draws with. */
internal val LocalLines: ProvidableCompositionLocal<Lines?> = staticCompositionLocalOf { null }

@Composable
internal fun rememberLines(): Lines {
    val measurer = rememberTextMeasurer(0)
    val direction = LocalLayoutDirection.current
    return remember(measurer, direction) { Lines(measurer, direction) }
}

/**
 * [text] as [Text] shows it on one line, drawn from the theme's [Lines]: for rows that show other things at each letter
 * typed, most of which stood in another row a moment ago.
 */
@Composable
internal fun Line(text: AnnotatedString, modifier: Modifier = Modifier, style: TextStyle = Ditto.type.body, color: Color = Ditto.ink) {
    val lines = LocalLines.current ?: rememberLines()
    val signs = LocalSigns.current
    val drawn = remember(text, signs) { signs?.drawn(text) ?: text }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null, referentialEqualityPolicy()) }
    Layout(modifier.drawBehind { laid?.let { drawText(it, color) } }.semantics { this[SemanticsProperties.Text] = listOf(text) }) { _, room ->
        val line = lines.within(room.maxWidth, drawn, style, this, layoutDirection)
        laid = line
        room.constrain(line.size).let { layout(it.width, it.height) {} }
    }
}
