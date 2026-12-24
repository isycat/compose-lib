package com.isycat.compose.fields

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.feedback.LoadingMark
import com.isycat.compose.lists.ScrollHints
import com.isycat.compose.popups.Suggestion
import com.isycat.compose.popups.SuggestionPopup
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating

/**
 * One line of text. [name] is what it is called, for who cannot see its label. [value] is null where several chosen
 * things disagree: it then reads Mixed, and what is typed goes to all of them. [check] refuses what cannot be kept, and
 * why shows under the field, over what lies there, so nothing moves; with [room] the field keeps a line for it instead.
 *
 * [onSet] takes the value once it is kept: one undo step. [onDraft] hears each letter before that, and null where the
 * old value comes back.
 */
@Composable
public fun Field(
    value: String?,
    onSet: (String) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    icon: ImageVector? = null,
    check: (String) -> Refusal? = { null },
    error: String? = null,
    room: Boolean = false,
    enabled: Boolean = true,
    code: Boolean = false,
    /** What could finish the text as typed, best first: shown under it, and never in the way of typing. */
    suggest: ((String) -> List<Suggestion>)? = null,
    onDraft: (String?) -> Unit = {},
    trail: @Composable RowScope.() -> Unit = {},
) {
    val typing = rememberTyping()
    val offered = rememberSuggestions(typing, suggest) { taken -> typing.replace(taken.text) }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    WithReason(typing.wrong ?: error, room, modifier) {
        FieldFrame(
            ringOf(typing.wrong != null || error != null, typing.focused, pointed), Modifier.fillMaxWidth(), enabled,
            lead = { if (icon != null) Icon(icon, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant) }, trail = trail,
        ) {
            TypedText(
                typing, value.orEmpty(), name, onSet, Modifier.weight(1f), check, onDraft,
                if (value == null) Ditto.words.mixed else placeholder, enabled, if (code) Ditto.type.code else Ditto.type.body, source = source, onKey = offered::keyed,
            )
        }
        SuggestionPopup(offered)
    }
}

/** A value that is only read: text without a box, its [unit] dimmed behind it. */
@Composable
public fun ReadValue(value: String, modifier: Modifier = Modifier, unit: String = "") {
    Box(modifier.heightIn(min = Ditto.sizes.control), contentAlignment = Alignment.CenterStart) {
        Text(UnitDrawn(unit, Ditto.colors.onSurfaceVariant, Ditto.type.body.fontSize * 0.9f, written = unit.isEmpty()).filter(AnnotatedString(value)).text)
    }
}

/** [content], a field, with [reason] under it while it is wrong: in a line of its own with [room], else over what is there. */
@Composable
internal fun WithReason(reason: String?, room: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        content()
        if (room) Box(Modifier.height(18.dp).padding(top = 4.dp)) { if (reason != null) Text(reason, style = Ditto.type.caption, color = Ditto.colors.error) }
        else if (reason != null) Box {
            val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
            Popup(remember(gap) { Beside(Side.Below, Along.Start, gap) }, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                FloatingContent { Text(reason, Modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp), Ditto.type.small, Ditto.colors.error, lines = 3) }
            }
        }
    }
}

/** What Enter does in a [TextArea]. */
public enum class EnterIn {
    /** Enter makes a line, and Ctrl Enter keeps the text. */
    Text,
    /** Enter sends, and Shift Enter makes a line. */
    Message,
}

/**
 * Several lines of text: three to start with, growing to [most] and then scrolling under a fade. Leaving keeps the
 * text, but for a message, which stays a draft until it is sent.
 */
@Composable
public fun TextArea(
    value: String?,
    onSet: (String) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enter: EnterIn = EnterIn.Text,
    least: Int = 3,
    most: Int = 8,
    error: String? = null,
    enabled: Boolean = true,
    code: Boolean = false,
    onDraft: (String?) -> Unit = {},
) {
    val typing = rememberTyping()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val style: TextStyle = if (code) Ditto.type.code else Ditto.type.body
    val line: Dp = with(LocalDensity.current) { style.lineHeight.toDp() }
    val scroll: ScrollState = rememberScrollState()
    WithReason(error, room = false, modifier) {
        FieldFrame(ringOf(error != null, typing.focused, pointed), Modifier.fillMaxWidth(), enabled, height = line * least + 12.dp, lines = true) {
            ScrollHints(scroll, Modifier.weight(1f)) {
                TypedText(
                    typing, value.orEmpty(), name, onSet,
                    Modifier.fillMaxWidth().heightIn(min = line * least + 12.dp, max = line * most + 12.dp).verticalScroll(scroll).padding(vertical = 6.dp),
                    onDraft = onDraft, placeholder = if (value == null) Ditto.words.mixed else placeholder, enabled = enabled, style = style,
                    chosen = Chosen.None, singleLine = false, source = source,
                    onKey = { event ->
                        val plain = !event.isShiftPressed && !event.isCtrlPressed && !event.isMetaPressed
                        if (enter == EnterIn.Message && plain && event.key == Key.Enter) {
                            typing.commit()
                            true
                        } else false
                    },
                )
            }
        }
    }
}

