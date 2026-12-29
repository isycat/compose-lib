package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Why text typed in a field cannot be kept; [unfinished] where more typing could put it right. */
public class Refusal(public val why: String, public val unfinished: Boolean = false)

/** What part of a field's text is chosen as it is entered. */
internal enum class Chosen { All, NameWithoutEnding, None }

/**
 * What a program puts on every text that is typed in, whatever part it is in, as to keep some keys from its surroundings
 * while one has the keyboard. It lies outside the text's own modifiers.
 */
public val LocalTypedIn: ProvidableCompositionLocal<Modifier> = staticCompositionLocalOf { Modifier }

/**
 * Takes the keyboard as a field in it lets go of it by a key, where that would else go to nothing: [take] acts only for
 * fields of the same window ([focus]), not for those of a popup over it.
 */
internal class KeysBack(val focus: FocusManager, val take: () -> Unit)

internal val LocalKeysBack: ProvidableCompositionLocal<KeysBack?> = staticCompositionLocalOf { null }

/**
 * One value being typed: its text, and what every kind of field does alike with it. Enter keeps it, and in a value's field
 * leaves; Tab and leaving keep it, Escape puts the old one back and, pressed again, leaves. A value set from outside waits while typing.
 */
@Stable
internal class Typing(private val focus: FocusManager, private val back: KeysBack?) {
    var field by mutableStateOf(TextFieldValue(""))
    var focused by mutableStateOf(false)
        internal set

    /** Whether something was typed since it was entered or last kept. */
    var typed by mutableStateOf(false)
        internal set

    /** Whether a letter was typed since it was entered and Enter last pressed, in a live value too, which has nothing left to keep. */
    var touched by mutableStateOf(false)
        internal set

    /** Why it cannot be kept as it stands, said once Enter was pressed on it or it can no longer come right. */
    var wrong by mutableStateOf<String?>(null)
        internal set

    /** What was chosen as the keyboard left. */
    internal var left: TextRange? = null

    /** The keyboard is asked for with the caret where it is, and nothing is chosen as it comes. */
    internal var asking = false

    /** Takes a text and its caret as if typed. */
    internal var put: (TextFieldValue) -> Unit = {}

    /** Whether the text field itself stands, for one that rests as its text until the keyboard comes. */
    var engaged by mutableStateOf(false)
        internal set

    /** Whether the text field is composed in the resting text's place, whose going then takes the keyboard from neither. */
    internal var stands = false
    internal var given = ""

    /** Typed for it from elsewhere before its text field came, which then takes it in place of what is chosen. */
    internal var early = ""
    internal var check: (String) -> Refusal? = { null }
    internal var keep: (String) -> Unit = {}
    internal var reverted: () -> Unit = {}
    internal var heard: (String) -> Unit = {}
    val requester = FocusRequester()
    internal val menu = TextMenu(requester)

    internal val undo = TextUndo()

    /** What a live field said as the keyboard came, or Enter last kept it, which Escape puts back. */
    internal var began = ""

    /** Whether a live field has kept a letter whose value has not come back yet: another text that then does is still the person's own. */
    internal var echoes = false

    /** Makes ready for the menu that a right press on the text asks for, there or for a finger null: false where there is none. */
    internal var asked: (Offset?) -> Boolean = { false }

    /** Keeps what is typed, if it can be: then true. */
    fun commit(): Boolean {
        if (!typed) return true
        val refused = check(field.text)
        if (refused != null) {
            wrong = refused.why
            return false
        }
        typed = false
        wrong = null
        // What is shown now is what was typed: a program that then says another value, the one before too, is heard.
        given = field.text
        keep(field.text)
        return true
    }

    fun revert() {
        typed = false
        wrong = null
        field = TextFieldValue(given, TextRange(given.length))
        reverted()
    }

    fun leave() = focus.clearFocus()

    /** Goes on to the next thing that takes the keyboard, or [back] to the one before. */
    fun goOn(back: Boolean) = focus.moveFocus(if (back) FocusDirection.Previous else FocusDirection.Next)

    fun isIn(window: FocusManager) = focus === window

    /** Leaves by a key: the keyboard goes to what is around the field. */
    fun giveBack() {
        leave()
        if (back?.focus === focus) back.take()
    }

    /** Has the keyboard come to it at rest: all of it is chosen then. */
    fun engage(): Boolean {
        requester.requestFocus()
        return true
    }

    fun select(chosen: Chosen) {
        val end = when (chosen) {
            Chosen.All -> field.text.length
            Chosen.NameWithoutEnding -> field.text.lastIndexOf('.').takeIf { it > 0 } ?: field.text.length
            Chosen.None -> return
        }
        field = field.copy(selection = TextRange(0, end))
    }

    /** Has [text] whole in place of what is there, the caret at its end, as if it had been typed. */
    fun replace(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
        typed = true
        wrong = null
        heard(text)
    }

