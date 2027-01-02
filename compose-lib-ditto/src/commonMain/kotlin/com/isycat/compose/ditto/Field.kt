package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.hoverable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * One line of text. [name] is what it is called, for who cannot see its label. [value] is null where several chosen
 * things disagree: it then reads Mixed, and what is typed goes to all of them. [check] refuses what cannot be kept, and
 * why shows under the field, over what lies there, so nothing moves; with [room] the field keeps a line for it instead.
 *
 * [onSet] takes the value once it is kept: one undo step. Enter keeps it and leaves the field, but one that is refused stays. [onDraft] hears each letter before that, and null where the
 * old value comes back. With [live] each letter is kept, for a name that shows elsewhere as it is typed, and Escape puts back what it said before. A value too
 * long for it ends in an ellipsis at rest, with all of it in a tooltip.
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
    /** What could finish the word at the caret, told the text and where in it the caret is: shown under that word. */
    suggestAt: ((String, Int) -> List<CaretOffer>)? = null,
    /** The parts of a text that show as pictures until the caret is in them. */
    symbols: ((String) -> List<InlineSymbol>)? = null,
    /** Puts text in where the caret is, for a button in [trail]. */
    caret: FieldCaret? = null,
    onDraft: (String?) -> Unit = {},
    live: Boolean = false,
    /** Shown as dots, never in the clear, as a password is. */
    secret: Boolean = false,
    /** What of its text is chosen as it is entered; else all of it by the keys, and a press puts the caret down. */
    selection: ((String) -> TextRange)? = null,
    /** A press chooses that too, as in a value mostly typed over; a second press puts the caret down. */
    chosenByPress: Boolean = false,
    /** Draws what is typed, as code in its colours. */
    draw: VisualTransformation = VisualTransformation.None,
    /** Where its text has a size or a face of its own. */
    style: TextStyle = if (code) Ditto.type.code else Ditto.fieldText,
    /** Hears a space typed, for a text that has none: the key is then its surroundings' to use. */
    onSpace: (() -> Unit)? = null,
    /** Enter, once what is typed is kept: true where it was used, and then the field keeps the keyboard unless this gives it away. */
    onEnter: () -> Boolean = { false },
    /** Escape with nothing typed, in place of leaving: false where it is still to be heard outside, as by a dialog. */
    onEscape: (() -> Boolean)? = null,
    /** The names it can take, where they are known: an arrow at its end opens them all, and one that is none of them is marked. */
    names: FieldNames? = null,
    lead: @Composable RowScope.() -> Unit = {},
    trail: @Composable RowScope.() -> Unit = {},
) {
    val typing = rememberTyping()
    val offered = rememberSuggestions(typing, suggest ?: names?.let { it::offers }) { taken -> if (live) typing.put(TextFieldValue(taken.text, TextRange(taken.text.length))) else typing.replace(taken.text) }
    // Never a password. More lines than one are none for a field of one.
    if (!secret) RowValue(value) { text -> if (enabled && '\n' !in text && check(text) == null) ({ onSet(text) }) else null }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    var choosing by remember { mutableStateOf(false) }
    var across by remember { mutableIntStateOf(0) }
    val around = remember { PanelAround() }
    // A list without a search leaves the caret where it is, so that a name of one's own can be typed under it.
    val beside = names != null && names.options.size <= MOST_UNSEARCHED
    val listed = remember { FieldKeys() }
    val presses = remember { intArrayOf(0) }
    val open = {
        offered.close()
        choosing = true
        if (beside) typing.goOn()
    }
    WithReason(typing.wrong ?: error, room, modifier) {
        FieldFrame(
            ringOf(typing.wrong != null || error != null, typing.focused && caret?.popup?.searching != true || choosing, pointed), Modifier.fillMaxWidth().onSizeChanged { across = it.width }.then(if (names == null) Modifier else Modifier.tellsWhere(around).countsPresses(presses)).asksMenuAround(typing).offersPicks(caret, enabled), enabled,
            lead = {
                if (icon != null) Icon(icon, null, size = Ditto.controlIcon, tint = Ditto.colors.onSurfaceVariant)
                lead()
            }, end = if (names == null) Ditto.sizes.fieldPadding else Ditto.sizes.fieldPadding - 3.dp,
            trail = {
                trail()
                PicksButton(caret, enabled)
                if (names != null) NamesEnd(names, value, typing, name, enabled) { if (choosing) choosing = false else open() }
            },
        ) {
            var width by remember { mutableIntStateOf(0) }
            var wide by remember { mutableIntStateOf(0) }
            val cut = !secret && !typing.focused && width in 1..<wide
            Tooltip(if (cut) typing.field.text else "", Modifier.weight(1f).onSizeChanged { width = it.width }) {
                TypedText(
                    typing, value.orEmpty(), name, onSet, Modifier.fillMaxWidth().then(if (cut) Modifier.alpha(0f) else Modifier), check, onDraft,
                    if (value == null) Ditto.words.mixed else placeholder, enabled, style, selection = selection, chosenByPress = chosenByPress, live = live, onSpace = onSpace, onEscape = onEscape, suggestAt = suggestAt, symbols = symbols, caret = caret,
                    draw = if (secret) PasswordVisualTransformation() else draw, keyboard = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                    source = source, leaves = true, onEnter = onEnter, onLayout = { wide = it.size.width },
                    onKey = { event -> choosing && beside && listed.take(event) || offered.keyed(event) || caret?.popup?.keyed(event, opens = enabled) == true || (names != null && enabled && event.key == Key.DirectionDown).also { if (it) open() } },
                )
                if (cut && symbols != null) SymbolText(typing.field.text, symbols, draw, style)
                else if (cut) Text(remember(typing.field.text, draw) { draw.filter(AnnotatedString(typing.field.text)).text }, style = style)
            }
        }
        SuggestionPopup(offered)
        PicksAtField(caret, typing)
        if (choosing && names != null) {
            val close = { choosing = false }
            val text = typing.field.text
            val opened = remember { text }
            if (beside) LaunchedEffect(typing.focused, text) { if (!typing.focused || text != opened) close() }
            val scope = rememberCoroutineScope()
            // The press is heard here before the field hears it, whose own only moves the caret, or closes the list by its arrow.
            val aside: () -> Unit = {
                val before = presses[0]
                scope.launch {
                    withFrameNanos { }
                    if (presses[0] == before) close()
                }
            }
            FieldList(around, if (beside) aside else close, keys = !beside) {
                Choices(
                    names.options, value, { if (!beside) { if (it != value) onSet(it) } else if (live) typing.put(TextFieldValue(it, TextRange(it.length))) else typing.has(it, value, onSet) }, close, with(LocalDensity.current) { across.toDp() }, !beside, null, names.search ?: Ditto.words.search, emptyList(), null,
                    { true }, names.empty ?: Ditto.words.noOptions, field = listed.takeIf { beside },
                )
            }
        }
    }
}

