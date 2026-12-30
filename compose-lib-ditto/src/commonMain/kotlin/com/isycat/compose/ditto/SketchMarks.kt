package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** What a constraint of a sketch holds, by its sign. Also for the buttons that put one there. */
public enum class SketchConstraintKind(private val sign: () -> ImageVector) {
    LEVEL({ SketchIcons.HorizontalRule }),
    UPRIGHT({ SketchIcons.Height }),
    PARALLEL({ SketchIcons.Pause }),
    IN_LINE({ SketchIcons.LinearScale }),
    MIRRORED({ SketchIcons.Compare }),
    PERPENDICULAR({ SketchIcons.SquareFoot }),
    EQUAL({ SketchIcons.DragHandle }),
    COINCIDENT({ SketchIcons.Adjust }),
    TOUCHING({ SketchIcons.RadioButtonChecked }),
    CONCENTRIC({ SketchIcons.TripOrigin }),
    ON_CURVE({ SketchIcons.Commit }),
    MIDDLE({ SketchIcons.VerticalAlignCenter }),
    FIXED({ SketchIcons.PushPin }),
    ;

    public val icon: ImageVector get() = sign()
}

/**
 * The sign of the constraint [key] beside the place [at] of the view, in pixels, that it holds. [title] is what a screen
 * reader says. A constraint has one at each thing it holds, all with its key.
 */
@Immutable
public class SketchMark(
    public val key: Any,
    public val kind: SketchConstraintKind,
    public val at: Offset,
    public val title: String,
    public val picked: Boolean = false,
    public val hovered: Boolean = false,
    /** Whether it can't hold together with the others. */
    public val conflict: Boolean = false,
)

/**
 * The signs of a sketch's constraints, those at one place side by side. [onHover] hears the key of the one the pointer comes
 * onto, or leaves (false), for lighting what it holds; [onPress] that of the one pressed.
 */
@Composable
public fun SketchMarks(
    marks: List<SketchMark>,
    onHover: (key: Any, on: Boolean) -> Unit,
    onPress: (key: Any, modifiers: PointerKeyboardModifiers) -> Unit,
) {
    val density = LocalDensity.current
    val step = with(density) { MARK_STEP.toPx() }
    val lift = with(density) { MARK_LIFT.toPx() }
    for ((at, here) in marks.groupBy { it.at }) {
        here.forEachIndexed { order, mark ->
            val place = IntOffset((at.x + lift + order * step).roundToInt(), (at.y - lift - step).roundToInt())
            Sign(mark, Modifier.offset { place }, onHover, onPress)
        }
    }
}

@Composable
private fun Sign(mark: SketchMark, modifier: Modifier, onHover: (Any, Boolean) -> Unit, onPress: (Any, PointerKeyboardModifiers) -> Unit) {
    val colors = Ditto.colors
    val hover by rememberUpdatedState(onHover)
    val press by rememberUpdatedState(onPress)
    val tint = when {
        mark.conflict -> colors.error
        mark.picked -> colors.sketchPicked
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier.size(SIGN)
            .background(if (mark.hovered || mark.picked) colors.surfaceHighest else colors.surfaceHigh, RoundedCornerShape(8.dp))
            .pointerInput(mark.key) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> hover(mark.key, true)
                            PointerEventType.Exit -> hover(mark.key, false)
                            PointerEventType.Press -> {
                                // The main button is the mark's: the view under it would take it for a press on what is drawn there.
                                val down = event.changes.first()
                                if (down.type != PointerType.Mouse || event.buttons.isPrimaryPressed) down.consume()
                                press(mark.key, event.keyboardModifiers)
                            }
                        }
                    }
                }
            }.padding(MARK_PADDING),
    ) {
        Icon(mark.kind.icon, mark.title, size = SIGN - MARK_PADDING * 2, tint = tint)
    }
}

private val SIGN = 18.dp
private val MARK_PADDING = 2.dp
private val MARK_STEP = 20.dp
private val MARK_LIFT = 6.dp
