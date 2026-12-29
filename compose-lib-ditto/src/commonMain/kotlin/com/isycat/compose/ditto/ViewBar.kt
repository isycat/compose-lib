package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Buttons of a [ViewBar] that belong together, and the [entries] they are where the bar has no room for them. */
public class ViewBarGroup(public val entries: () -> List<MenuEntry>, public val content: @Composable RowScope.() -> Unit)

/**
 * The one row over a docked view, with what is reached for all the time; how the view looks is in the [ViewEye]'s menu.
 * Its [groups] stand apart by a space, without rules. In a narrow window whole groups go into one menu at their end, the
 * last ones first; [end] stays at the right. It has no ground of its own.
 */
@Composable
public fun ViewBar(groups: List<ViewBarGroup>, modifier: Modifier = Modifier, end: @Composable RowScope.() -> Unit = {}) {
    var shown by remember { mutableIntStateOf(groups.size) }
    Layout(
        {
            groups.forEachIndexed { at, group -> Row(if (at < shown) Modifier else GONE, horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically, content = group.content) }
            Box((if (shown < groups.size) Modifier else GONE).leavesKeyboard()) {
                var open by remember { mutableStateOf(false) }
                IconButton(DittoIcons.MoreHoriz, Ditto.words.more, { open = !open }, on = open, opensMenu = true)
                if (open) Menu({ open = false }) { groups.drop(shown).flatMap { listOf(MenuLine) + it.entries() } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically, content = end)
        },
        modifier.fillMaxWidth().height(Ditto.sizes.control + 8.dp).padding(horizontal = 6.dp),
    ) { parts, constraints ->
        val free = Constraints(maxHeight = constraints.maxHeight)
        val rows = parts.take(groups.size).map { it.measure(free) }
        val more = parts[groups.size].measure(free)
        val last = parts[groups.size + 1].measure(free)
        val apart = APART.roundToPx()
        val room = constraints.maxWidth - if (last.width > 0) last.width + apart else 0
        fun long(count: Int) = rows.take(count).sumOf { it.width + apart } + if (count < rows.size) more.width else -apart
        val count = (rows.size downTo 1).firstOrNull { long(it) <= room } ?: 0
        shown = count
        layout(constraints.maxWidth, constraints.maxHeight) {
            fun middle(height: Int) = (constraints.maxHeight - height) / 2
            var x = 0
            rows.take(count).forEach {
                it.place(x, middle(it.height))
                x += it.width + apart
            }
            if (count < rows.size) more.place(x, middle(more.height))
            last.place(constraints.maxWidth - last.width, middle(last.height))
        }
    }
}

/** Of what is measured, to know when there is room for it again, and is not there for anyone. */
private val GONE = Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false }

private val GAP = 2.dp

/** Between two groups. */
private val APART = 16.dp
