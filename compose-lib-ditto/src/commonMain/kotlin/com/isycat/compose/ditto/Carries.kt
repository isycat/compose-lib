package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt

/** A place that things carried inside the program can be let go in. */
internal interface CarryPlace {
    /** Where it is, once it has been placed. */
    val room: LayoutCoordinates?

    fun holds(inWindow: Offset): Boolean

    /** Whether [thing] is any of its business; it is then shown where that would go, and [refused] says why it cannot. */
    fun over(thing: Any, inWindow: Offset): Boolean
    val refused: String?

    fun leave()

    /** Let go where it was last [over]: whether it was taken. */
    fun drop(thing: Any): Boolean
}

/** What is carried from one part of a window into another: between lists, or from a grid of elements into a list or a view. */
internal class Carries {
    private val places = mutableListOf<CarryPlace>()
    private var under: CarryPlace? = null

    fun add(place: CarryPlace) {
        places += place
    }

    /** What lies over other places, as a panel does over a view: those are not let go in through it, but for what is in it. */
    val covers = mutableListOf<() -> LayoutCoordinates?>()

    private fun covered(place: CarryPlace, inWindow: Offset): Boolean = covers.any { cover ->
        val over = cover()?.takeIf { it.isAttached && it.boundsInWindow().contains(inWindow) } ?: return@any false
        generateSequence(place.room) { it.parentCoordinates }.none { it === over }
    }

    fun remove(place: CarryPlace) {
        places -= place
        if (under == place) under = null
    }

    /** Whether a place other than [from] has [thing] over it now. The last placed goes first, as it lies on the others. */
    fun over(thing: Any, inWindow: Offset, from: CarryPlace? = null): Boolean {
        val next = places.lastOrNull { it !== from && it.holds(inWindow) && !covered(it, inWindow) && it.over(thing, inWindow) }
        if (next !== under) under?.leave()
        under = next
        return next != null
    }

    val refused: String? get() = under?.refused

    fun drop(thing: Any): Boolean {
        val at = under ?: return false
        under = null
        return at.drop(thing).also { at.leave() }
    }

    fun leave() {
        under?.leave()
        under = null
    }
}

internal val LocalCarries: ProvidableCompositionLocal<Carries> = staticCompositionLocalOf { Carries() }

/**
 * What a list does with things carried to it from elsewhere in the window: rows of another list, which come as the `List` of
 * their keys, or what a [Carriable] holds. [takes] says which are its business, [refuses] why one cannot go somewhere, and
 * [onDrop] hears one let go.
 */
public class Takes<K> private constructor(
    public val takes: (thing: Any) -> Boolean,
    public val refuses: (thing: Any, Drop<K>) -> String?,
    public val onDrop: (thing: Any, Drop<K>) -> Unit,
    internal val refusesAt: (thing: Any, Drop<K>, inWindow: Offset) -> String?,
    internal val dropsAt: (thing: Any, Drop<K>, inWindow: Offset) -> Unit,
    internal val leaves: () -> Unit,
) {
    public constructor(takes: (thing: Any) -> Boolean = { true }, refuses: (thing: Any, Drop<K>) -> String? = { _, _ -> null }, onDrop: (thing: Any, Drop<K>) -> Unit) :
        this(takes, refuses, onDrop, { thing, drop, _ -> refuses(thing, drop) }, { thing, drop, _ -> onDrop(thing, drop) }, {})

    /** [refuses] and [onDrop] are also told where in the window the pointer is, for a row that has places of its own in it. */
    public constructor(takes: (thing: Any) -> Boolean = { true }, refuses: (thing: Any, Drop<K>, inWindow: Offset) -> String? = { _, _, _ -> null }, onDrop: (thing: Any, Drop<K>, inWindow: Offset) -> Unit) :
        this(takes, { thing, drop -> refuses(thing, drop, Offset.Unspecified) }, { thing, drop -> onDrop(thing, drop, Offset.Unspecified) }, refuses, onDrop, {})

    /** [onLeave] hears that nothing is over the list any more, once something was: it went elsewhere, was taken back, or was let go here, after [onDrop]. */
    public constructor(takes: (thing: Any) -> Boolean = { true }, refuses: (thing: Any, Drop<K>) -> String? = { _, _ -> null }, onLeave: () -> Unit, onDrop: (thing: Any, Drop<K>) -> Unit) :
        this(takes, refuses, onDrop, { thing, drop, _ -> refuses(thing, drop) }, { thing, drop, _ -> onDrop(thing, drop) }, onLeave)

    /** Both: told where in the window the pointer is, and that it left, as for a row that marks a place of its own in it. */
    public constructor(takes: (thing: Any) -> Boolean = { true }, refuses: (thing: Any, Drop<K>, inWindow: Offset) -> String? = { _, _, _ -> null }, onLeave: () -> Unit, onDrop: (thing: Any, Drop<K>, inWindow: Offset) -> Unit) :
        this(takes, { thing, drop -> refuses(thing, drop, Offset.Unspecified) }, { thing, drop -> onDrop(thing, drop, Offset.Unspecified) }, refuses, onDrop, onLeave)
}

