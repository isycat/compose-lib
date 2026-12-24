package com.isycat.compose.window

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.choosable
import com.isycat.compose.popups.DialogFrame
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text

/** How much the action bar holds: its tools alone, or buttons as well for what every selection can do. */
public enum class BarFill { Slick, Clicky }

/**
 * Asked once, the first time a program opens, and never again: the same choice is “Action bar” in Preferences. [slick] and
 * [clicky] are pieces of the program's own bar. A press on either chooses it and closes; Escape keeps [chosen].
 */
@Composable
public fun FirstRun(onChoose: (BarFill) -> Unit, modifier: Modifier = Modifier, chosen: BarFill = BarFill.Slick, slick: @Composable () -> Unit, clicky: @Composable () -> Unit) {
    val words = Ditto.words
    DialogFrame(words.howManyButtons, { onChoose(chosen) }, modifier.width(760.dp), under = words.slickOrClicky, onEnter = { onChoose(chosen) }) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 24.dp), Arrangement.spacedBy(8.dp)) {
            Way(words.slick, chosen == BarFill.Slick, { onChoose(BarFill.Slick) }, slick)
            Way(words.clicky, chosen == BarFill.Clicky, { onChoose(BarFill.Clicky) }, clicky)
        }
    }
}

@Composable
private fun RowScope.Way(name: String, on: Boolean, onChoose: () -> Unit, bar: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val line = Ditto.colors.outlineVariant.copy(alpha = 0.4f)
    Column(
        Modifier.weight(1f).choosable(shape, on, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent, onClick = onChoose)
            .border(2.dp, if (on) Ditto.colors.primary else Color.Transparent, shape).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        // A piece of the view with the bar in it: a picture, which takes no presses.
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp)).background(Ditto.colors.surfaceLowest).drawBehind {
                val step = 24.dp.toPx()
                var at = step
                while (at < size.width) {
                    drawLine(line, Offset(at, 0f), Offset(at, size.height))
                    if (at < size.height) drawLine(line, Offset(0f, at), Offset(size.width, at))
                    at += step
                }
            }.clearAndSetSemantics {},
        ) {
            Box(Modifier.align(Alignment.BottomStart).padding(14.dp)) { bar() }
            // Lies over the bar and hears nothing itself, so that a press goes to the card.
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
        Text(name, Modifier.padding(horizontal = 6.dp), Ditto.type.title, Ditto.colors.onSurface)
    }
}
