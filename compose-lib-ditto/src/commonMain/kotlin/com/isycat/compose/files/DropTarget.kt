package com.isycat.compose.files

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Button
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import com.isycat.compose.theme.insideLine

/** A file let go over a program: its [path] on this computer, or in a browser, which tells none, its [handle]: the browser's own `File`. */
public class DroppedFile(public val name: String, public val path: String? = null, public val handle: Any? = null)

/** What a place does with files that are carried over it. */
public sealed interface Dropped {
    /** It takes them, and [says] what it does with them: “Open”, “Place on the page”, “Use as texture”. */
    public class Taken(public val says: String) : Dropped

    /** It takes files, but not these: [why] is said while they are still in the air. */
    public class Refused(public val why: String) : Dropped
}

/** Whether [event] carries files. */
internal expect fun carriesFiles(event: DragAndDropEvent): Boolean

/** The files that [event] carries; none where the system tells them only once they are let go, as a browser does. */
internal expect fun filesOf(event: DragAndDropEvent): List<DroppedFile>

/**
 * A place that takes files from the system's file manager. As soon as files are carried over the program, every place
 * that takes them has a ring and says what it does with them, and the one under the pointer is tinted.
 *
 * [does] says what becomes of the files, or null where they are none of its business; in a browser it is given none
 * until they are let go. The [whole] window is a place too, which the places in it go before: it shows only while the
 * pointer is on none of those.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun DropTarget(
    does: (List<DroppedFile>) -> Dropped?,
    onDrop: (List<DroppedFile>) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    whole: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val asked by rememberUpdatedState(does)
    val dropped by rememberUpdatedState(onDrop)
    var would by remember { mutableStateOf<Dropped?>(null) }
    var over by remember { mutableStateOf(false) }
    val target = remember {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) {
                would = asked(filesOf(event))
            }

            override fun onEntered(event: DragAndDropEvent) {
                over = true
            }

            override fun onExited(event: DragAndDropEvent) {
                over = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                would = null
                over = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val files = filesOf(event)
                if (files.isEmpty() || asked(files) !is Dropped.Taken) return false
                dropped(files)
                return true
            }
        }
    }
    val shown = would?.takeIf { over || !whole && it is Dropped.Taken }
    Box(modifier.dragAndDropTarget(::carriesFiles, target)) {
        content()
        if (shown != null) DropSign(shown, over, shape, Modifier.matchParentSize())
    }
}

/** What a [DropTarget] shows over itself while files are carried. */
@Composable
internal fun DropSign(what: Dropped, over: Boolean, shape: Shape, modifier: Modifier = Modifier) {
    Box(modifier.lit(what is Dropped.Taken, over, shape), Alignment.Center) {
        Row(Modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            FloatingContent {
                if (what is Dropped.Refused) Icon(DittoIcons.Block, null, size = 14.dp, tint = Ditto.colors.error)
                Text(
                    when (what) {
                        is Dropped.Taken -> what.says
                        is Dropped.Refused -> what.why
                    }, style = Ditto.type.small, lines = 3,
                )
            }
        }
    }
}

@Composable
private fun Modifier.lit(takes: Boolean, over: Boolean, shape: Shape): Modifier {
    if (!takes) return this
    val color = Ditto.colors.primary
    return then(if (over) Modifier.background(color.copy(alpha = 0.12f), shape) else Modifier).insideLine(2.dp, color, shape)
}

/**
 * Says, where nothing is carried, that files can be dropped: on a start page, over the [kinds] it opens. The window round it is the
 * [DropTarget]. [onChoose] is for a browser, where files cannot be opened in another way.
 */
@Composable
public fun DropZone(kinds: String, modifier: Modifier = Modifier, title: String = Ditto.words.dropToOpen, onChoose: (() -> Unit)? = null) {
    val line = Ditto.colors.outline
    Row(
        modifier.widthIn(max = 420.dp).fillMaxWidth().drawBehind {
            val wide = 1.5.dp.toPx()
            // Two in from the edge, and as round as that leaves its 20.
            val inset = 2.dp.toPx() - wide / 2
            val dash = PathEffect.dashPathEffect(floatArrayOf(wide * 2, wide * 2))
            drawRoundRect(line, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(20.dp.toPx() - inset), Stroke(wide, pathEffect = dash))
        }.padding(horizontal = 20.dp, vertical = 16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(DittoIcons.UploadFile, null, size = 24.dp, tint = Ditto.colors.primary)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), lines = 2)
            if (kinds.isNotEmpty()) Text(kinds, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant, lines = 2)
        }
        if (onChoose != null) Button(Ditto.words.chooseFile, onChoose)
    }
}
