package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupPositionProvider

/** One of the things that lie over each other under a press, as the list of a [HeldPress] has it: drawn as its row in the program's own tree is. */
@Stable
public class UnderPress(
    public val name: String,
    public val icon: ImageVector? = null,
    /** A colour the icon has of its own, as an operation's. */
    public val iconColor: Color = Color.Unspecified,
    /** Quieter words after its name, as what type of thing it is. */
    public val detail: String = "",
    /** Lights it in the view, through whatever lies over it, as its row is pointed at, and puts it out again. */
    public val light: (on: Boolean) -> Unit = {},
    /** Chooses exactly it; [adds] with Shift, Ctrl or Command, which adds it to what is chosen or takes it away. */
    public val choose: (adds: Boolean) -> Unit,
)

/**
 * A press held still over a view: the list of all that lies under it, to choose one thing through the others. [heldPress]
 * hears the press and [HeldList] draws the list. A program that hears its presses itself calls [open] and [close].
 */
@Stable
public class HeldPress {
    /** Where the list is open, in the view; null while it is closed. A view lights nothing under the pointer meanwhile. */
    public var at: Offset? by mutableStateOf(null)
        private set

    /** What lies there, the one that a press chooses first. */
    public var things: List<UnderPress> by mutableStateOf(emptyList())
        private set

    /** The one the list points at. */
    public var lit: UnderPress? by mutableStateOf(null)
        private set

    /** Whether the list says what the press itself is, as while a tool waits for a thing: letting go then does nothing. */
    public var chooses: Boolean by mutableStateOf(false)
        private set

    /** Whether the press is still down. The list leaves the keyboard and the pointer to the view until [letGo], so that a drag can go on. */
    internal var pressed: Boolean by mutableStateOf(false)
        private set

    internal var view: LayoutCoordinates? = null

    /**
     * Opens the list of [things] [at] a place of the view, the one that a press chooses first. None opens nothing, which is
     * what comes back. While the press is still [pressed], the view goes on hearing it, and the program tells of its end by [letGo].
     */
    public fun open(at: Offset, things: List<UnderPress>, chooses: Boolean = false, pressed: Boolean = false): Boolean {
        close()
        if (things.isEmpty()) return false
        this.things = things
        this.chooses = chooses
        this.pressed = pressed
        this.at = at
        return true
    }

    /** The press that opened the list has ended: it takes the keyboard, and a press beside it closes it. */
    public fun letGo() {
        pressed = false
    }

    public fun close() {
        light(null)
        at = null
        things = emptyList()
        chooses = false
        pressed = false
    }

    internal fun light(thing: UnderPress?) {
        if (thing === lit) return
        lit?.light?.invoke(false)
        lit = thing
        thing?.light?.invoke(true)
    }
}

/**
 * Opens the list of [held] once the main button, or a finger, has been held still for [after] ms: of what [under] gives for
 * that place, the one that a press chooses first. Nothing there opens nothing, so [under] is empty over a handle.
 *
 * It stands after the view's own gestures in the chain, whose press, drag and box go on as ever: it takes nothing from
 * them, and a press let go where it came down is still a click, with the list open. One that goes on to drag closes the
 * list. Only while the program [chooses] what the press is does it take the letting go. Where a finger that rests
 * opens the view's menu instead, [touch] is false.
 */
@Composable
public fun Modifier.heldPress(
    held: HeldPress,
    after: Long = DittoMotion.HOLD,
    touch: Boolean = true,
    chooses: () -> Boolean = { false },
    under: (at: Offset) -> List<UnderPress>,
): Modifier {
    val lies by rememberUpdatedState(under)
    val asks by rememberUpdatedState(chooses)
    return onPlaced { held.view = it }.pointerInput(held, after, touch) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val finger = down.type == PointerType.Touch
            if (if (finger) !touch else down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            val slop = if (finger) viewConfiguration.touchSlop else STILL.toPx()
            var last = down.uptimeMillis
            var waits = true
            try {
                while (true) {
                    val event = if (waits) nextOrHeld(down, last, after) else awaitPointerEvent()
                    if (event == null) {
                        waits = false
                        if (!held.open(down.position, lies(down.position), asks(), pressed = true)) return@awaitEachGesture
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    val goes = change == null || change.isConsumed || event.changes.count { it.pressed } > 1 || event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed ||
                        (change.position - down.position).getDistance() > slop
                    if (goes) {
                        if (!waits) held.close()
                        return@awaitEachGesture
                    }
                    last = change.uptimeMillis
                    if (!change.pressed) {
                        if (!waits && held.chooses) change.consume()
                        return@awaitEachGesture
                    }
                }
            } finally {
                if (!waits) held.letGo()
            }
        }
    }
}