    /** Has the keyboard come to it with the caret where it was as that left, else at the end. */
    fun goOn() {
        if (focused) return
        val at = left ?: TextRange(field.text.length)
        field = field.copy(selection = TextRange(at.min.coerceAtMost(field.text.length), at.max.coerceAtMost(field.text.length)))
        asking = true
        requester.requestFocus()
        asking = !focused
    }

    /** Types [text] where the caret is, or was as the keyboard left, else at the end; [apart] from a word beside it. */
    fun insert(text: String, apart: Boolean) {
        val all = field.text
        val at = (if (focused) field.selection else left ?: TextRange(all.length)).let { TextRange(it.min.coerceAtMost(all.length), it.max.coerceAtMost(all.length)) }
        if (!focused) {
            asking = true
            requester.requestFocus()
            asking = !focused
        }
        val before = if (apart && at.min > 0 && !all[at.min - 1].isWhitespace()) " " else ""
        val after = if (apart && at.max < all.length && all[at.max].isLetterOrDigit()) " " else ""
        put(TextFieldValue(all.replaceRange(at.min, at.max, before + text + after), TextRange(at.min + before.length + text.length)))
    }

    /** Empties it, with nothing to keep: what was typed has gone elsewhere. */
    fun clear() {
        field = TextFieldValue("")
        typed = false
        wrong = null
    }

    /** Types [text] in place of what is chosen, as a key pressed elsewhere that belongs here. */
    fun type(text: String) {
        val (from, to) = field.selection.min to field.selection.max
        field = TextFieldValue(field.text.replaceRange(from, to, text), TextRange(from + text.length))
        typed = true
        heard(field.text)
    }
}

/**
 * The letter whose press did its work already, as beginning a cell or running a menu's row. The system sends each letter as a
 * press and then as typed: a field that has the keyboard by then would take it once more. Only the interface's thread asks.
 */
internal object UsedLetter {
    private var letter: Char? = null

    fun used(letter: Char) {
        this.letter = letter
    }

    /** Whether [event], heard by a field, is that letter's typing. Any other press or letter ends the wait for it. */
    fun isTypedBy(event: KeyEvent): Boolean {
        val used = letter ?: return false
        if (event.type == KeyEventType.KeyUp) return false
        letter = null
        return event.type == KeyEventType.Unknown && event.utf16CodePoint == used.code
    }
}

/** The fields that have the keyboard, one in each window at most. Only the interface's thread asks. */
private val typedIn = mutableStateSetOf<Typing>()

/** Whether a field is typed in where [focus] is, as in one window. */
internal fun typedIn(focus: FocusManager): Boolean = typedIn.any { it.isIn(focus) }

/** Whether any field is typed in. */
internal val anyTypedIn: Boolean get() = typedIn.isNotEmpty()

/**
 * Keeps what is typed in the field that has the keyboard, in any window of the program, as leaving it would, and leaves the
 * keyboard where it is. For a program to call before it saves or closes what the field belongs to, or turns to another: a
 * key or a press on a tab does that with the field never left. What the field refuses is not kept, and stands in red.
 */
public fun keepTyped() {
    for (typing in typedIn.toList()) typing.commit()
}

@Composable
internal fun rememberTyping(): Typing {
    val focus = LocalFocusManager.current
    val back = LocalKeysBack.current
    return remember(focus, back) { Typing(focus, back) }
}

/**
 * The text of a field, typed in as [Typing] says. [check] refuses what cannot be kept, [keep] takes the rest, and
 * [onDraft] hears each letter, or null as the old value comes back. [suffix] stands right behind the text and cannot be
 * reached; [draw] styles it.
 */
