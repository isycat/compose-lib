package com.isycat.compose.window

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Side
import com.isycat.compose.popups.Menu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating

/**
 * What a drag has changed so far, signed, large at the top of the view: “+2 mm”, “+35°”. Only during a drag, and never a
 * value that shows elsewhere. It stands 16 under the breadcrumb, in the middle of the free view.
 */
@Composable
public fun HeadsUp(change: String, modifier: Modifier = Modifier): Unit = Text(change, modifier, Ditto.type.headsUp.copy(fontFeatureSettings = "tnum"), Ditto.colors.onSurface)

/** One answer to a [Prompt]. One that [deletes] is red. */
public class Answer(public val text: String, public val deletes: Boolean = false, public val onClick: () -> Unit)

/**
 * A question over the view that does not stop the work: at its top, in the middle, all of it centred. [answers] stand
 * in one row, the likely one last. Enter gives the last and Escape the first, and going on with other work gives [onLeft]'s.
 * What the program can simply do needs no question, and what cannot be undone needs a dialog.
 */
@Composable
public fun Prompt(question: String, answers: List<Answer>, modifier: Modifier = Modifier, about: String = "", icon: ImageVector? = null) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    Box(
        modifier.floating(Floating.OneOff).onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.Enter, Key.NumPadEnter -> answers.last().onClick()
                Key.Escape -> answers.first().onClick()
                else -> return@onKeyEvent false
            }
            true
        }.focusRequester(keys).focusTarget(),
    ) {
        FloatingContent {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Hung(icon) { Text(question, style = Ditto.type.title, color = Ditto.colors.onSurface) }
                if (about.isNotEmpty()) Text(about, style = Ditto.type.body.copy(textAlign = TextAlign.Center), color = Ditto.colors.onSurfaceVariant, lines = 3)
                Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
                    answers.forEachIndexed { at, answer ->
                        val main = at == answers.lastIndex && answers.size > 1
                        if (main && answer.deletes) Button(answer.text, answer.onClick, kind = ButtonKind.MainDelete)
                        else Button(answer.text, answer.onClick, kind = if (main || answers.size == 1) ButtonKind.Main else if (answer.deletes) ButtonKind.Delete else ButtonKind.Plain)
                    }
                }
            }
        }
    }
}

/** [text] in the middle of its room, its [icon] hung 8 to the left of it, with as much room kept at the right. */
@Composable
private fun Hung(icon: ImageVector?, text: @Composable () -> Unit) {
    if (icon == null) return text()
    Layout({
        text()
        Icon(icon, null, size = 20.dp)
    }) { (words, mark), constraints ->
        val picture = mark.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val side = picture.width + 8.dp.roundToPx()
        val said = words.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (constraints.maxWidth - side * 2).coerceAtLeast(0)))
        val height = maxOf(said.height, picture.height)
        layout(said.width + side * 2, height) {
            said.place(side, (height - said.height) / 2)
            picture.place(0, (height - picture.height) / 2)
        }
    }
}

/**
 * A second look at the document, floating over the first. Its heading has the [name], at most one grey [remark], then
 * the swap or the expanding, and the cross; whatever is chosen about the view stands within it, at its top left. It is
 * dragged by the heading ([onDrag]) and sized by its corner ([onSize]).
 */
@Composable
public fun SecondView(
    name: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    remark: String = "",
    /** Exchanges it with the main view. */
    onSwap: (() -> Unit)? = null,
    /** Makes it the main view, where there is nothing to exchange. */
    onExpand: (() -> Unit)? = null,
    onDrag: (DpOffset) -> Unit = {},
    onSize: (DpOffset) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val line = Ditto.colors.outline
    Box(modifier.floating(Floating.Panel)) {
        FloatingContent {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp).carried(onDrag).padding(start = Ditto.sizes.padding, end = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    PanelTitle(name)
                    Text(remark, Modifier.weight(1f).padding(start = 4.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                    if (onSwap != null) IconButton(DittoIcons.SwapHoriz, Ditto.words.swapViews, onSwap, size = IconSize.Small)
                    if (onExpand != null) IconButton(DittoIcons.OpenInFull, Ditto.words.expandView, onExpand, size = IconSize.Small)
                    IconButton(DittoIcons.Close, Ditto.words.close, onClose, size = IconSize.Small)
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(8.dp)).background(Ditto.colors.surfaceLowest), content = content)
            }
            Box(Modifier.align(Alignment.BottomEnd).size(14.dp).pointerHoverIcon(PointerIcon.Hand).carried(onSize).drawBehind {
                // Two lines across the corner.
                for (long in listOf(9.dp.toPx(), 5.dp.toPx())) drawLine(line, Offset(size.width - 3.dp.toPx() - long, size.height - 3.dp.toPx()), Offset(size.width - 3.dp.toPx(), size.height - 3.dp.toPx() - long), 1.dp.toPx())
            })
        }
    }
}

@Composable
private fun Modifier.carried(onDrag: (DpOffset) -> Unit): Modifier {
    val told by rememberUpdatedState(onDrag)
    return pointerInput(Unit) {
        awaitEachGesture {
            drag(awaitFirstDown().id) {
                val by = it.positionChange()
                it.consume()
                told(DpOffset(by.x.toDp(), by.y.toDp()))
            }
        }
    }
}

/** The bare floating eye at a view's bottom right, which opens its view menu: shading, overlays, the channel shown. No box and no ground. */
@Composable
public fun ViewEye(modifier: Modifier = Modifier, small: Boolean = false, entries: () -> List<MenuEntry>) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(DittoIcons.Visibility, Ditto.words.view, { open = !open }, size = if (small) IconSize.Small else IconSize.Tool, tipSide = Side.Left)
        if (open) Menu({ open = false }, Side.Above, Along.End, entries = entries)
    }
}