/** Has [chosen] in place of what is there, kept at once, with the caret behind it. */
private fun Typing.has(chosen: String, value: String?, onSet: (String) -> Unit) {
    replace(chosen)
    typed = false
    given = chosen
    if (chosen != value) onSet(chosen)
}

/** Counts in [presses] those on it, before anything in it hears them. */
private fun Modifier.countsPresses(presses: IntArray): Modifier = pointerInput(presses) {
    awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) presses[0]++ }
}

/** The sign before a field's arrow for what it holds and its list does not, with why in its tooltip. It is no error. */
@Composable
internal fun NotInList(says: String) {
    Tooltip(says) { Icon(DittoIcons.Warning, says, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.warning) }
}

/**
 * The names a [Field] can take, as a skeleton's bones, by [options]: one whose value is empty stands for no name, and
 * [Option.within] is searched too, and [Option.beside] shown after it. Any other text can still be typed, and stays, since what it names may be elsewhere; [unknown]
 * then says so in the tooltip of a warning sign. Where a new name is as good as one of them, [fresh], there is no sign. [search] is what the search over them says while it is empty, and
 * [empty] why there are none. Null is the parts' own words.
 */
@Stable
public class FieldNames(
    public val options: List<Option<String>>,
    public val search: String? = null,
    public val empty: String? = null,
    public val unknown: ((name: String) -> String)? = null,
    public val fresh: Boolean = false,
) {
    /** Whether [name] is none of them. Where none are known, nothing can be said of it. */
    internal fun lacks(name: String?) = !fresh && !name.isNullOrEmpty() && options.any { it.value.isNotEmpty() } && options.none { it.value == name }

    internal fun offers(typed: String): List<Suggestion> =
        options.filter { it.value.isNotEmpty() }.mapNotNull { option -> matchScore(option.name, typed)?.let { option to it } }.sortedByDescending { it.second }.map { (option) -> Suggestion(option.value, option.beside.ifEmpty { option.detail }, option.icon, option.iconColor) }
}