@Composable
internal fun TypedText(
    typing: Typing,
    value: String,
    name: String,
    keep: (String) -> Unit,
    modifier: Modifier = Modifier,
    check: (String) -> Refusal? = { null },
    onDraft: (String?) -> Unit = {},
    placeholder: String = "",
    enabled: Boolean = true,
    style: TextStyle = Ditto.fieldText,
    chosen: Chosen = Chosen.All,
    /** What of a text is chosen as it is entered, or set anew from outside, in place of [chosen]. */
    selection: ((String) -> TextRange)? = null,
    /** Everything is chosen by a press too, as a number's is; a second press puts the caret down. */
    chosenByPress: Boolean = false,
    singleLine: Boolean = true,
    /** Kept at each letter; Escape in one line puts back what stood there as the keyboard came. A value set from outside takes the place of what is typed. */
    live: Boolean = false,
    /** Drawn as its text until the keyboard comes, for one a press does not enter by itself: so a panel of many costs little. */
    rests: Boolean = false,
    /** Hears a space typed, for a text that has none: the key is then its surroundings' to use. However it is typed, as a key or from a phone's keyboard. */
    onSpace: (() -> Unit)? = null,
    /** Escape, with nothing typed, in place of leaving: false where it is still to be heard outside. */
    onEscape: (() -> Boolean)? = null,
    draw: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    /** Enter that keeps the value gives up the keyboard too, as in every value's field; one that is refused stays. */
    leaves: Boolean = false,
    /** Enter in one line, once kept: true where it was used, so nothing outside hears it, and where the keyboard then goes is its own to say. */
    onEnter: () -> Boolean = { false },
    onKey: (KeyEvent) -> Boolean = { false },
    source: MutableInteractionSource = remember { MutableInteractionSource() },
    onLayout: (TextLayoutResult) -> Unit = {},
    /** Hears whether a number at rest is cut short, for a tooltip with all of it. */
    onCut: (Boolean) -> Unit = {},
    /** What its menu has of the field's own, all it has where nothing can be typed. */
    menu: () -> List<MenuEntry> = { emptyList() },
    suggestAt: ((String, Int) -> List<CaretOffer>)? = null,
    symbols: ((String) -> List<InlineSymbol>)? = null,
    caret: FieldCaret? = null,
) {
    if (enabled) BeginsDialog(typing)
    val dialog = LocalDialogStart.current
    val dialogEnter = LocalDialogEnter.current
    val draft by rememberUpdatedState(onDraft)
    typing.check = check
    typing.keep = keep
    typing.reverted = { draft(null) }
    typing.heard = { draft(it) }
    val ink = Ditto.ink
    if (!(typing.focused && typing.typed) && typing.given != value) {
        typing.given = value
        // What a live field kept comes back as its value: its caret stays where the typing left it.
        if (typing.field.text != value) {
            typing.field = TextFieldValue(value, if (!typing.focused) TextRange.Zero else selection?.invoke(value) ?: TextRange(value.length))
            // It may be another thing's by now, which the text of the one before must never be written to.
            if (!typing.echoes) {
                typing.undo.begin(typing.field)
                typing.began = value
            }
        }
    }
    val parameters = LocalParameters.current
    // A name in it is a link to be pressed, which only the text field itself has.
    val linked = rests && parameters != null && remember(parameters, value) { parameters.find(value).isNotEmpty() }
    val theirs = LocalFieldMenu.current
    if (rests && !linked && !typing.engaged) {
        typing.asked = { enabled && typing.engage() }
        RestingText(typing, name, draw, style.copy(color = ink), placeholder, modifier, enabled, onCut)
        return
    }
    typing.stands = true
    if (rests) LaunchedEffect(Unit) { if (typing.engaged) typing.requester.requestFocus() }
    val byKeys = LocalInputModeManager.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var lit by remember { mutableStateOf<NamedIn?>(null) }
    val accent = Ditto.colors.primary
    val chosenNow = typing.field.selection.takeIf { typing.focused }
    val symboled = symbols?.let { find -> remember(typing.field.text, chosenNow, find, draw, accent) { SymbolsDrawn(typing.field.text, find(typing.field.text), chosenNow, draw, accent) } }
    val symbolsNow = rememberUpdatedState(symboled)
    val links = (symboled ?: draw).let { if (parameters == null) it else Links(parameters, accent, lit?.range, it) }
    // The press that enters it chooses all as it ends: the text's own caret comes down before that.
    var entering by remember { mutableStateOf(false) }
    val pressing = remember { booleanArrayOf(false) }
    fun enter() = selection?.let { typing.field = typing.field.copy(selection = it(typing.field.text)) } ?: typing.select(chosen)
    fun nameAt(at: Offset): NamedIn? {
        val drawn = layout ?: return null
        if (parameters == null || at.x > drawn.getLineRight(0) && drawn.lineCount == 1) return null
        val letter = drawn.getOffsetForPosition(at)
        return parameters.find(typing.field.text).around(letter)
    }
    /** Enter: true where it was used, as it is by a value that is refused. */
    fun entered(): Boolean {
        // With nothing to keep, Enter is the dialog's or the tool's.
        val had = typing.typed
        if (!typing.commit()) return true
        typing.touched = false
        typing.began = typing.field.text
        val used = onEnter()
        // A live value is kept as it is typed, but stands in red while it is refused.
        if (leaves && !used && typing.focused && typing.wrong == null) typing.giveBack()
        return used || had && dialog?.endsBy(typing.requester) != true
    }

    typing.asked = asked@{ at ->
        if (!enabled) return@asked menu().isNotEmpty()
        val entered = !typing.focused
        typing.asking = true
        typing.requester.requestFocus()
        typing.asking = false
        if (entered && (chosenByPress || rests)) enter()
        else typing.field.pressed(layout?.letterAt(at, typing.menu.place)?.let { links.filter(AnnotatedString(typing.field.text)).offsetMapping.transformedToOriginal(it) })?.let { typing.field = it }
        true
    }
    // The keyboard leaving, Compose hands back what is typed and then, where something was chosen when the field was last
    // composed, that older text with the caret at its end. Typed and left within one frame, the older is the old value.
    val composed = typing.field
    val handedBack = remember { booleanArrayOf(false) }
    // What the text field itself has: what it was last composed with, or what it has handed over since. Entered and typed
    // in within one frame, it does not have what was chosen on entering yet.
    val held = remember { arrayOf(composed) }
    SideEffect {
        held[0] = composed
        typing.undo.shows(composed)
        typing.echoes = false
    }
    fun type(given: TextFieldValue) {
        var now = symbolsNow.value?.whole(typing.field, given) ?: given
        // With symbols it is no text field of one line to Compose: a line's end that comes otherwise than by Enter is a space.
        if (symbols != null && singleLine && '\n' in now.text) now = now.copy(text = now.text.replace('\n', ' '))
        val changed = now.text != typing.field.text
        if (onSpace != null && ' ' in now.text && ' ' !in typing.field.text) {
            onSpace()
            return
        }
        typing.field = now
        if (changed) {
            typing.typed = !live
            typing.touched = true
            if (live) {
                typing.echoes = true
                keep(now.text)
            }
            // Nothing is judged while a letter is still being put together from its parts.
            if (now.composition == null) {
                typing.wrong = typing.check(now.text)?.takeIf { refused -> !refused.unfinished }?.why
                draft(now.text)
            }
        }
    }
    typing.put = { if (enabled) type(it) }
    if (caret != null) SideEffect { caret.typing = typing }
    val offers = rememberCaretOffers(typing, suggestAt)
    if (caret?.popup != null) SideEffect { caret.popup.offering = offers.offered.shown.isNotEmpty() }
    // The text field's own scrolling can't be asked how far it is, and symbols are drawn where the text is: it lies in one that moves it whole.
    val scrolls = if (symbols != null && singleLine) Modifier.horizontalScroll(rememberCaretScroll(typing, { layout }) { links.filter(AnnotatedString(typing.field.text)).offsetMapping.originalToTransformed(it) }).then(asWideAsText(links.filter(AnnotatedString(typing.field.text)).text, style)) else Modifier
    BasicTextField(
        composed,
        { edited ->
            val it = typing.field.edited(held[0], edited)
            held[0] = edited
            val changed = it.text != typing.field.text
            val older = changed && handedBack[0] && !composed.selection.collapsed && it.text == composed.text && it.selection == TextRange(composed.selection.max)
            handedBack[0] = !changed
            if (!older) type(it)
        },
        LocalTypedIn.current.then(modifier).keepsPress().then(scrolls).getsKeysBack(typing.requester).focusRequester(typing.requester).semantics { contentDescription = name }.onFocusChanged {
            if (it.isFocused == typing.focused) return@onFocusChanged
            typing.focused = it.isFocused
            typing.touched = false
            if (it.isFocused) typedIn += typing else typedIn -= typing
            if (it.isFocused) {
                if (rests) typing.engaged = true
                // Its undo is of what is typed now: another thing may have come here since with the very same value, which nothing here can tell.
                typing.undo.begin(typing.field)
                typing.began = typing.field.text
                if (typing.asking) typing.asking = false else if (!pressing[0] || byKeys.inputMode == InputMode.Keyboard) enter() else entering = chosenByPress
                if (typing.early.isNotEmpty()) typing.type(typing.early)
                typing.early = ""
            } else {
                if (rests) typing.engaged = false
                if (!typing.commit()) typing.revert()
                typing.left = typing.field.selection
                typing.field = typing.field.copy(selection = TextRange.Zero)
            }
        }.onPreviewKeyEvent { event ->
            TabHeld.hears(event)
            if (UsedLetter.isTypedBy(event)) return@onPreviewKeyEvent true
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (typing.field.composition == null && (offers.keyed(event) || onKey(event))) return@onPreviewKeyEvent true
            event.undoes?.let { again ->
                // The text field's own undo never hears it: that one also knows what stood here before.
                if (typing.field.composition == null) (if (again) typing.undo.redo(typing.field) else typing.undo.undo(typing.field))?.let(typing.put)
                return@onPreviewKeyEvent true
            }
            symbolsNow.value?.stepped(event, typing.field)?.let {
                typing.field = it
                return@onPreviewKeyEvent true
            }
            when (event.key) {
                Key.Enter, Key.NumPadEnter -> {
                    if (parameters != null && event.isCtrlPressed) {
                        val here = parameters.find(typing.field.text).around(typing.field.selection.min)
                        if (here != null) {
                            parameters.goTo(here.name)
                            return@onPreviewKeyEvent true
                        }
                    }
                    if (typing.field.composition != null || !singleLine && !(event.isCtrlPressed || event.isMetaPressed)) return@onPreviewKeyEvent false
                    // With symbols the text field would take the key for a line's end, so what it is for is done here.
                    entered() || symbols != null && singleLine && true.also { dialogEnter?.invoke() }
                }
                Key.Escape -> {
                    if (typing.typed && singleLine) typing.revert()
                    else if (live && singleLine && typing.touched && typing.field.text != typing.began) {
                        type(TextFieldValue(typing.began, TextRange(typing.began.length)))
                        typing.touched = false
                    } else if (onEscape != null) return@onPreviewKeyEvent onEscape()
                    else if (dialog?.opensIn(typing.requester) == true) return@onPreviewKeyEvent false else typing.giveBack()
                    true
                }
                // With symbols the text field would type it, and its offers and own keys have had it by now.
                Key.Tab -> symbols != null && singleLine && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed && true.also { typing.goOn(back = event.isShiftPressed) }
                else -> false
            }
        }.then(typing.menu.placed).pointerInput(parameters) {
            var symbol: InlineSymbol? = null
            val menuPresses = MenuPresses(typing.menu) { typing.asked(it) }
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    with(menuPresses) { hears(event) }
                    if (event.type == PointerEventType.Press && event.changes.none { it.isConsumed }) pressing[0] = true
                    if (event.type == PointerEventType.Release) pressing[0] = false
                    if (event.type == PointerEventType.Press) symbol = if (event.changes.any { it.isConsumed || it.type == PointerType.Mouse } && !event.buttons.isPrimaryPressed) null else layout?.let { symbolsNow.value?.under(event.changes.first().position, it) }
                    if (event.type == PointerEventType.Move && symbol != null && layout?.let { symbolsNow.value?.under(event.changes.first().position, it) } == null) symbol = null
                    val held = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
                    lit = if (held && event.type != PointerEventType.Exit) nameAt(event.changes.first().position) else null
                    val under = lit
                    if (event.type == PointerEventType.Press && under != null) {
                        event.changes.forEach { it.consume() }
                        parameters?.goTo(under.name)
                    }
                    val named = symbol?.name
                    if (event.type == PointerEventType.Release && named != null) {
                        symbol = null
                        entering = false
                        // After the text has put its caret down.
                        awaitPointerEvent(PointerEventPass.Final)
                        if (typing.focused && named.last < typing.field.text.length) typing.field = typing.field.copy(selection = TextRange(named.first, named.last + 1))
                    }
                    if (event.type == PointerEventType.Release && entering) {
                        entering = false
                        // After the text has put its caret down.
                        awaitPointerEvent(PointerEventPass.Final).let { }
                        enter()
                    }
                }
            }
        }.then(if (lit != null) Modifier.pointerHoverIcon(PointerIcon.Hand, overrideDescendants = true) else Modifier),
        enabled = enabled,
        textStyle = style.copy(color = ink),
        // Done on a phone's or a browser's keyboard is Enter, though no key is pressed. Elsewhere the text field would take
        // the key itself for it, which is then no longer the dialog's.
        keyboardOptions = if (typesOnScreen && singleLine && keyboard.imeAction == ImeAction.Unspecified) keyboard.copy(imeAction = ImeAction.Done) else keyboard,
        keyboardActions = KeyboardActions(onDone = { entered() }),
        singleLine = singleLine && symbols == null,
        visualTransformation = links,
        interactionSource = source,
        cursorBrush = SolidColor(Ditto.colors.primary),
        onTextLayout = {
            layout = it
            onLayout(it)
        },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.TopStart) {
                if (typing.field.text.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style, color = Ditto.colors.onSurfaceVariant)
                if (symboled == null) inner() else Box(Modifier.drawsSymbols({ symboled }, { layout }, ink)) { inner() }
                if (suggestAt != null) CaretOffersPopup(offers, layout) { links.filter(AnnotatedString(typing.field.text)).offsetMapping.originalToTransformed(it) }
                if (parameters != null && typing.focused) GoTo(typing, layout, parameters)
                // One that rested has its text chosen only once the keyboard is in it.
                if (typing.focused || !enabled) TextMenuPopup(typing.menu, enabled, draw is PasswordVisualTransformation, { typing.field }, { type(it) }) { menu() + MenuLine + if (enabled) theirs() else emptyList() }
            }
        },
    )
    LaunchedEffect(typing.focused) {
        if (!typing.focused) lit = null
    }
}