/**
 * [content] that can be dragged out, as an element from a grid onto a canvas or into a tree: lifted once it has gone 8, by
 * touch once held 280 ms, and drawn as [face] at the pointer. What takes it is a list with [Takes], or [takesCarried].
 */
@Composable
public fun Carriable(thing: Any, modifier: Modifier = Modifier, face: @Composable () -> Unit, content: @Composable () -> Unit): Unit = Carriable(thing, modifier, bare = false, face, content)

/** [bare], the [face] brings its own ground. */
@Composable
internal fun Carriable(thing: Any, modifier: Modifier, bare: Boolean, face: @Composable () -> Unit, content: @Composable () -> Unit) {
    val carries = LocalCarries.current
    val escapes = LocalEscapes.current
    val held by rememberUpdatedState(thing)
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var at by remember { mutableStateOf<Offset?>(null) }
    var refused by remember { mutableStateOf<String?>(null) }
    Box(
        modifier.onGloballyPositioned { place = it }.pointerInput(Unit) {
            carries(escapes, within = true, { by, press ->
                at = press + by
                place?.takeIf { it.isAttached }?.let { carries.over(held, it.localToWindow(press + by)) }
                refused = carries.refused
            }, rests = true) { kept ->
                at = null
                refused = null
                if (kept) carries.drop(held) else carries.leave()
            }
        }.then(if (at != null) Modifier.alpha(0.38f) else Modifier),
        propagateMinConstraints = true,
    ) {
        content()
        at?.let {
            Popup(Alignment.TopStart, IntOffset(it.x.roundToInt() + 8, it.y.roundToInt() + 8), properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                InTheAir(refused, bare, face)
            }
        }
    }
}

/** What is drawn at the pointer of a thing that is carried: its [face], and under it why it cannot go where it is. */
@Composable
private fun InTheAir(refused: String?, bare: Boolean, face: @Composable () -> Unit) {
    Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
        val shape = RoundedCornerShape(8.dp)
        Box(if (bare) Modifier else Modifier.outerShadow(Elevation.Popup, shape).clip(shape).background(Ditto.colors.surfaceHighest)) { face() }
        if (!refused.isNullOrEmpty()) Box(Modifier.padding(start = 12.dp)) { TooltipBody(refused, emptyList()) }
    }
}

/** What a thing that is carried says of itself, on a ground of its own: its [icon], and where it would go, “Before Counter”. */
@Composable
public fun CarriedLabel(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FloatingContent {
            if (icon != null) Icon(icon, null, size = 14.dp, tint = Ditto.colors.onSurface)
            Text(text, style = Ditto.type.small)
        }
    }
}

/**
 * Something carried by the program itself, for a drag that no [Carriable] can begin, as of an element on a picture that an
 * engine draws and hears the mouse of. The program says where it is with [over], and at the end calls [drop] or, where the drag
 * is taken back, as by Escape, [leave]. Lists with [Takes] and places that [takesCarried] then show and take it as they do
 * what a [Carriable] holds. All of it is called on the interface's thread; places are in the window's own pixels.
 */
@Stable
public class Carry internal constructor(private val carries: Carries) {
    /** What is carried now, or null. */
    public var thing: Any? by mutableStateOf(null)
        private set
    internal var at by mutableStateOf(Offset.Zero)
        private set