/** The end of a field that knows its [names]: a sign while what it holds is none of them, but never while it is typed, and the arrow that opens them. */
@Composable
private fun NamesEnd(names: FieldNames, value: String?, typing: Typing, name: String, enabled: Boolean, onOpen: () -> Unit) {
    if (value != null && names.lacks(value) && !(typing.focused && (typing.typed || typing.touched))) {
        NotInList(names.unknown?.invoke(value) ?: Ditto.words.notInList(value))
    }
    Box(Modifier.opensMenu()) { FieldButton(DittoIcons.KeyboardArrowDown, Ditto.words.chooseFor(name), enabled = enabled, onClick = onOpen) }
}

@Deprecated("Kept for programs built against 1.0.44", level = DeprecationLevel.HIDDEN)
@Composable
public fun Field(
    value: String?, onSet: (String) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", icon: ImageVector? = null, check: (String) -> Refusal? = { null }, error: String? = null,
    room: Boolean = false, enabled: Boolean = true, code: Boolean = false, suggest: ((String) -> List<Suggestion>)? = null, suggestAt: ((String, Int) -> List<CaretOffer>)? = null,
    symbols: ((String) -> List<InlineSymbol>)? = null, caret: FieldCaret? = null, onDraft: (String?) -> Unit = {}, live: Boolean = false, secret: Boolean = false,
    selection: ((String) -> TextRange)? = null, chosenByPress: Boolean = false, draw: VisualTransformation = VisualTransformation.None, style: TextStyle = if (code) Ditto.type.code else Ditto.fieldText,
    onSpace: (() -> Unit)? = null, onEnter: () -> Boolean = { false }, onEscape: (() -> Boolean)? = null, lead: @Composable RowScope.() -> Unit = {}, trail: @Composable RowScope.() -> Unit = {},
): Unit = Field(
    value, onSet, name, modifier, placeholder, icon, check, error, room, enabled, code, suggest, suggestAt, symbols, caret, onDraft, live, secret, selection, chosenByPress, draw, style, onSpace, onEnter, onEscape, null,
    lead, trail,
)

@Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
@Composable
public fun Field(
    value: String?, onSet: (String) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", icon: ImageVector? = null, check: (String) -> Refusal? = { null }, error: String? = null,
    room: Boolean = false, enabled: Boolean = true, code: Boolean = false, suggest: ((String) -> List<Suggestion>)? = null, onDraft: (String?) -> Unit = {}, live: Boolean = false, secret: Boolean = false,
    selection: ((String) -> TextRange)? = null, chosenByPress: Boolean = false, draw: VisualTransformation = VisualTransformation.None, style: TextStyle = if (code) Ditto.type.code else Ditto.fieldText,
    onSpace: (() -> Unit)? = null, onEnter: () -> Boolean = { false }, onEscape: (() -> Boolean)? = null, lead: @Composable RowScope.() -> Unit = {}, trail: @Composable RowScope.() -> Unit = {},
): Unit = Field(
    value, onSet, name, modifier, placeholder, icon, check, error, room, enabled, code, suggest, null, null, null, onDraft, live, secret, selection, chosenByPress, draw, style, onSpace, onEnter, onEscape, null, lead, trail,
)