/** A field's text while the keyboard is elsewhere: takes it as the text field would, by Tab or [Typing.requester], which then stands in its place. */
@Composable
private fun RestingText(typing: Typing, name: String, draw: VisualTransformation, style: TextStyle, placeholder: String, modifier: Modifier, enabled: Boolean, onCut: (Boolean) -> Unit) {
    val text = typing.field.text
    val drawn = remember(text, draw) { draw.filter(AnnotatedString(text)).text }
    val unitAt = (draw as? UnitDrawn)?.unitAt(text)
    if (unitAt != null) {
        val lines = LocalLines.current ?: rememberLines()
        Spacer(modifier.engages(typing, name, enabled).semantics { this[SemanticsProperties.Text] = listOf(drawn) }.numberDrawn(lines, drawn, unitAt, style.color, style, onCut))
        return
    }
    var cut by remember { mutableStateOf(false) }
    val seen = if (text.isEmpty() && placeholder.isNotEmpty()) AnnotatedString(placeholder) else drawn
    BasicText(
        seen, modifier.tellsWhole(seen.text, cut).engages(typing, name, enabled),
        if (text.isEmpty()) style.copy(color = Ditto.colors.onSurfaceVariant) else style, { cut = it.hasVisualOverflow }, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
    )
}

/** Where the first of a dialog's fields is this one, the dialog opens with the keyboard in it. */
@Composable
internal fun BeginsDialog(typing: Typing) {
    val start = LocalDialogStart.current ?: return
    remember(start) { start.field(typing.requester) }
}