    /** Why it cannot go where it is, or null where it can or nothing is under it; empty where there is nothing to say. */
    public var refused: String? by mutableStateOf(null)
        private set

    /** [thing] is at [inWindow] now: whether a part of the window there has to do with it, be it only to refuse it. */
    public fun over(thing: Any, inWindow: Offset): Boolean {
        this.thing = thing
        at = inWindow
        return carries.over(thing, inWindow).also { refused = carries.refused }
    }

    /** Let go where it was last [over]: whether it was taken. */
    public fun drop(): Boolean {
        val held = thing ?: return false
        rest()
        return carries.drop(held)
    }

    /** Taken back, or gone from the window: nothing takes it. */
    public fun leave() {
        if (thing == null) return
        rest()
        carries.leave()
    }

    private fun rest() {
        thing = null
        refused = null
    }
}

/** A [Carry] for as long as this stands; what it still carries then is taken back. */
@Composable
public fun rememberCarry(): Carry {
    val carries = LocalCarries.current
    val carry = remember(carries) { Carry(carries) }
    DisposableEffect(carry) { onDispose { carry.leave() } }
    return carry
}

/** Draws [face] at the pointer while [carry] holds something, above everything, as a [CarriedLabel]; under it, why that cannot go where it is. */
@Composable
public fun CarryFace(carry: Carry, face: @Composable (thing: Any) -> Unit) {
    val thing = carry.thing ?: return
    val away = with(LocalDensity.current) { 8.dp.roundToPx() }
    val at = IntOffset(carry.at.x.roundToInt() + away, carry.at.y.roundToInt() + away)
    val place = remember(at) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = at
        }
    }
    Popup(place, properties = PopupProperties(focusable = false, clippingEnabled = false)) { InTheAir(carry.refused, bare = true) { face(thing) } }
}

/**
 * Takes what is carried from another part of the window, as a canvas does an element: [onOver] hears where it is, in this
 * place, and says whether it can be let go there; [onLeave] that it went elsewhere, and [onDrop] that it was let go.
 */
public fun Modifier.takesCarried(onOver: (thing: Any, at: Offset) -> Boolean, onDrop: (thing: Any, at: Offset) -> Unit, onLeave: () -> Unit = {}): Modifier = takesCarried(onOver, onDrop, onLeave) { _, _ -> null }

/** [takesCarried] that also says why something cannot be let go where it is ([refuses]): that is drawn at the pointer, and nothing is dropped there. */
public fun Modifier.takesCarried(onOver: (thing: Any, at: Offset) -> Boolean, onDrop: (thing: Any, at: Offset) -> Unit, onLeave: () -> Unit = {}, refuses: (thing: Any, at: Offset) -> String?): Modifier = composed {
    val carries = LocalCarries.current
    val overs by rememberUpdatedState(onOver)
    val drops by rememberUpdatedState(onDrop)
    val leaves by rememberUpdatedState(onLeave)
    val why by rememberUpdatedState(refuses)
    val spot = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(carries) {
        val place = object : CarryPlace {
            private var last = Offset.Zero
            override val room get() = spot[0]
            override var refused: String? = null
            override fun holds(inWindow: Offset) = spot[0]?.takeIf { it.isAttached }?.boundsInWindow()?.contains(inWindow) == true

            override fun over(thing: Any, inWindow: Offset): Boolean {
                last = spot[0]?.takeIf { it.isAttached }?.windowToLocal(inWindow) ?: return false
                return overs(thing, last).also { refused = if (it) why(thing, last) else null }
            }

            override fun leave() = leaves()
            override fun drop(thing: Any): Boolean = (refused == null).also { if (it) drops(thing, last) }
        }
        carries.add(place)
        onDispose { carries.remove(place) }
    }
    onGloballyPositioned { spot[0] = it }
}

/** It lies over a view that [takesCarried], as a panel does: what is carried over it is not over that. */
internal fun Modifier.coversCarried(): Modifier = composed {
    val carries = LocalCarries.current
    val spot = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(carries) {
        val cover = { spot[0] }
        carries.covers += cover
        onDispose { carries.covers -= cover }
    }
    onGloballyPositioned { spot[0] = it }
}
