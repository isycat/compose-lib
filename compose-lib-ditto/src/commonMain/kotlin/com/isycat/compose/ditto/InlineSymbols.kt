package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * A part of a field's text that shows as a [picture] until the caret is in it, as `[fire]` in a card's rules. A press on it
 * chooses its [name] to be typed over, and Backspace behind it takes all of it. It stands as high as the text, and as wide
 * as its picture is for that.
 */
public class InlineSymbol(
    /** The letters it stands for. */
    public val range: IntRange,
    public val picture: Painter,
    /** Drawn in the text's colour, and not in its own. */
    public val tinted: Boolean = false,
    /** Which of its letters a press chooses, as those between its brackets. */
    public val name: IntRange = range,
) {
    internal val aspect: Float get() = picture.intrinsicSize.let { if (it.isSpecified && it.width > 0 && it.height > 0 && it.width.isFinite() && it.height.isFinite()) it.width / it.height else 1f }

    /** Whether the caret or the other end of what is [chosen] stands in it, or just its name is chosen. */
    internal fun holds(chosen: TextRange): Boolean {
        val within = range.first + 1..range.last
        return chosen.start in within || chosen.end in within || !chosen.collapsed && chosen.min == name.first && chosen.max == name.last + 1
    }
}

/** An [offer] for what is typed at the caret: taken, its [text] stands in place of the letters at [replaces]. Where that ends in a space and one follows already, there is one. */
public class CaretOffer(public val offer: Suggestion, public val replaces: IntRange, public val text: String = offer.text)

/**
 * Puts text in where the caret of a [Field] or [TextArea] is, or was last, as a button in it does that offers symbols. Given
 * [picks], the field offers them itself: a small popup at the field, behind the smiley at its end.
 */
@Stable
public class FieldCaret(public val picks: SymbolPicks?) {
    public constructor() : this(null)

    internal val popup: PicksPopup? = picks?.let { PicksPopup(it, this) }
    internal var typing: Typing? = null

    /** Types [text] in place of what is chosen, and has the keyboard in the field. [apart] puts a space between it and a word beside it. */
    public fun insert(text: String, apart: Boolean = false) {
        typing?.insert(text, apart)
    }
}

/**
 * [text] as it is drawn: each of its symbols but one that is typed in is a blank as wide as its picture, and as many letters
 * without any width as it has more, so that a place in what is drawn is the same place in the text. What [draw] makes of
 * the text has to be as long as the text, else there are no symbols.
 */
internal class SymbolsDrawn(val text: String, found: List<InlineSymbol>, chosen: TextRange?, draw: VisualTransformation, private val lit: Color) : VisualTransformation {
    private val under = draw.filter(AnnotatedString(text))
    private val symbols = if (under.text.length != text.length) emptyList() else buildList {
        var end = 0
        for (symbol in found.sortedBy { it.range.first }) if (!symbol.range.isEmpty() && symbol.range.first >= end && symbol.range.last < text.length) {
            add(symbol)
            end = symbol.range.last + 1
        }
    }
    val shown: List<InlineSymbol> = symbols.filter { chosen == null || !it.holds(chosen) }
    private val drawn = if (symbols.isEmpty()) under else TransformedText(blanks(), object : OffsetMapping {
        // Within a symbol there is no place: it is left by its end.
        override fun originalToTransformed(offset: Int) = shown.firstOrNull { offset > it.range.first && offset <= it.range.last }?.let { it.range.last + 1 } ?: offset
        override fun transformedToOriginal(offset: Int) = originalToTransformed(offset)
    })

    private fun blanks(): AnnotatedString {
        val letters = StringBuilder(under.text.text)
        for (symbol in shown) for (at in symbol.range) letters[at] = NOTHING
        return AnnotatedString.Builder(letters.toString()).apply {
            under.text.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
            for (symbol in symbols) if (symbol in shown) {
                addStyle(SpanStyle(color = Color.Transparent, letterSpacing = (HIGH * symbol.aspect + GAP).em), symbol.range.first, symbol.range.first + 1)
                if (symbol.range.first < symbol.range.last) addStyle(SpanStyle(color = Color.Transparent, letterSpacing = 0.sp), symbol.range.first + 1, symbol.range.last + 1)
            } else addStyle(SpanStyle(color = lit), symbol.range.first, symbol.range.last + 1)
        }.toAnnotatedString()
    }

