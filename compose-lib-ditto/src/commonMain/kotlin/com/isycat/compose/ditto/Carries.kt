package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt

/** A place that things carried inside the program can be let go in. */
internal interface CarryPlace {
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

    fun remove(place: CarryPlace) {
        places -= place
        if (under == place) under = null
    }

    /** Whether a place other than [from] has [thing] over it now. The last placed goes first, as it lies on the others. */
    fun over(thing: Any, inWindow: Offset, from: CarryPlace? = null): Boolean {
        val next = places.lastOrNull { it !== from && it.holds(inWindow) && it.over(thing, inWindow) }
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
public class Takes<K>(
    public val takes: (thing: Any) -> Boolean = { true },
    public val refuses: (thing: Any, Drop<K>) -> String? = { _, _ -> null },
    public val onDrop: (thing: Any, Drop<K>) -> Unit,
)

/**
 * [content] that can be dragged out, as an element from a grid onto a canvas or into a tree: lifted once it has gone 8, by
 * touch once held 280 ms, and drawn as [face] at the pointer. What takes it is a list with [Takes], or [takesCarried].
 */
@Composable
public fun Carriable(thing: Any, modifier: Modifier = Modifier, face: @Composable () -> Unit, content: @Composable () -> Unit) {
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
                Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
                    val shape = RoundedCornerShape(8.dp)
                    Box(Modifier.outerShadow(Elevation.Popup, shape).clip(shape).background(Ditto.colors.surfaceHighest)) { face() }
                    refused?.takeIf { why -> why.isNotEmpty() }?.let { why -> Box(Modifier.padding(start = 12.dp)) { TooltipBody(why, emptyList()) } }
                }
            }
        }
    }
}

/**
 * Takes what is carried from another part of the window, as a canvas does an element: [onOver] hears where it is, in this
 * place, and says whether it can be let go there; [onLeave] that it went elsewhere, and [onDrop] that it was let go.
 */
public fun Modifier.takesCarried(onOver: (thing: Any, at: Offset) -> Boolean, onDrop: (thing: Any, at: Offset) -> Unit, onLeave: () -> Unit = {}): Modifier = composed {
    val carries = LocalCarries.current
    val overs by rememberUpdatedState(onOver)
    val drops by rememberUpdatedState(onDrop)
    val leaves by rememberUpdatedState(onLeave)
    val room = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(carries) {
        val place = object : CarryPlace {
            private var last = Offset.Zero
            override val refused: String? = null
            override fun holds(inWindow: Offset) = room[0]?.takeIf { it.isAttached }?.boundsInWindow()?.contains(inWindow) == true

            override fun over(thing: Any, inWindow: Offset): Boolean {
                last = room[0]?.takeIf { it.isAttached }?.windowToLocal(inWindow) ?: return false
                return overs(thing, last)
            }

            override fun leave() = leaves()
            override fun drop(thing: Any): Boolean = true.also { drops(thing, last) }
        }
        carries.add(place)
        onDispose { carries.remove(place) }
    }
    onGloballyPositioned { room[0] = it }
}