/**
 * Takes the keyboard for [typing]'s text field, which then stands. A right press does too, for its menu. Where the keyboard
 * has gone on before the text field came, none comes: it would take the keyboard back.
 */
internal fun Modifier.engages(typing: Typing, name: String, enabled: Boolean): Modifier {
    typing.stands = false
    return (if (enabled) asksMenu(typing.menu) { typing.engage() } else this).getsKeysBack(typing.requester).focusRequester(typing.requester).onFocusChanged {
        if (it.isFocused) typing.engaged = true else if (!typing.stands) {
            typing.engaged = false
            typing.early = ""
        }
    }.focusable(enabled).semantics { contentDescription = name }
}

/** The small pill right above a parameter's name that is chosen: goes to where it is set. */
@Composable
private fun GoTo(typing: Typing, layout: TextLayoutResult?, parameters: Parameters) {
    val chosen = typing.field.selection
    if (layout == null || chosen.collapsed || chosen.max > layout.layoutInput.text.length) return
    val name = parameters.find(typing.field.text).firstOrNull { it.range.first == chosen.min && it.range.last + 1 == chosen.max }?.name ?: return
    val box = layout.getBoundingBox(chosen.min)
    val end = layout.getBoundingBox(chosen.max - 1)
    val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
    val at = IntRect(box.left.roundToInt(), box.top.roundToInt(), end.right.roundToInt(), box.bottom.roundToInt())
    val place = remember(at, gap) {
        val beside = Beside(Side.Above, Along.Middle, gap)
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
                beside.calculatePosition(at.translate(anchorBounds.topLeft), windowSize, layoutDirection, popupContentSize)
        }
    }
    Layer(place) {
        FloatingContent {
            Text(
                Ditto.words.goTo, Modifier.floating(Floating.Tooltip, CircleShape).pressable(CircleShape) { parameters.goTo(name) }.padding(horizontal = 10.dp, vertical = 4.dp),
                Ditto.type.small,
            )
        }
    }
}

