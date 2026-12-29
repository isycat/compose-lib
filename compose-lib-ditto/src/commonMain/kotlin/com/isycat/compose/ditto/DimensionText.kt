package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A size written on the view while nobody types in it, with no box: [before] it a Ø or an R. A press on one with
 * [onOpen] turns it into an [OnModelField]; one without only informs, and lets presses through.
 * While a constraint waits for its picks give none an [onOpen], and say so with [opens], which keeps its colour.
 */
@Composable
public fun DimensionText(
    value: Double,
    unit: Measure?,
    modifier: Modifier = Modifier,
    before: String = "",
    decimals: Int = 2,
    onOpen: (() -> Unit)? = null,
    opens: Boolean = onOpen != null,
    /** Stands before it, as a link where the size follows a parameter, and [tip] says what it means. */
    icon: ImageVector? = null,
    tip: String = "",
) {
    val number = before + (if (before.isEmpty()) "" else " ") + writtenNumber(value, decimals)
    // A hair of a space, and the unit a little smaller and fainter.
    fun written(faint: Color) = buildAnnotatedString {
        append(number)
        if (unit != null) withStyle(SpanStyle(faint, 11.sp)) { append((if (unit.symbol in CLOSE) "" else "\u200A") + unit.symbol) }
    }
    val color = if (opens) Ditto.colors.primary else Ditto.colors.onSurfaceVariant
    val style = Ditto.type.small.copy(fontWeight = FontWeight.Medium)
    val edge = with(LocalDensity.current) { Stroke(3.dp.toPx(), join = StrokeJoin.Round) }
    val text: @Composable () -> Unit = {
        Box {
            Text(written(Color.Black), Modifier.clearAndSetSemantics {}, style.copy(drawStyle = edge), Color.Black)
            Text(written(color.copy(alpha = 0.75f)), style = style, color = color)
        }
    }
    Box(modifier.then(if (onOpen == null) Modifier else Modifier.wordsPressable(RectangleShape, onClick = onOpen))) {
        if (icon == null) text() else Tooltip(tip) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, tip.ifEmpty { null }, size = 12.dp, tint = color)
                text()
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.18", level = DeprecationLevel.HIDDEN)
@Composable
public fun DimensionText(
    value: Double, unit: Measure?, modifier: Modifier = Modifier, before: String = "", decimals: Int = 2, onOpen: (() -> Unit)? = null, opens: Boolean = onOpen != null,
): Unit = DimensionText(value, unit, modifier, before, decimals, onOpen, opens, null)

/** What stands on its number, with nothing between. */
private val CLOSE = setOf("°", "%", "×")
