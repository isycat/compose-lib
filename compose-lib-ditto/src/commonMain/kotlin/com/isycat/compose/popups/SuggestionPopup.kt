package com.isycat.compose.popups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.fields.found
import com.isycat.compose.lists.ScrollHints
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating

/** One way to finish what is typed: its [text], a kind's [icon] and a [detail] at the right. */
public class Suggestion(public val text: String, public val detail: String = "", public val icon: ImageVector? = null, public val iconColor: Color = Color.Unspecified)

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
    val scroll = rememberScrollState()
    val row = Ditto.sizes.menuRow
    val density = LocalDensity.current
    LaunchedEffect(suggestions.lit) {
        val lit = suggestions.lit
        if (lit < 0) return@LaunchedEffect
        val height = with(density) { row.roundToPx() }
        if (lit * height < scroll.value) scroll.scrollTo(lit * height) else if ((lit + 1) * height > scroll.value + scroll.viewportSize) scroll.scrollTo((lit + 1) * height - scroll.viewportSize)
    }
    FloatingContent {
        ScrollHints(scroll, Modifier.floating(Floating.Menu).width(width).padding(4.dp)) {
            Column(Modifier.heightIn(max = row * most).verticalScroll(scroll)) {
                suggestions.shown.forEachIndexed { at, suggestion ->
                    val lit = at == suggestions.lit
                    val shape = RoundedCornerShape(12.dp)
                    val ink = if (lit) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurface
                    val quiet = if (lit) ink else Ditto.colors.onSurfaceVariant
                    Row(
                        Modifier.fillMaxWidth().height(row).background(if (lit) Ditto.colors.primaryContainer else Color.Transparent, shape).pressable(shape) { suggestions.take(suggestion) }.padding(horizontal = 12.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        if (suggestion.icon != null) Icon(suggestion.icon, null, size = Ditto.sizes.smallIcon, tint = if (suggestion.iconColor != Color.Unspecified) suggestion.iconColor else quiet)
                        Text(found(suggestion.text, suggestions.typed), Modifier.weight(1f), color = ink)
                        if (suggestion.detail.isNotEmpty()) Text(suggestion.detail, style = Ditto.type.small, color = quiet)
                    }
                }
            }
        }
    }
}
