package com.isycat.compose.window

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.feedback.Dot
import com.isycat.compose.feedback.Tone
import com.isycat.compose.popups.Menu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.popups.Tooltip
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text

/** One thing a [StatusLine] says: what is chosen, where the pointer is, the zoom. */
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
)

/**
 * Quiet facts at the foot of the window: at the left the state with its dot, the [jobs] that
 * run, and what is chosen; at the [right] where the pointer is, what the document is, and the zoom last. Docked programs
 * have it as a strip.
 *
 * [onView] is for a program with a view: flat text on that view, 16 from its bottom left corner, with nothing behind it.
 */
@Composable
public fun StatusLine(left: List<Fact>, right: List<Fact>, modifier: Modifier = Modifier, onView: Boolean = false, jobs: (@Composable () -> Unit)? = null) {
    val row = if (onView) modifier.padding(start = 16.dp, bottom = 16.dp) else modifier.fillMaxWidth().heightIn(min = 24.dp).background(Ditto.colors.surfaceContainer).padding(horizontal = 12.dp)
    Row(row, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        left.forEach { Said(it) }
        jobs?.invoke()
        if (!onView) Spacer(Modifier.weight(1f))
        right.forEach { Said(it) }
    }
}

@Composable
private fun Said(fact: Fact) {
    var open by remember { mutableStateOf(false) }
    val press = fact.onClick ?: if (fact.menu != null) ({ open = !open }) else null
    Tooltip(fact.tip, side = Side.Above) {
        Row(Modifier.height(if (Ditto.touch && press != null) 48.dp else 24.dp).then(if (press != null) Modifier.pressable(RoundedCornerShape(4.dp), onClick = press) else Modifier), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (fact.state != null) Dot(fact.state)
            Text(fact.text, Modifier.widthIn(min = fact.slot), Ditto.type.caption.copy(fontFeatureSettings = "tnum"), Ditto.colors.onSurfaceVariant)
            if (open && fact.menu != null) Menu({ open = false }, Side.Above, entries = fact.menu)
        }
    }
}