/** A value that is only read: text without a box, its [unit] dimmed behind it. */
@Composable
public fun ReadValue(value: String, modifier: Modifier = Modifier, unit: String = "") {
    RowValue(if (unit.isEmpty()) value else "$value $unit")
    Box(modifier.heightIn(min = Ditto.sizes.control), contentAlignment = Alignment.CenterStart) {
        Text(UnitDrawn(unit, Ditto.colors.onSurfaceVariant, Ditto.fieldText.fontSize * 0.9f, written = true).filter(AnnotatedString(value)).text, style = Ditto.fieldText)
    }
}

/**
 * [content], a field, with [reason] under it while it is wrong, nothing where that is empty and is said elsewhere: in a line of its own with [room], else over what is there. That
 * gives way while another field is typed in, which may be the one it lies on; the red ring stays, and pointing at the field says why again.
 */
@Composable
internal fun WithReason(reason: String?, room: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var here by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    Column(modifier.onFocusChanged { here = it.hasFocus }.then(if (reason != null && !room) Modifier.hoverable(source) else Modifier)) {
        content()
        if (room) Box(Modifier.height(18.dp).padding(top = 4.dp)) { if (reason != null) Text(reason, style = Ditto.type.caption, color = Ditto.colors.error) }
        else if (!reason.isNullOrEmpty() && (here || pointed || !anyTypedIn)) Box {
            val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
            Layer(remember(gap) { Beside(Side.Below, Along.Start, gap) }) {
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
    /** What could finish the word at the caret, told the text and where in it the caret is: shown under that word, the first lit. */
    suggestAt: ((String, Int) -> List<CaretOffer>)? = null,
    /** The parts of a text that show as pictures until the caret is in them. */
    symbols: ((String) -> List<InlineSymbol>)? = null,
    /** Puts text in where the caret is, for a button in [trail]. */
    caret: FieldCaret? = null,
    /** Draws what is typed, as code in its colours. */
    draw: VisualTransformation = VisualTransformation.None,
    /** [onSet] hears each letter, and a value set from outside while it is typed in shows at once, as one undone. Not for a message, which is a draft. */
    live: Boolean = false,
    trail: @Composable RowScope.() -> Unit = {},
) {
    val typing = rememberTyping()
    val focus = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val style: TextStyle = if (code) Ditto.type.code else Ditto.fieldText
    val line: Dp = with(LocalDensity.current) { style.lineHeight.toDp() }
    RowValue(value) { text -> if (enabled) ({ onSet(text) }) else null }
    val scroll: ScrollState = rememberScrollState()
    WithReason(error, room = false, modifier) {
        FieldFrame(ringOf(error != null, typing.focused && caret?.popup?.searching != true, pointed), Modifier.fillMaxWidth().asksMenuAround(typing).offersPicks(caret, enabled), enabled, height = line * least + 12.dp, lines = true, trail = {
            trail()
            // On the first line, as in a field of one.
            if (caret?.picks != null) Box(Modifier.padding(top = 6.dp).height(line), Alignment.Center) { PicksButton(caret, enabled) }
        }) {
            ScrollHints(scroll, Modifier.weight(1f)) {
                TypedText(
                    typing, value.orEmpty(), name, onSet,
                    Modifier.fillMaxWidth().heightIn(min = line * least + 12.dp, max = line * most + 12.dp).verticalScroll(scroll).padding(vertical = 6.dp),
                    onDraft = onDraft, placeholder = if (value == null) Ditto.words.mixed else placeholder, enabled = enabled, style = style,
                    chosen = Chosen.None, singleLine = false, live = live && enter == EnterIn.Text, source = source, suggestAt = suggestAt, symbols = symbols, caret = caret, draw = draw,
                    onKey = { event ->
                        if (caret?.popup?.keyed(event, opens = false) == true) return@TypedText true
                        val plain = !event.isShiftPressed && !event.isCtrlPressed && !event.isMetaPressed
                        if (enter == EnterIn.Message && plain && event.key == Key.Enter) {
                            typing.commit()
                            true
                        } else if (!code && event.key == Key.Tab) {
                            // It goes on as from any field; only code is moved in by it.
                            focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
                            true
                        } else false
                    },
                )
            }
        }
        PicksAtField(caret, typing)
    }
}

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun TextArea(
    value: String?, onSet: (String) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enter: EnterIn = EnterIn.Text, least: Int = 3, most: Int = 8, error: String? = null,
    enabled: Boolean = true, code: Boolean = false, onDraft: (String?) -> Unit = {}, suggestAt: ((String, Int) -> List<CaretOffer>)? = null, symbols: ((String) -> List<InlineSymbol>)? = null,
    caret: FieldCaret? = null, draw: VisualTransformation = VisualTransformation.None, trail: @Composable RowScope.() -> Unit = {},
): Unit = TextArea(value, onSet, name, modifier, placeholder, enter, least, most, error, enabled, code, onDraft, suggestAt, symbols, caret, draw, false, trail)

@Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
@Composable
public fun TextArea(
    value: String?, onSet: (String) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enter: EnterIn = EnterIn.Text, least: Int = 3, most: Int = 8, error: String? = null,
    enabled: Boolean = true, code: Boolean = false, onDraft: (String?) -> Unit = {},
): Unit = TextArea(value, onSet, name, modifier, placeholder, enter, least, most, error, enabled, code, onDraft, null)

@Deprecated("Kept for programs built against 1.0.71", level = DeprecationLevel.HIDDEN)
@Composable
public fun AreaFrame(focused: Boolean, modifier: Modifier = Modifier, least: Int = 3, content: @Composable () -> Unit): Unit = AreaFrame(focused, modifier, least, false, content)

/** The ground and ring of a [TextArea] [least] lines tall, round text an app edits in its own way, as one that checks spelling; red while it is [wrong]. */
@Composable
public fun AreaFrame(focused: Boolean, modifier: Modifier = Modifier, least: Int = 3, wrong: Boolean = false, content: @Composable () -> Unit) {
    val line: Dp = with(LocalDensity.current) { Ditto.fieldText.lineHeight.toDp() }
    FieldFrame(ringOf(wrong, focused, false), modifier, height = line * least + 12.dp, lines = true) { Box(Modifier.weight(1f).padding(vertical = 6.dp)) { content() } }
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
    /** Escape with nothing in it, in place of leaving: false where it is still to be heard outside, as by a dialog. */
    onEscape: (() -> Boolean)? = null,
    trail: @Composable RowScope.() -> Unit = {},
): Unit = SearchField(rememberTyping(), text, onText, placeholder, modifier, onDown, onEnter, onKey, focused, working, onEscape, trail)

/** [SearchField] whose [typing] is held by what it is in, which may empty it too. */
@Composable
internal fun SearchField(
    typing: Typing, text: String, onText: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onDown: () -> Unit = {}, onEnter: () -> Unit = {},
    onKey: (KeyEvent) -> Boolean = { false }, focused: Boolean = false, working: Boolean = false, onEscape: (() -> Boolean)? = null, trail: @Composable RowScope.() -> Unit = {},
) {
    if (focused) LaunchedEffect(Unit) { typing.requester.requestFocus() }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    // Not the text itself: what stands round it is then not composed again at each letter.
    val empty = text.isEmpty()
    val given = rememberUpdatedState(text)
    val heard = rememberUpdatedState(onText)
    FieldFrame(
        ringOf(false, typing.focused, pointed), modifier.asksMenuAround(typing), side = Ditto.sizes.fieldPadding + 2.dp, end = 4.dp,
        lead = { Icon(DittoIcons.Search, null, size = Ditto.fieldIcon, tint = Ditto.colors.onSurfaceVariant) },
        trail = {
            trail()
            if (working) LoadingMark(size = 14.dp, atOnce = true)
            // The press took the keyboard to the cross, which goes with the text.
            if (!empty) FieldButton(DittoIcons.Close, Ditto.words.clear) {
                typing.requester.requestFocus()
                typing.replace("")
            }
        },
    ) {
        TypedText(
            typing, given.value, placeholder, {}, Modifier.weight(1f), onDraft = { if (it != null) heard.value(it) }, placeholder = placeholder, source = source, onEscape = onEscape,
            onKey = { event ->
                if (onKey(event)) true else when (event.key) {
                    Key.DirectionDown -> true.also { onDown() }
                    Key.Enter, Key.NumPadEnter -> true.also { onEnter() }
                    // Emptied, by Escape or by hand, there is nothing typed for Escape to put back: it leaves.
                    Key.Escape -> if (typing.field.text.isEmpty()) false.also { typing.typed = false } else true.also { typing.replace("") }
                    else -> false
                }
            },
        )
    }
}

/** [text] with the letters of [query] found in it, or those at [at], bold and in the accent, or in [color]. */
@Composable
internal fun found(text: String, query: String, color: Color = Ditto.colors.primary, at: List<Int>? = null): AnnotatedString {
    val hits = at ?: remember(text, query) { matched(text, query).orEmpty() }
    return marked(text, hits, color)
}

/** [text] with its letters at [hits] bold and in [color]. */
internal fun marked(text: String, hits: List<Int>, color: Color): AnnotatedString {
    if (hits.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(color = color, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        append(text)
        for (run in runs(hits)) addStyle(style, run.first, run.last + 1)
    }
}

/** Letters side by side as one: a style for each would have the text set in as many pieces. */
internal fun runs(hits: List<Int>): List<IntRange> = buildList {
    var from = 0
    for (at in hits.indices) if (at == hits.lastIndex || hits[at + 1] != hits[at] + 1) {
        add(hits[from]..hits[at])
        from = at + 1
    }
}

/**
 * Where the letters of [query] stand in [text], in their order, or null where they do not all stand there: the whole
 * run where there is one, first at the start of a word, else the letters that words begin with (“hb” in HealthBar), else
 * letter by letter. How every search here matches.
 */
public fun matched(text: String, query: String): List<Int>? {
    val asked = query.trim()
    if (asked.isEmpty()) return emptyList()
    val runs = generateSequence(text.indexOf(asked, ignoreCase = true)) { text.indexOf(asked, it + 1, ignoreCase = true) }.takeWhile { it >= 0 }.toList()
    val run = runs.firstOrNull { it == 0 || !text[it - 1].isLetterOrDigit() } ?: runs.firstOrNull()
    if (run != null) return (run until run + asked.length).toList()
    val letters = asked.filterNot { it.isWhitespace() }
    fun apart(from: (Int) -> Boolean): List<Int>? {
        var at = 0
        return letters.map { letter ->
            var next = text.indexOf(letter, at, ignoreCase = true)
            while (next >= 0 && !from(next)) next = text.indexOf(letter, next + 1, ignoreCase = true)
            if (next < 0) return null
            at = next + 1
            next
        }
    }
    val any = apart { true } ?: return null
    return apart { beginsWord(text, it) } ?: any
}

/** Whether a word begins at [at], as a name written in one also has them: H and B of HealthBar. */
private fun beginsWord(text: String, at: Int) = at == 0 || !text[at - 1].isLetterOrDigit() || text[at].isUpperCase() && !text[at - 1].isUpperCase()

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
    return hits.withIndex().sumOf { (at, hit) -> if (at > 0 && hits[at - 1] == hit - 1) 8 else if (beginsWord(text, hit)) 6 else 1 } - text.length
}
