package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusTargetModifierNode
import androidx.compose.ui.focus.Focusability
import androidx.compose.ui.focus.getFocusedRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo

/** One [PanelArea], as [ViewPanels] knows it. */
internal class ViewPanelArea(val places: PanelPlaces) {
    /** The panels given to it now. */
    var given: Set<String> = emptySet()
    var room: LayoutCoordinates? = null
    var hasFocus = false

    /** What takes the keyboard into each panel, by the first key of its slot, while it is drawn. */
    val doors = mutableMapOf<String, Door>()

    /** The sides whose panels show, with each one's door, from the top. */
    fun doors(side: Edge): List<Door> = if (places.hidden) emptyList() else places.slots.filter { it.side == side }.sortedBy { it.low }.mapNotNull { slot -> slot.keys.firstOrNull { it in given }?.let(doors::get) }

    class Door {
        val requester = FocusRequester()
        var hasFocus = false
    }
}

/**
 * The floating panels over a program's views, each [PanelArea] within an [AroundView] among them, for the keys that are
 * about all of them: Tab, which hides them while the view has the keyboard and shows them again, and F6, which goes round
 * the window's areas. A program on the ditto frame has one from it and does nothing.
 */
@Stable
public class ViewPanels {
    internal val areas = mutableListOf<ViewPanelArea>()

    internal var around: AroundNode? = null

    /** The areas whose view has the keyboard: what has it fills most of the area, as no field or button does; or nothing round the views has it. */
    private fun ofView(): List<ViewPanelArea> {
        if (areas.any { it.hasFocus }) return emptyList()
        val around = around?.takeIf { it.isAttached } ?: return emptyList()
        val focused = around.focused
        return areas.filter { area ->
            val room = area.room?.takeIf { it.isAttached } ?: return@filter false
            if (focused == null) return@filter true
            val at = around.requireLayoutCoordinates().localBoundingBoxOf(room, clipBounds = false)
            minOf(at.right, focused.right) - maxOf(at.left, focused.left) >= at.width / 2 && minOf(at.bottom, focused.bottom) - maxOf(at.top, focused.top) >= at.height / 2
        }
    }

    /** Those of them that have panels to hide or show. */
    private fun turned(): List<ViewPanelArea> = ofView().filter { area -> area.places.slots.any { slot -> slot.keys.any { it in area.given } } }

    /** Whether [hideOrShow] would do anything now. */
    internal val turns: Boolean get() = turned().isNotEmpty()

    /**
     * Hides the panels over the view that has the keyboard, or shows them again. False, with nothing done, where a field, a
     * button or a panel has it, or no panels are there: Tab is then what it always is.
     */
    public fun hideOrShow(): Boolean {
        val areas = turned()
        if (areas.isEmpty()) return false
        val hide = areas.any { !it.places.hidden }
        areas.forEach { it.places.hidden = hide }
        return true
    }

    /** The side of the panel that has the keyboard; null where none has. */
    public val within: Edge? get() = Edge.entries.firstOrNull { side -> areas.any { area -> area.hasFocus && area.doors(side).any { it.hasFocus } } }

    /** Gives the keyboard to the first panel at [side] with something that takes it; false where there is none. */
    public fun enter(side: Edge): Boolean = areas.any { area -> area.doors(side).any { it.requester.requestFocus(FocusDirection.Enter) } }
}

/** The [ViewPanels] of the [AroundView] round this; null where there is none. */
public val LocalViewPanels: ProvidableCompositionLocal<ViewPanels?> = staticCompositionLocalOf { null }

/**
 * Round a program's views and the panels over them: [panels] knows every [PanelArea] in [content]. [onTab] has Tab hide and
 * show them from here; a frame that gives that to a key the person can change leaves it out and calls [ViewPanels.hideOrShow].
 */
@Composable
public fun AroundView(modifier: Modifier = Modifier, panels: ViewPanels = remember { ViewPanels() }, onTab: Boolean = true, content: @Composable () -> Unit) {
    val repeats = remember { booleanArrayOf(false) }
    CompositionLocalProvider(LocalViewPanels provides panels) {
        Box(
            modifier.then(
                if (!onTab) Modifier else Modifier.pointerInput(Unit) {
                    // Its letting go may have gone elsewhere: a press here begins anew.
                    awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) TabHeld.letGo() }
                }.onPreviewKeyEvent {
                    repeats[0] = TabHeld.hears(it)
                    false
                }.onKeyEvent { event ->
                    event.key == Key.Tab && event.type == KeyEventType.KeyDown && !event.isShiftPressed && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed &&
                        // Held down, it turns them over once, and one held since a field not at all: it stays the view's all the while.
                        if (repeats[0]) panels.turns else panels.hideOrShow()
                },
            ).then(AroundElement(panels)),
            propagateMinConstraints = true,
        ) { content() }
    }
}

/**
 * Whether Tab is held down, as the fields and the views hear it: its press repeats while it is, and the keyboard may have gone
 * from one to the other since. Only the interface's thread asks.
 */
internal object TabHeld {
    private var down = false
    private var repeated = false

    /**
     * The press of Tab heard last, by itself: two repeats may well equal each other. No other key is kept, as hearing one twice
     * changes nothing: on the web an event holds the element it was typed into, and that one's whole document.
     */
    private var last: Any? = null

    /** Hears any key; true where it is a repeat of Tab's press. The same event may come by a view and then a field in it. */
    fun hears(event: KeyEvent): Boolean {
        if (last != null && event.nativeKeyEvent === last) return repeated
        val tab = event.key == Key.Tab
        last = event.nativeKeyEvent.takeIf { tab && event.type == KeyEventType.KeyDown }
        repeated = tab && down && event.type == KeyEventType.KeyDown
        if (event.type == KeyEventType.KeyDown) down = tab
        else if (tab && event.type == KeyEventType.KeyUp) down = false
        return repeated
    }

    fun letGo() {
        down = false
        last = null
    }
}

/** Finds what has the keyboard round the views, and never has it itself. */
internal class AroundNode(var panels: ViewPanels) : DelegatingNode() {
    private val target = delegate(FocusTargetModifierNode(Focusability.Never))

    /** Where that lies, in this node's own place; null while nothing in it has the keyboard. */
    val focused: Rect? get() = target.getFocusedRect()

    override fun onAttach() {
        panels.around = this
    }

    override fun onDetach() {
        if (panels.around === this) panels.around = null
    }
}

private data class AroundElement(private val panels: ViewPanels) : ModifierNodeElement<AroundNode>() {
    override fun create() = AroundNode(panels)

    override fun update(node: AroundNode) {
        node.onDetach()
        node.panels = panels
        node.onAttach()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "aroundViews"
    }
}