/** Draws the names of [parameters] as links over what [under] draws, the [lit] one brighter. */
private data class Links(val parameters: Parameters, val color: Color, val lit: IntRange?, val under: VisualTransformation) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val drawn = under.filter(text)
        val linked = AnnotatedString.Builder(drawn.text).apply {
            for (named in parameters.find(text.text)) {
                val range = named.range
                val from = drawn.offsetMapping.originalToTransformed(range.first)
                val to = drawn.offsetMapping.originalToTransformed(range.last + 1)
                addStyle(SpanStyle(color = color, textDecoration = TextDecoration.Underline, background = if (range == lit) color.copy(alpha = 0.18f) else Color.Unspecified), from, to)
            }
        }.toAnnotatedString()
        return TransformedText(linked, drawn.offsetMapping)
    }
}

/** A value with its unit right behind it, dimmed and a touch smaller: [suffix] cannot be reached; one written in the text is dimmed there. */
internal data class UnitDrawn(val suffix: String, val quiet: Color, val size: TextUnit, val written: Boolean) : VisualTransformation {
    /** Where the unit begins that ends what is drawn of [text], or null where none does. */
    fun unitAt(text: String): Int? = when {
        text.isEmpty() -> null
        suffix.isNotEmpty() -> text.length
        !written -> null
        else -> WRITTEN.findAll(text).lastOrNull()?.takeIf { it.range.last == text.lastIndex }?.let { text.length - it.groupValues[2].length }
    }

    override fun filter(text: AnnotatedString): TransformedText {
        val out = AnnotatedString.Builder(text)
        if (written) for (found in WRITTEN.findAll(text.text)) {
            // The unit ends what was found.
            val unit = found.groupValues[2]
            val end = found.range.last + 1
            out.addStyle(SpanStyle(color = quiet, fontSize = if (unit.first().isLetter()) size else TextUnit.Unspecified), end - unit.length, end)
        }
        if (suffix.isEmpty() || text.isEmpty()) return TransformedText(out.toAnnotatedString(), OffsetMapping.Identity)
        val worded = suffix.first().isLetter()
        // A narrow gap before a word; °, % and × stand against the number.
        if (worded) out.addStyle(SpanStyle(letterSpacing = size * 0.13f), text.length - 1, text.length)
        out.append(suffix)
        out.addStyle(SpanStyle(color = quiet, fontSize = if (worded) size else TextUnit.Unspecified), text.length, text.length + suffix.length)
        return TransformedText(out.toAnnotatedString(), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(text.length)
        })
    }

    companion object {
        /** A number with its unit after it, that the second group. */
        val WRITTEN = Regex("([0-9.,]) ?(mm|cm|m|km|µm|in|ft|pt|deg|rad|s|ms|Hz|kHz|kg|g|dB|px|°|%|×)(?![\\p{L}\\p{N}²³/])")
    }
}

/**
 * Draws [whole] on one line. Without room for it the unit, from [unitAt] on, goes where the number is then whole. Where even
 * that is not, the number is cut and its unit stays behind it. In next to no room the number has all of it.
 */
