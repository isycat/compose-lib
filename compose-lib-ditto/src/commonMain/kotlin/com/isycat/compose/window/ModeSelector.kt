package com.isycat.compose.window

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.LitWord
import com.isycat.compose.actions.lineUnder
import com.isycat.compose.behaviour.choosable
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.floating

/** One way of working, by its [name]. */
public class Mode<T>(public val value: T, public val name: String)

/**
 * Switches the whole place between a few ways of working (Edit, Sculpt, Paint), floating at the top of the view. The
 * mode that is on is a lit word with a line under it, never a filled shape. How one document is shown is changed by a
 * [com.isycat.compose.actions.ViewSwitch], a part of its own.
 */
@Composable
public fun <T> ModeSelector(modes: List<Mode<T>>, on: T, onMode: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.floating(Floating.Bar).height(if (Ditto.touch) 48.dp else 34.dp).padding(horizontal = 6.dp).selectableGroup(), Arrangement.spacedBy(2.dp)) {
        FloatingContent {
            modes.forEach { mode ->
                val lit = mode.value == on
                Box(Modifier.fillMaxHeight().choosable(RectangleShape, lit, role = Role.Tab) { onMode(mode.value) }.padding(horizontal = 10.dp).width(IntrinsicSize.Max), Alignment.Center) {
                    LitWord(mode.name, lit)
                    if (lit) Box(Modifier.align(Alignment.BottomCenter).lineUnder(Ditto.colors.primary))
                }
            }
        }
    }
}
