package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * The symbols a [Field] or [TextArea] offers ([FieldCaret]), as an emoji picker does: rows of small pictures under the field,
 * behind the smiley at its end that [name] says. One picked goes in at the caret, and the popup stays for the next. The
 * keyboard stays in the field, so typing goes on; Down goes into the rows, and Escape or a press elsewhere closes them.
 * [Pick.about] stands after its name in a symbol's tooltip, as what to type for it.
 *
 * With [apart] each is a word, with a space from one beside it. A field that mostly holds symbols, as a cost, has [onPress]:
 * a press in its text opens them too. In other fields very many symbols come with a search, which then has the keyboard.
 */
@Stable
public class SymbolPicks(
    public val name: String,
    public val apart: Boolean = false,
    public val onPress: Boolean = false,
    /** Made as they are first shown. */
    groups: () -> List<PickGroup<String>>,
) {
    internal val groups: List<PickGroup<String>> by lazy { groups().filter { it.picks.isNotEmpty() } }
    internal val searched: Boolean get() = !onPress && groups.sumOf { it.picks.size } > MOST_WITHOUT_SEARCH
}

/** The popup of a field's [picks], whose keys the field hears. */
@Stable
internal class PicksPopup(val picks: SymbolPicks, private val caret: FieldCaret) {
    var open by mutableStateOf(false)
        private set

    /** The one the arrows have come to; none (-1) until they are used, and again once something else is typed. */
    var lit by mutableIntStateOf(-1)

    /** Whether the field offers words for what is typed: they stand in the same place, and come first. */
    var offering by mutableStateOf(false)
    var query by mutableStateOf("")

    val shown: List<PickGroup<String>> get() = if (query.isBlank()) picks.groups else picks.groups.mapNotNull { group ->
        val found = group.picks.mapNotNull { pick -> pick.score(query)?.let { pick to it } }.sortedByDescending { it.second }
        if (found.isEmpty()) null else PickGroup(group.name, found.map { it.first }) to found.first().second
    }.sortedByDescending { it.second }.map { it.first }

    /** Where the field is, and where each symbol stands in the rows. */
    val around = PanelAround()
    val places = mutableMapOf<Int, Rect>()

    /** Where the smiley begins, across the window. */
    var smileyAt = Float.MAX_VALUE

    /** Whether the smiley has the keyboard, as while it is pressed: the field is not left by that. */
    var smileyHeld by mutableStateOf(false)

    /** How many presses began in the field itself, which then says what becomes of the popup. */
    var pressesHere = 0

    /** Whether its search has the keyboard, and not the field. */
    val searching: Boolean get() = open && picks.searched

    fun show(byKeys: Boolean) {
        // Only the smiley comes here with the keyboard elsewhere.
        caret.typing?.goOn()
        query = ""
        lit = if (byKeys && !picks.searched) 0 else -1
        open = true
    }

    fun close() {
        open = false
        lit = -1
    }

    /** Closed by the smiley, whose press takes the keyboard from the text. */
    fun closeToText() {
        close()
        caret.typing?.goOn()
    }

    fun take(pick: Pick<String>) = caret.insert(pick.value, picks.apart)

