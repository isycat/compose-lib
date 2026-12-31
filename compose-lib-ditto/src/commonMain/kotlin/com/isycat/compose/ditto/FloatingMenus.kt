package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** One of the [FloatingMenus], by its [name] and [icon]. While it is not [enabled], [why] says so. */
@Stable
public class FloatingMenu(public val name: String, public val icon: ImageVector, public val enabled: Boolean = true, public val why: String = "", public val entries: () -> List<MenuEntry>)

/**
 * The menus of a view in one bar that floats over it, on the ground of floating panels, beside its [ModeSelector]. It takes
 * no more room than it is given: where that is too little for the names, all of them go and the icons stay, each with its
 * arrow, and where it is too little for those, the last menus go whole into one more menu at the end. It never wraps and never scrolls.
 *
 * Tools stand in an [ActionBar], and over a docked view a [ViewBar] has no ground of its own.
 */
@Composable
public fun FloatingMenus(menus: List<FloatingMenu>, modifier: Modifier = Modifier) {
    if (menus.isEmpty()) return
    Row(modifier.floating(Floating.Bar).height(if (Ditto.touch) 48.dp else 34.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        FloatingContent {
            SubcomposeLayout { constraints ->
                val free = Constraints(maxHeight = constraints.maxHeight)
                // Only measured, so that the bar that shows is the one that is there for anyone.
                fun wide(count: Int, words: Boolean) = subcompose("$count $words") { Buttons(menus, count, words, UNSEEN) }.single().measure(free).width
                val room = constraints.maxWidth
                val words = wide(menus.size, true) <= room
                val count = if (words) menus.size else (menus.size downTo 1).firstOrNull { wide(it, false) <= room } ?: 0
                val bar = subcompose("bar") { Buttons(menus, count, words) }.single().measure(free)
                layout(bar.width.coerceIn(constraints.minWidth, room), bar.height) { bar.placeRelative(0, 0) }
            }
        }
    }
}

/** The first [count] of [menus], with their names or, without [words], their icons alone, and one more for the rest. */
@Composable
private fun Buttons(menus: List<FloatingMenu>, count: Int, words: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        menus.take(count).forEach { menu ->
            key(menu.name) {
                val tip = if (words) menu.why.takeIf { !menu.enabled }.orEmpty() else namedTip(menu.name, menu.enabled, menu.why)
                MenuButton(menu.name, menu.icon, Modifier, on = false, menu.enabled, tip, words, arrow = true, floats = true, menu.entries)
            }
        }
        if (count < menus.size) MenuButton(Ditto.words.more, DittoIcons.MoreHoriz, Modifier, on = false, enabled = true, Ditto.words.more, words = false, arrow = false, floats = true) {
            menus.drop(count).map { MenuItem(it.name, it.icon, enabled = it.enabled, why = it.why, submenu = it.entries) }
        }
    }
}

private val UNSEEN = Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false }