internal fun Modifier.numberDrawn(lines: Lines, whole: AnnotatedString, unitAt: Int?, ink: Color, style: TextStyle, onCut: (Boolean) -> Unit): Modifier = layout { measurable, constraints ->
    val line = lines.of(whole, style, this)
    val high = constraints.constrainHeight(line.size.height)
    // Asked how wide it would be, as beside others that share a row, it says its text's width.
    val width = if (constraints.hasBoundedWidth) constraints.constrainWidth(maxOf(line.size.width, constraints.minWidth)) else maxOf(line.size.width, constraints.minWidth)
    if (constraints.hasBoundedWidth) onCut(line.size.width > width)
    val placed = measurable.measure(Constraints.fixed(width, high))
    layout(width, high) { placed.place(0, 0) }
}.drawBehind {
    val room = size.width.toInt()
    if (room <= 0 || size.height <= 0f) return@drawBehind
    fun draw(line: TextLayoutResult, left: Float, top: Float) = drawText(line, ink, Offset(left, top))
    fun middle(line: TextLayoutResult) = ((size.height - line.size.height) / 2).roundToInt().toFloat()
    fun start(width: Int) = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
    val line = lines.of(whole, style, this)
    // The last resort of a field that has no more room to get: the number whole, without its unit.
    val bare = if (unitAt == null || line.size.width <= room) null else lines.of(whole.subSequence(0, unitAt).trimmed(), style, this).takeIf { it.size.width <= room }
    if (bare != null) return@drawBehind draw(bare, start(bare.size.width), middle(bare))
    val unit = if (unitAt == null || line.size.width <= room) null else lines.of(whole.subSequence(unitAt, whole.length), style, this)
    val gap = 1.dp.roundToPx()
    val left = if (unit == null) room else room - unit.size.width - gap
    if (unit == null || unitAt == null || left < LEAST_NUMBER.roundToPx()) {
        val shown = if (line.size.width <= room) line else lines.of(if (unitAt == null) whole else whole.subSequence(0, unitAt).trimmed(), style, this, room)
        draw(shown, start(shown.size.width), middle(shown))
    } else {
        // Cut by hand: a line that is cut to a room is as wide as that, past its dots.
        val digits = whole.text.substring(0, unitAt).trimEnd()
        val number = (digits.length downTo 1).firstNotNullOfOrNull { kept -> lines.of(AnnotatedString(digits.take(kept) + if (kept < digits.length) "…" else ""), style, this).takeIf { it.size.width <= left } }
            ?: lines.of(AnnotatedString("…"), style, this)
        val from = start(number.size.width + gap + unit.size.width)
        draw(number, from, middle(number))
        draw(unit, from + number.size.width + gap, middle(number) + number.firstBaseline - unit.firstBaseline)
    }
}

private fun AnnotatedString.trimmed(): AnnotatedString = subSequence(0, text.trimEnd().length)

/** A digit and the ellipsis after it. */
private val LEAST_NUMBER = 18.dp

/** Calls [then] once [value] has stood still for [wait] ms: what follows typing does so a little behind it. */
@Composable
internal fun AfterRest(value: String?, wait: Long = 300, then: (String) -> Unit) {
    val now by rememberUpdatedState(then)
    LaunchedEffect(value) {
        if (value == null) return@LaunchedEffect
        delay(wait)
        now(value)
    }
}

/** What [suggest] offers for the text as it is typed, from its first letter; nothing while it stands as it was. */
@Composable
internal fun rememberSuggestions(typing: Typing, suggest: ((String) -> List<Suggestion>)?, firstLit: Boolean = false, onTake: (Suggestion) -> Unit): Suggestions {
    val take by rememberUpdatedState(onTake)
    val offered = remember(typing) { Suggestions(firstLit) { take(it) } }
    val text = typing.field.text
    val open = typing.focused && (typing.typed || typing.touched) && text.isNotEmpty()
    LaunchedEffect(open, text) { if (open && suggest != null) offered.offer(text, suggest(text)) else offered.close() }
    return offered
}

/** The scrolling of a text in one line that keeps the caret in sight, and lies at its start as the keyboard leaves. */
@Composable
private fun rememberCaretScroll(typing: Typing, layout: () -> TextLayoutResult?, drawnAt: (Int) -> Int): ScrollState {
    val scroll = rememberScrollState()
    val drawn by rememberUpdatedState(drawnAt)
    LaunchedEffect(scroll) {
        snapshotFlow {
            val laid = layout()
            val caret = typing.field.selection.end
            val at = if (!typing.focused || laid == null) 0 else laid.getCursorRect(drawn(caret).coerceIn(0, laid.layoutInput.text.length)).center.x.roundToInt()
            // How far it can go is known only once it is laid out.
            Triple(at, scroll.maxValue, scroll.viewportSize)
        }.collect { (at, most, wide) ->
            val to = (if (at < scroll.value) at else maxOf(scroll.value, at + 2 - wide)).coerceIn(0, most)
            if (wide > 0 && to != scroll.value) scroll.scrollTo(to)
        }
    }
    return scroll
}

