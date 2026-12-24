package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * One way to finish what is typed: its [text], a kind's [icon] and a [detail] at the right. In code a kind has a [mark]
 * in place of an icon, a letter on a tile of the icon's colour.
 */
public class Suggestion(
    public val text: String,
    public val detail: String = "",
    public val icon: ImageVector? = null,
    public val iconColor: Color = Color.Unspecified,
    public val mark: String = "",
)

/**
 * What is offered while something is typed, which never takes the keyboard: the field hands its keys to [keyed]. In a
 * plain field nothing is lit until Down, so Enter still keeps what was typed; with [firstLit], as in tags and code, the
 * first is. Tab takes the lit one or the first, Escape closes them.
 */
@Stable
public class Suggestions(private val firstLit: Boolean = false, internal val onTake: (Suggestion) -> Unit) {
    public var shown: List<Suggestion> by mutableStateOf(emptyList())
        private set
    internal var typed by mutableStateOf("")
        private set
    internal var lit by mutableIntStateOf(-1)

    /** Offers [these] for [typed]; none where the only one is what is typed already. */
    public fun offer(typed: String, these: List<Suggestion>) {
        if (typed == this.typed && these.map { it.text } == shown.map { it.text }) return
        this.typed = typed
        shown = if (these.singleOrNull()?.text == typed) emptyList() else these
        lit = if (firstLit && shown.isNotEmpty()) 0 else -1
    }

    public fun close() {
        shown = emptyList()
        lit = -1
    }

    internal fun take(suggestion: Suggestion) {
        close()
        onTake(suggestion)
    }

    /** Takes a key pressed in the field, or leaves it to the field: then false. */
    public fun keyed(event: KeyEvent): Boolean {
        if (shown.isEmpty()) return false
        when (event.key) {
            Key.DirectionDown -> lit = (lit + 1).mod(shown.size)
            Key.DirectionUp -> if (lit < 0) return false else lit = (lit - 1).mod(shown.size)
            Key.Enter, Key.NumPadEnter -> take(shown.getOrNull(lit) ?: return false)
            Key.Tab -> take(shown.getOrNull(lit) ?: shown.first())
            Key.Escape -> close()
            else -> return false
        }
        return true
    }
}

/** Shows [suggestions] under what they stand in, or where [place] says, as under a caret. */
@Composable
public fun SuggestionPopup(suggestions: Suggestions, width: Dp = 280.dp, most: Int = 8, place: PopupPositionProvider? = null) {
    if (suggestions.shown.isEmpty()) return
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Popup(place ?: remember(gap) { Beside(Side.Below, Along.Start, gap) }, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
        SuggestionBody(suggestions, width, most)
    }
}

@Composable
internal fun SuggestionBody(suggestions: Suggestions, width: Dp, most: Int) {
    val shown = suggestions.shown
    SuggestionList(shown, suggestions.lit, { suggestions.take(shown[it]) }, width = width, most = most, typed = suggestions.typed)
}

/**
 * What a [SuggestionPopup] shows, for a program that keeps the offers, the one [lit] (-1 for none) and the keys itself, and
 * has a popup of its own for it, as a code editor. The lit one is kept in sight; a press takes one, and never the
 * keyboard. Only the rows in sight are made, so thousands of offers cost what a few do; hand it the same [offers] while
 * they stay the same.
 */
@Composable
public fun SuggestionList(
    offers: List<Suggestion>,
    lit: Int,
    onTake: (Int) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 280.dp,
    most: Int = 8,
    /** What is typed so far, whose letters are marked in each offer. */
    typed: String = "",
    /** Whether the offers are code, in its font. */
    code: Boolean = false,
    /** A line under the list, as which of how many is lit. */
    foot: String = "",
) {
    val state = rememberLazyListState()
    val row = Ditto.sizes.menuRow
    val density = LocalDensity.current
    // Before the list is laid out, so new offers and a newly lit one never show a frame at the old place.
    DisposableEffect(offers, lit) {
        with(density) { state.reveal(lit.coerceAtLeast(0), offers.size, row.roundToPx(), most, FADE.roundToPx()) }
        onDispose {}
    }
    FloatingContent {
        Column(modifier.floating(Floating.Menu).width(width).padding(4.dp).focusProperties { canFocus = false }) {
            ScrollHints(state, Modifier.weight(1f, fill = false)) {
                LazyColumn(Modifier.heightIn(max = row * most), state) {
                    items(offers.size) { at ->
                        val offer = offers[at]
                        // Another offer in its place is another row: a press begun on the one before takes neither.
                        key(offer.text) { SuggestionRow(offer, at == lit, typed, code) { onTake(at) } }
                    }
                }
            }
            if (foot.isNotEmpty()) Text(foot, Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
        }
    }
}

/** Scrolls as little as shows row [at] of [count], each [row] high, clear of the fades at both ends. */
private fun LazyListState.reveal(at: Int, count: Int, row: Int, most: Int, fade: Int) {
    val view = layoutInfo.viewportSize.height.takeIf { it > 0 && layoutInfo.totalItemsCount == count } ?: (minOf(count, most) * row)
    val now = firstVisibleItemIndex * row + firstVisibleItemScrollOffset
    val least = (at + 1) * row + fade - view
    val to = now.coerceAtLeast(least).coerceAtMost(at * row - fade).coerceIn(0, (count * row - view).coerceAtLeast(0))
    if (to != now) requestScrollToItem(to / row, to % row)
}

@Composable
private fun SuggestionRow(offer: Suggestion, lit: Boolean, typed: String, code: Boolean, onTake: () -> Unit) {
    val ink = if (lit) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurface
    val quiet = if (lit) ink else Ditto.colors.onSurfaceVariant
    val tint = if (offer.iconColor != Color.Unspecified) offer.iconColor else quiet
    Row(
        Modifier.fillMaxWidth().height(Ditto.sizes.menuRow).background(if (lit) Ditto.colors.primaryContainer else Color.Transparent, ROW)
            .focusProperties { canFocus = false }.pressable(ROW, onClick = onTake).padding(horizontal = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        if (offer.mark.isNotEmpty()) Box(Modifier.size(16.dp).background(tint.copy(alpha = 0.22f), MARK_TILE), Alignment.Center) {
            Text(offer.mark, style = Ditto.type.caption.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold), color = tint)
        } else if (offer.icon != null) Icon(offer.icon, null, size = Ditto.sizes.smallIcon, tint = tint)
        // The name has the room it asks for, and the detail what is left.
        val style = if (code) Ditto.type.code.copy(fontSize = 12.sp) else Ditto.type.body
        Text(found(offer.text, typed, if (lit) ink else Ditto.colors.primary), if (offer.detail.isEmpty()) Modifier.weight(1f) else Modifier, style, ink)
        if (offer.detail.isNotEmpty()) Text(offer.detail, Modifier.weight(1f), Ditto.type.small, quiet, align = TextAlign.End)
    }
}

private val ROW = RoundedCornerShape(12.dp)
private val MARK_TILE = RoundedCornerShape(4.dp)
