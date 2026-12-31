package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One thing a [StatusLine] says: what is chosen, where the pointer is, the zoom. */
@Stable
public class Fact(
    public val text: String,
    /** The least room it takes, so that a number that changes moves nothing. */
    public val slot: Dp = 0.dp,
    /** What it is, where the text alone does not say. */
    public val tip: String = "",
    /** A state, whose dot stands before its word. */
    public val state: Tone? = null,
    /** What it can be changed to: units, zoom, encoding, language, branch. */
    public val menu: (() -> List<MenuEntry>)? = null,
    /** Goes to what it counts, as problems. */
    public val onClick: (() -> Unit)? = null,
    /** The keys its text names, as a hint does, “Ctrl” in “Ctrl turns snapping off”: they are on keycaps there. Without any all of it is words. */
    public val keys: List<String> = emptyList(),
) {
    @Deprecated("Kept for programs built against 1.0.55", level = DeprecationLevel.HIDDEN)
    public constructor(text: String, slot: Dp = 0.dp, tip: String = "", state: Tone? = null, menu: (() -> List<MenuEntry>)? = null, onClick: (() -> Unit)? = null) :
        this(text, slot, tip, state, menu, onClick, emptyList())
}

/**
 * Quiet facts at the foot of the window: at the left the state with its dot, the [jobs] that
 * run, and what is chosen; at the [right] where the pointer is, what the document is, and the zoom last. Docked programs
 * have it as a strip.
 *
 * [onView] is for a program with a view: flat text on that view, 10 from its bottom left corner, with nothing behind it. There the
 * tools of a narrow window come close, so it ends before the [bar] at that [BarPlace]. The [left] facts are cut with an ellipsis
 * where they reach it, and the state stays to the last; the [right] ones are left out whole, the last first, as half a number is a wrong one.
 */
@Composable
public fun StatusLine(left: List<Fact>, right: List<Fact>, modifier: Modifier = Modifier, onView: Boolean = false, bar: BarPlace? = null, jobs: (@Composable () -> Unit)? = null) {
    if (onView) {
        Clear(bar, modifier.padding(start = 10.dp, bottom = 10.dp), { left.forEach { Said(it) } }, { jobs?.invoke() }, { right.forEach { Said(it) } })
        return
    }
    val row = modifier.fillMaxWidth().heightIn(min = 24.dp).background(Ditto.colors.surfaceContainer).padding(horizontal = 12.dp)
    Row(row, Arrangement.spacedBy(APART), Alignment.CenterVertically) {
        left.forEach { Said(it) }
        jobs?.invoke()
        Spacer(Modifier.weight(1f))
        right.forEach { Said(it) }
    }
}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun StatusLine(left: List<Fact>, right: List<Fact>, modifier: Modifier = Modifier, onView: Boolean = false, jobs: (@Composable () -> Unit)? = null): Unit = StatusLine(left, right, modifier, onView, null, jobs)

private val APART = 14.dp

/** The least a fact after the first is cut to: with less room it says nothing, and is left out. */
private val LEAST = 48.dp

/** [left], [jobs] and [right] in a row that stands clear of the [bar]: [left] is cut where it reaches it, the others are left out whole. */
@Composable
private fun Clear(bar: BarPlace?, modifier: Modifier, left: @Composable () -> Unit, jobs: @Composable () -> Unit, right: @Composable () -> Unit) {
    var at by remember { mutableStateOf(Offset.Zero) }
    Layout(listOf(left, jobs, right), modifier.onGloballyPositioned { at = it.positionInWindow() }) { (lefts, runs, rights), constraints ->
        val apart = APART.roundToPx()
        val running = runs.map { it.measure(Constraints()) }
        val others = rights.map { it.measure(Constraints()) }
        // As high as any of it, also before a fact is measured.
        val high = maxOf(lefts.maxOfOrNull { it.minIntrinsicHeight(Constraints.Infinity) } ?: 0, (running + others).maxOfOrNull { it.height } ?: 0)
        val covered = bar?.covers?.takeIf { it.top < at.y + high && it.bottom > at.y && it.right > at.x }
        val room = if (covered == null) constraints.maxWidth else minOf(constraints.maxWidth, (covered.left - at.x).toInt() - apart).coerceAtLeast(0)
        // What runs keeps its place beside a state that is cut, unless that would leave the state none.
        val run = running.filter { it.width > 0 }.sumOf { it.width + apart }
        val leftRoom = if (room - run >= LEAST.roundToPx()) room - run else room
        val shown = mutableListOf<Placeable>()
        var end = 0
        fun start() = if (end == 0) 0 else end + apart
        fun add(placeable: Placeable) {
            shown += placeable
            if (placeable.width > 0) end = start() + placeable.width
        }
        var full = false
        for ((index, fact) in lefts.withIndex()) {
            val rest = leftRoom - start()
            full = fact.maxIntrinsicWidth(Constraints.Infinity) > rest
            if (!full || rest >= LEAST.roundToPx() || index == 0 && rest > 0) add(fact.measure(if (full) Constraints(maxWidth = rest) else Constraints()))
            if (full) break
        }
        var whole = true
        // Nothing wide, as a menu's anchor, takes no room and is always there.
        for (each in running) if (each.width == 0 || start() + each.width <= room) add(each) else whole = false
        if (!full && whole) for (each in others) if (start() + each.width <= room) add(each) else break
        layout(end, high) {
            var x = 0
            shown.forEach {
                it.place(x, (high - it.height) / 2)
                if (it.width > 0) x += it.width + apart
            }
        }
    }
}

@Composable
private fun Said(fact: Fact) {
    var open by remember { mutableStateOf(false) }
    val press = fact.onClick ?: if (fact.menu != null) ({ open = !open }) else null
    Tooltip(fact.tip, if (fact.onClick == null && fact.menu != null) Modifier.opensMenu() else Modifier, side = Side.Above) {
        Row(Modifier.height(if (Ditto.touch && press != null) 48.dp else 24.dp).then(if (press != null) Modifier.wordsPressable(RoundedCornerShape(4.dp), onClick = press) else Modifier), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (fact.state != null) Dot(fact.state)
            val style = Ditto.type.caption.copy(fontFeatureSettings = "tnum")
            if (fact.keys.isEmpty()) Text(fact.text, Modifier.widthIn(min = fact.slot), style, Ditto.colors.onSurfaceVariant)
            else KeyedText(fact.text, Modifier.widthIn(min = fact.slot), style, Ditto.colors.onSurfaceVariant, lines = 1, keys = fact.keys)
            if (open && fact.menu != null) Menu({ open = false }, Side.Above, entries = fact.menu)
        }
    }
}