/** The next event of the press that began at [down] and was heard of at [last], or null once it was held for [after] ms. */
internal suspend fun AwaitPointerEventScope.nextOrHeld(down: PointerInputChange, last: Long, after: Long, pass: PointerEventPass = PointerEventPass.Main): PointerEvent? =
    withTimeoutOrNull((after - (last - down.uptimeMillis)).coerceAtLeast(1)) { awaitPointerEvent(pass) }

/**
 * The list of a [held] press, a [Menu] at the pointer: a row pointed at lights its thing, one chosen chooses exactly that,
 * and Escape or a press beside it closes it. It stands in the same box as the view. Things of one name are numbered.
 */
@Composable
public fun HeldList(held: HeldPress) {
    DisposableEffect(held) { onDispose { held.close() } }
    val at = held.at ?: return
    val things = held.things
    val window = LocalWindowInfo.current
    val names = remember(things) { numbered(things.map { it.name to it.detail }) }
    // A window that isn't Java's says nothing of the keys it holds, so the list hears them with the press or key that chooses.
    val heard = remember(things) { HeardKeys() }
    val entries = things.mapIndexed { index, thing ->
        MenuItem(names[index], thing.icon, iconColor = thing.iconColor, detail = thing.detail, onLit = { held.light(thing) }) { thing.choose(heard.adds || window.keyboardModifiers.addsToChoice) }
    }
    Layer(remember(held, at) { Under(held, at) }, { held.close() }, focusable = !held.pressed) {
        Box(heard.hears) {
            FocusedMenu(entries, { held.close() }, 200.dp, Int.MAX_VALUE, through = false, letters = null, tag = null, opened = emptyList(), ticksStay = false, takes = !held.pressed) { held.close() }
        }
    }
}

/** Whether the last press or key in a list came with a key that adds to what is chosen. */
private class HeardKeys {
    var adds = false
        private set

    val hears = Modifier.onPreviewKeyEvent { event ->
        adds = event.isShiftPressed || event.isCtrlPressed || event.isMetaPressed
        false
    }.pointerInput(this) {
        awaitPointerEventScope {
            while (true) adds = awaitPointerEvent(PointerEventPass.Initial).keyboardModifiers.addsToChoice
        }
    }
}

/** The names of [things] with a number behind each that reads as another does: "Face 1", "Face 2". */
internal fun numbered(things: List<Pair<String, String>>): List<String> {
    val counts = things.groupingBy { it }.eachCount()
    val seen = HashMap<Pair<String, String>, Int>()
    return things.map { thing ->
        if (counts.getValue(thing) == 1) return@map thing.first
        val number = (seen[thing] ?: 0) + 1
        seen[thing] = number
        "${thing.first} $number"
    }
}

/** Whether a press with these keys adds to what is chosen. */
internal val PointerKeyboardModifiers.addsToChoice: Boolean get() = isShiftPressed || isCtrlPressed || isMetaPressed

/** [at] a place of the view that heard the press, or of the box the list stands in where the program heard it itself. */
private class Under(private val held: HeldPress, private val at: Offset) : PopupPositionProvider, AtPlace {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val view = held.view?.takeIf { it.isAttached }
        return if (view != null) AtPoint(view.localToWindow(at).round()).calculatePosition(IntRect.Zero, windowSize, layoutDirection, popupContentSize)
        else AtPoint(at.round()).calculatePosition(anchorBounds, windowSize, layoutDirection, popupContentSize)
    }
}

/** How far a mouse may stray and still be held still. */
private val STILL = 4.dp
