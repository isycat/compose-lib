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
 * [onView] is for a program with a view: flat text on that view, 16 from its bottom left corner, with nothing behind it. There the
 * tools of a narrow window come close: what would lie under the [bar] at that [BarPlace] is left out, the last first.
 */
@Composable
public fun StatusLine(left: List<Fact>, right: List<Fact>, modifier: Modifier = Modifier, onView: Boolean = false, bar: BarPlace? = null, jobs: (@Composable () -> Unit)? = null) {
    if (onView && bar != null) {
        Clear(bar, modifier.padding(start = 10.dp, bottom = 10.dp)) {
            left.forEach { Said(it) }
            jobs?.invoke()
            right.forEach { Said(it) }
        }
        return
    }
    val row = if (onView) modifier.padding(start = 10.dp, bottom = 10.dp) else modifier.fillMaxWidth().heightIn(min = 24.dp).background(Ditto.colors.surfaceContainer).padding(horizontal = 12.dp)
    Row(row, Arrangement.spacedBy(APART), Alignment.CenterVertically) {
        left.forEach { Said(it) }
        jobs?.invoke()
        if (!onView) Spacer(Modifier.weight(1f))
        right.forEach { Said(it) }
    }
}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun StatusLine(left: List<Fact>, right: List<Fact>, modifier: Modifier = Modifier, onView: Boolean = false, jobs: (@Composable () -> Unit)? = null): Unit = StatusLine(left, right, modifier, onView, null, jobs)

private val APART = 14.dp

/** [facts] in a row, as many from the first on as stand clear of the [bar]. */
@Composable
private fun Clear(bar: BarPlace, modifier: Modifier, facts: @Composable () -> Unit) {
    var at by remember { mutableStateOf(Offset.Zero) }
    Layout(facts, modifier.onGloballyPositioned { at = it.positionInWindow() }) { measurables, constraints ->
        val apart = APART.roundToPx()
        val placed = measurables.map { it.measure(Constraints()) }
        val high = placed.maxOfOrNull { it.height } ?: 0
        val covered = bar.covers?.takeIf { it.top < at.y + high && it.bottom > at.y && it.right > at.x }
        val room = if (covered == null) constraints.maxWidth else minOf(constraints.maxWidth, (covered.left - at.x).toInt() - apart)
        var end = -apart
        val shown = placed.takeWhile {
            end += apart + it.width
            end <= room
        }
        layout((shown.sumOf { it.width + apart } - apart).coerceAtLeast(0), high) {
            var x = 0
            shown.forEach {
                it.place(x, (high - it.height) / 2)
                x += it.width + apart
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