    /** A key pressed in the field, or in the search: true where it was the popup's. With [opens] Down opens it. */
    fun keyed(event: KeyEvent, opens: Boolean): Boolean {
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed || event.isShiftPressed) return false
        if (!open) return (opens && event.key == Key.DirectionDown).also { if (it) show(byKeys = true) }
        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
        if (event.key == Key.Escape) {
            if (picks.searched && query.isNotEmpty()) return false
            close()
            return true
        }
        if (lit < 0) {
            if (event.key != Key.DirectionDown || !opens) return false
            lit = 0
            return true
        }
        when (event.key) {
            Key.DirectionLeft -> if (lit - 1 in places) lit--
            Key.DirectionRight -> if (lit + 1 in places) lit++
            Key.DirectionDown -> lit = beyond(down = true) ?: lit
            // Up from the first row goes back to the text.
            Key.DirectionUp -> lit = beyond(down = false) ?: -1
            else -> {
                if (enter) shown.flatMap { it.picks }.getOrNull(lit)?.let(::take)
                else if (!picks.searched) lit = -1
                return enter
            }
        }
        return true
    }

    /** The symbol in the next row [down] or up that is nearest to the lit one; null past the last. */
    private fun beyond(down: Boolean): Int? {
        val here = places[lit] ?: return null
        val rows = places.filter { (_, at) -> if (down) at.top >= here.bottom - 1 else at.bottom <= here.top + 1 }
        val next = (if (down) rows.minOfOrNull { it.value.top } else rows.maxOfOrNull { it.value.top }) ?: return null
        return rows.filter { abs(it.value.top - next) < 1 }.minByOrNull { abs(it.value.center.x - here.center.x) }?.key
    }
}

/**
 * The field itself, which tells its popup where it stands and what is pressed in it. All of it but the smiley is the text's,
 * its edges too: a press there has the keyboard come, and opens the symbols of a field that mostly holds them.
 */
internal fun Modifier.offersPicks(caret: FieldCaret?, enabled: Boolean): Modifier {
    val popup = caret?.popup ?: return this
    return tellsWhere(popup.around).pointerInput(popup, enabled) {
        awaitPointerEventScope {
            while (true) {
                val press = awaitPointerEvent(PointerEventPass.Initial)
                if (press.type != PointerEventType.Press) continue
                popup.pressesHere++
                val at = press.changes.first()
                val left = at.type != PointerType.Mouse || press.buttons.isPrimaryPressed
                if (!enabled || !left || at.position.x >= popup.smileyAt - (popup.around.at?.left ?: 0)) continue
                // Once the text has taken the keyboard, with the caret where it was pressed.
                do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
                caret.typing?.goOn()
                if (popup.picks.onPress && !popup.open) popup.show(byKeys = false)
            }
        }
    }
}

/** The smiley at a field's end. */
@Composable
internal fun PicksButton(caret: FieldCaret?, enabled: Boolean) {
    val popup = caret?.popup ?: return
    val mode = LocalInputModeManager.current
    val button = @Composable { FieldButton(DittoIcons.AddReaction, popup.picks.name, size = 16.dp, tint = if (popup.open) Ditto.ink else Ditto.colors.onSurfaceVariant, enabled = enabled) { if (popup.open) popup.closeToText() else popup.show(mode.inputMode == InputMode.Keyboard) } }
    Box(Modifier.onFocusChanged { popup.smileyHeld = it.hasFocus }.onGloballyPositioned { popup.smileyAt = it.positionInWindow().x }.then(if (popup.picks.searched) Modifier.opensMenu() else Modifier)) { button() }
}

/** Under its field, or over it where only there is room, and there for as long as it is open: fewer symbols found don't turn it. */
private class KeepsSide(private val gap: Int) : PopupPositionProvider {
    private var side: Side? = null

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        if (side == null && popupContentSize.height > 0) side = if (anchorBounds.bottom + gap + popupContentSize.height <= windowSize.height || windowSize.height - anchorBounds.bottom >= anchorBounds.top) Side.Below else Side.Above
        return placeBeside(anchorBounds, popupContentSize, windowSize, side ?: Side.Below, Along.End, gap)
    }
}

