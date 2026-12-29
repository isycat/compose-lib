package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * One way of working, by its [name]. With a [menu], as where there are several of what it shows, it has an arrow while it is
 * the one that is on, and a press on it then opens that.
 */
public class Mode<T>(public val value: T, public val name: String, public val menu: (() -> List<MenuEntry>)? = null) {
    @Deprecated("Kept for programs built against 1.0.44", level = DeprecationLevel.HIDDEN)
    public constructor(value: T, name: String) : this(value, name, null)
}

/**
 * Switches the whole place between a few ways of working (Edit, Sculpt, Paint), floating at the top of the view. The
 * mode that is on is a lit word with a line under it, never a filled shape. How one document is shown is changed by a
 * [ViewSwitch], a part of its own.
 */
@Composable
public fun <T> ModeSelector(modes: List<Mode<T>>, on: T, onMode: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.floating(Floating.Bar).height(if (Ditto.touch) 48.dp else 34.dp).padding(horizontal = 6.dp).selectableGroup(), Arrangement.spacedBy(2.dp)) {
        FloatingContent {
            modes.forEach { mode ->
                val lit = mode.value == on
                val menu = mode.menu.takeIf { lit }
                var open by remember(mode.value, lit) { mutableStateOf(false) }
                Box(if (menu != null) Modifier.opensMenu() else Modifier) {
                    Box(
                        Modifier.fillMaxHeight().then(
                            if (menu == null) Modifier else Modifier.onKeyEvent { event -> (event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown).also { if (it) open = true } },
                        ).choosable(RectangleShape, lit, role = Role.Tab) { if (menu != null) open = !open else onMode(mode.value) }.padding(horizontal = 10.dp).width(IntrinsicSize.Max),
                        Alignment.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            LitWord(mode.name, lit)
                            if (menu != null) Icon(DittoIcons.KeyboardArrowDown, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.accentText)
                        }
                        if (lit) Box(Modifier.align(Alignment.BottomCenter).lineUnder(Ditto.colors.primary))
                    }
                    if (menu != null && open) Menu({ open = false }, entries = menu)
                }
            }
        }
    }
}