    // For a moment the field may hold a text this was not made for.
    override fun filter(text: AnnotatedString): TransformedText = if (text.text == this.text) drawn else TransformedText(text, OffsetMapping.Identity)

    fun before(caret: Int): InlineSymbol? = shown.firstOrNull { it.range.last + 1 == caret }
    fun after(caret: Int): InlineSymbol? = shown.firstOrNull { it.range.first == caret }

    private fun place(symbol: InlineSymbol, laid: TextLayoutResult): Rect? {
        if (laid.layoutInput.text.length != text.length) return null
        val line = laid.getLineForOffset(symbol.range.first)
        // Cut away behind an ellipsis it has no place, and asking for one fails.
        if (symbol.range.first >= laid.getLineEnd(line)) return null
        val box = laid.getBoundingBox(symbol.range.first)
        val em = with(laid.layoutInput.density) { laid.layoutInput.style.fontSize.toPx() }
        val high = minOf(em * HIGH, laid.getLineBottom(line) - laid.getLineTop(line))
        val size = Size(high * symbol.aspect, high)
        return Rect(Offset(box.center.x - size.width / 2, box.center.y - high / 2), size)
    }

    /** The symbol at [at], a little beside it too. */
    fun under(at: Offset, laid: TextLayoutResult): InlineSymbol? = shown.firstOrNull { place(it, laid)?.inflate(2f)?.contains(at) == true }

    fun draw(on: DrawScope, laid: TextLayoutResult, ink: Color) = with(on) {
        for (symbol in shown) {
            val place = place(symbol, laid) ?: continue
            translate(place.left, place.top) { with(symbol.picture) { draw(place.size, colorFilter = if (symbol.tinted) ColorFilter.tint(ink) else null) } }
        }
    }

    /**
     * What becomes of [now], typed where [was] stood: a letter taken away from a symbol's end by Backspace, or from its
     * start by Delete, takes the whole of it. A phone's keyboard does that with no key pressed.
     */
    fun whole(was: TextFieldValue, now: TextFieldValue): TextFieldValue {
        if (was.text != text || !was.selection.collapsed || now.text.length != text.length - 1 || !now.selection.collapsed) return now
        val caret = was.selection.end
        val symbol = (if (now.selection.end == caret - 1) before(caret) else if (now.selection.end == caret) after(caret) else null) ?: return now
        return if (now.text == text.removeRange(now.selection.end, now.selection.end + 1)) TextFieldValue(text.removeRange(symbol.range), TextRange(symbol.range.first)) else now
    }

    /** An arrow beside a symbol steps into it, and not over it; null where [event] is another key. */
    fun stepped(event: KeyEvent, field: TextFieldValue): TextFieldValue? {
        if (field.text != text || !field.selection.collapsed || event.isShiftPressed || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return null
        val caret = field.selection.end
        val to = if (event.key == Key.DirectionRight && after(caret) != null) caret + 1 else if (event.key == Key.DirectionLeft && before(caret) != null) caret - 1 else return null
        return field.copy(selection = TextRange(to))
    }

    private companion object {
        /** Drawn as nothing and no wider than nothing; each of the fonts has it, so none stands in for it. */
        const val NOTHING = '\uFEFF'

        /** How high a symbol is, and how much stands free beside it, for the size of the text. */
        const val HIGH = 1.2f
        const val GAP = 0.15f
    }
}

internal fun Modifier.drawsSymbols(symbols: () -> SymbolsDrawn, laid: () -> TextLayoutResult?, ink: Color): Modifier = drawWithContent {
    drawContent()
    laid()?.let { symbols().draw(this, it, ink) }
}

/** A field's text at rest that is too long for it: one line that ends in an ellipsis. */
@Composable
internal fun SymbolText(text: String, symbols: (String) -> List<InlineSymbol>, draw: VisualTransformation, style: TextStyle) {
    val drawn = remember(text, symbols, draw) { SymbolsDrawn(text, symbols(text), null, draw, Color.Unspecified) }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box(Modifier.drawsSymbols({ drawn }, { laid }, Ditto.ink)) { Text(remember(drawn) { drawn.filter(AnnotatedString(text)).text }, style = style, onLayout = { laid = it }) }
}