/** The symbols under the field, or over it where only there is room. */
@Composable
internal fun PicksAtField(caret: FieldCaret?, typing: Typing) {
    val popup = caret?.popup ?: return
    val searched = popup.searching
    LaunchedEffect(typing.focused, popup.smileyHeld) { if (!typing.focused && !popup.smileyHeld && !popup.searching) popup.close() }
    if (!popup.open || popup.offering && !searched) return
    val density = LocalDensity.current
    val gap = with(density) { 4.dp.roundToPx() }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        // The press is heard here before the field hears it. One in the field moves the caret, or is on the smiley, which closes them.
        if (searched) popup.close() else {
            val before = popup.pressesHere
            scope.launch {
                withFrameNanos { }
                if (popup.pressesHere == before) popup.close()
            }
        }
    }
    val window = LocalWindowInfo.current.containerSize.height
    val room = popup.around.at?.takeIf { window > 0 }?.let { with(density) { (maxOf(window - it.bottom, it.top) - gap).toDp() } } ?: HIGH
    Layer(remember(gap) { KeepsSide(gap) }, close, focusable = searched) {
        FloatingContent {
            Column(Modifier.floating(Floating.Menu).width(CELL * COLUMNS + INSET * 2).heightIn(max = minOf(HIGH, room.coerceAtLeast(CELL * 2 + INSET * 2))).padding(INSET)) {
                if (searched) SearchField(popup.query, { popup.query = it; popup.lit = if (it.isBlank()) -1 else 0 }, Ditto.words.search, Modifier.fillMaxWidth().padding(bottom = 4.dp), onKey = { popup.keyed(it, opens = true) }, focused = true, onEscape = { popup.close(); true })
                SymbolRows(popup)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymbolRows(popup: PicksPopup) {
    val groups = popup.shown
    val scroll = rememberScrollState()
    popup.places.keys.retainAll { it < groups.sumOf { group -> group.picks.size } }
    LaunchedEffect(popup.lit) {
        val at = popup.places[popup.lit] ?: return@LaunchedEffect
        val seen = scroll.viewportSize
        if (at.top < scroll.value) scroll.animateScrollTo(at.top.toInt()) else if (at.bottom > scroll.value + seen) scroll.animateScrollTo((at.bottom - seen).toInt())
    }
    if (groups.isEmpty()) Text(Ditto.words.nothingByThatName, Modifier.padding(8.dp), color = Ditto.colors.onSurfaceVariant)
    ScrollHints(scroll) {
        // None of them takes the keyboard from the field.
        Column(Modifier.verticalScroll(scroll).focusProperties { canFocus = false }) {
            var before = 0
            for (group in groups) {
                val first = before
                before += group.picks.size
                if (group.name.isNotEmpty() && popup.picks.groups.size > 1) Text(group.name, Modifier.padding(start = 6.dp, top = 2.dp).semantics { heading() }, Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                var top by remember { mutableIntStateOf(0) }
                FlowRow(Modifier.onPlaced { top = it.boundsInParent().top.toInt() }) {
                    group.picks.forEachIndexed { at, pick ->
                        SymbolCell(pick, first + at == popup.lit, Modifier.onPlaced { popup.places[first + at] = it.boundsInParent().translate(0f, top.toFloat()) }) { popup.take(pick) }
                    }
                }
            }
        }
    }
}

/** One symbol, as wide as its picture asks for: a keyword's badge is wider than a letter. */
@Composable
private fun SymbolCell(pick: Pick<String>, lit: Boolean, modifier: Modifier, onPress: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val high = if (Ditto.touch) 40.dp else CELL
    Tooltip(if (pick.about.isEmpty() || pick.about.equals(pick.name, ignoreCase = true)) pick.name else "${pick.name}  ${pick.about}", modifier) {
        Box(
            Modifier.sizeIn(minWidth = high, minHeight = high, maxHeight = high).background(if (lit) Ditto.colors.secondaryContainer else Color.Transparent, shape)
                .semantics { contentDescription = pick.name }.pressable(shape, onClick = onPress).padding(horizontal = 4.dp),
            Alignment.Center,
        ) { Box(Modifier.heightIn(max = PICTURE), Alignment.Center) { pick.picture() } }
    }
}

/** More than this take a search to find one among. */
private const val MOST_WITHOUT_SEARCH = 40
private const val COLUMNS = 8
private val CELL = 32.dp
private val INSET = 6.dp
private val PICTURE = 22.dp
private val HIGH = 264.dp