/**
 * Narrows what is under it, on every letter. [placeholder] says what it searches: “Find an element”. Down goes into the
 * results ([onDown]), Enter picks the first ([onEnter]), Escape clears it and then leaves.
 */
@Composable
public fun SearchField(
    text: String,
    onText: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onDown: () -> Unit = {},
    onEnter: () -> Unit = {},
    /** Hears each key first, as the list it stands over takes the arrows: true where it was used. */
    onKey: (KeyEvent) -> Boolean = { false },
    /** Takes the keyboard as it appears. */
    focused: Boolean = false,
    working: Boolean = false,
    trail: @Composable RowScope.() -> Unit = {},
) {
    val typing = rememberTyping()
    if (focused) LaunchedEffect(Unit) { typing.requester.requestFocus() }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    FieldFrame(
        ringOf(false, typing.focused, pointed), modifier, side = Ditto.sizes.fieldPadding + 2.dp, end = 4.dp,
        lead = { Icon(DittoIcons.Search, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.onSurfaceVariant) },
        trail = {
            trail()
            if (working) LoadingMark(size = 14.dp, atOnce = true)
            if (text.isNotEmpty()) FieldButton(DittoIcons.Close, Ditto.words.clear) { onText("") }
        },
    ) {
        TypedText(
            typing, text, placeholder, {}, Modifier.weight(1f), onDraft = { if (it != null) onText(it) }, placeholder = placeholder, source = source,
            onKey = { event ->
                if (onKey(event)) true else when (event.key) {
                    Key.DirectionDown -> true.also { onDown() }
                    Key.Enter, Key.NumPadEnter -> true.also { onEnter() }
                    Key.Escape -> if (text.isEmpty()) false else true.also { onText("") }
                    else -> false
                }
            },
        )
    }
}

/** [text] with the letters of [query] found in it bold and in the accent. */
@Composable
internal fun found(text: String, query: String): AnnotatedString {
    val style = SpanStyle(color = Ditto.colors.primary, fontWeight = FontWeight.Bold)
    val hits = remember(text, query) { matched(text, query).orEmpty() }
    return buildAnnotatedString {
        append(text)
        hits.forEach { addStyle(style, it, it + 1) }
    }
}

/**
 * Where the letters of [query] stand in [text], in their order, or null where they do not all stand there: the whole
 * run where there is one, first at the start of a word, else letter by letter. How every search here matches.
 */
public fun matched(text: String, query: String): List<Int>? {
    val asked = query.trim()
    if (asked.isEmpty()) return emptyList()
    val runs = generateSequence(text.indexOf(asked, ignoreCase = true)) { text.indexOf(asked, it + 1, ignoreCase = true) }.takeWhile { it >= 0 }.toList()
    val run = runs.firstOrNull { it == 0 || !text[it - 1].isLetterOrDigit() } ?: runs.firstOrNull()
    if (run != null) return (run until run + asked.length).toList()
    var at = 0
    return asked.filterNot { it.isWhitespace() }.map { letter ->
        val next = text.indexOf(letter, at, ignoreCase = true)
        if (next < 0) return null
        at = next + 1
        next
    }
}

/**
 * How well [text] answers [query]: more is better, and null not at all. A whole run is worth 1000, 400 more at the start
 * and 200 more at a word; letters apart 8 each beside the one before, 6 at a word. Shorter texts come first.
 */
public fun matchScore(text: String, query: String): Int? {
    val hits = matched(text, query) ?: return null
    if (hits.isEmpty()) return 0
    fun starts(at: Int) = at == 0 || !text[at - 1].isLetterOrDigit()
    val first = hits.first()
    if (hits.last() - first == hits.size - 1) return 1000 + (if (first == 0) 400 else if (starts(first)) 200 else 0) - first - text.length
    return hits.withIndex().sumOf { (at, hit) -> if (at > 0 && hits[at - 1] == hit - 1) 8 else if (starts(hit)) 6 else 1 } - text.length
}