/**
 * Within a [horizontalScroll]: as wide as [text] in one line and the caret behind it, or as the room there is. By itself a text
 * field with no end to its room takes that of ten letters, however short its text, and scrolls that off in a narrow field.
 */
@Composable
private fun asWideAsText(text: AnnotatedString, style: TextStyle): Modifier {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val density = LocalDensity.current
    val wide = remember(text, style, density, measurer) { if (text.isEmpty()) 0 else measurer.measure(text, style, softWrap = false, maxLines = 1).size.width }
    return Modifier.layout { measurable, room ->
        // Where it is too long, there is room for the caret behind its last letter too.
        val across = if (wide <= room.minWidth) room.minWidth else wide + 3.dp.roundToPx()
        val placed = measurable.measure(room.copy(minWidth = across, maxWidth = across))
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
}

/** What is offered for the word at the caret, and where in the text that stands. */
@Stable
internal class CaretOffers(private val typing: Typing) {
    val offered = Suggestions(firstLit = true) { taken -> these.firstOrNull { it.offer === taken }?.let(::take) }
    private var these: List<CaretOffer> = emptyList()
    var from by mutableStateOf(0)
        private set

    /** The text they were closed at by Escape: they stay closed until another letter is typed. */
    private var closedAt: String? = null

    fun offer(text: String, offers: List<CaretOffer>) {
        val good = offers.filter { it.replaces.first in 0..text.length && it.replaces.last < text.length }
        if (good.isEmpty() || closedAt == text) return close()
        closedAt = null
        these = good
        from = good.first().replaces.first
        offered.offer(text.substring(good.first().replaces), good.map { it.offer })
        // Those that stay as they were shown are the ones taken.
        if (offered.shown.isNotEmpty() && offered.shown.first() !== good.first().offer) these = good.mapIndexed { at, it -> CaretOffer(offered.shown[at], it.replaces, it.text) }
    }

    fun close() = offered.close()

    fun keyed(event: KeyEvent): Boolean {
        if (offered.shown.isNotEmpty() && event.key == Key.Escape) closedAt = typing.field.text
        return offered.keyed(event)
    }

    private fun take(offer: CaretOffer) {
        val text = typing.field.text
        if (offer.replaces.last >= text.length) return
        val end = offer.replaces.last + 1 + if (offer.text.endsWith(' ') && text.getOrNull(offer.replaces.last + 1) == ' ') 1 else 0
        typing.put(TextFieldValue(text.replaceRange(offer.replaces.first, end, offer.text), TextRange(offer.replaces.first + offer.text.length)))
    }
}

/** What [suggest] offers for the word at the caret, once something was typed. */
@Composable
internal fun rememberCaretOffers(typing: Typing, suggest: ((String, Int) -> List<CaretOffer>)?): CaretOffers {
    val offers = remember(typing) { CaretOffers(typing) }
    if (suggest == null) return offers
    val text = typing.field.text
    val caret = typing.field.selection.takeIf { it.collapsed && typing.focused && typing.field.composition == null }?.end
    // Not as the caret only comes there.
    val entered = remember(typing.focused) { text }
    LaunchedEffect(text, caret, typing.focused) { if (caret != null && text != entered) offers.offer(text, suggest(text, caret)) else offers.close() }
    return offers
}

/** The [offers] under the word they are for, in the box of its text as [layout] has it. */
@Composable
private fun CaretOffersPopup(offers: CaretOffers, layout: TextLayoutResult?, drawnAt: (Int) -> Int) {
    if (layout == null || offers.offered.shown.isEmpty()) return
    val at = layout.getCursorRect(drawnAt(offers.from).coerceIn(0, layout.layoutInput.text.length))
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    val word = IntRect(at.left.roundToInt(), at.top.roundToInt(), at.left.roundToInt() + 1, at.bottom.roundToInt())
    SuggestionPopup(offers.offered, place = remember(word, gap) {
        val under = Beside(Side.Below, Along.Start, gap)
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
                under.calculatePosition(word.translate(anchorBounds.topLeft), windowSize, layoutDirection, popupContentSize)
        }
    })
}

/**
 * This text after an edit that turned [before] into [after]: [after] itself, unless this is another text than [before] or
 * has another part of it chosen. What was typed or pasted then goes in place of what is chosen here.
 */
internal fun TextFieldValue.edited(before: TextFieldValue, after: TextFieldValue): TextFieldValue {
    if (text == before.text && selection == before.selection || after.text == before.text || after.composition != null) return after
    val from = before.selection.min
    val rest = before.text.length - before.selection.max
    val put = after.text.length - rest - from
    if (put < 1 || !after.text.startsWith(before.text.take(from)) || !after.text.endsWith(before.text.takeLast(rest))) return after
    return TextFieldValue(text.replaceRange(selection.min, selection.max, after.text.substring(from, from + put)), TextRange(selection.min + put))
}
