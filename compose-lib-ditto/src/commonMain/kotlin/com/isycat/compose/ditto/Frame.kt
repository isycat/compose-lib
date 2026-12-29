package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a field stands: what its ring says of it. */
internal enum class Ring { Rest, Pointed, Focused, Warned, Wrong }

/** The one of [Ring] that says most: wrong first, then focused, then pointed at. */
internal fun ringOf(wrong: Boolean, focused: Boolean, pointed: Boolean): Ring = when {
    wrong -> Ring.Wrong
    focused -> Ring.Focused
    pointed -> Ring.Pointed
    else -> Ring.Rest
}

/**
 * The frame every value sits in: its ground, its ring drawn inside so that nothing moves, and its slots from left to
 * right: the [axis]'s edge, [lead], [content], [trail]. [fill] is where the value stands in its range, 0 to 1, always
 * from the left edge, on a track within the ring.
 */
@Composable
internal fun FieldFrame(
    ring: Ring,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    axis: Color = Color.Unspecified,
    fill: Float? = null,
    height: Dp = Ditto.sizes.control,
    lines: Boolean = false,
    gap: Dp = 6.dp,
    ground: Color = Ditto.colors.well,
    side: Dp = Ditto.sizes.fieldPadding,
    end: Dp = side,
    /** Whether the value lies past where [fill] ends, which is allowed: its line is yellow then. */
    past: Boolean = false,
    lead: @Composable RowScope.() -> Unit = {},
    trail: @Composable RowScope.() -> Unit = {},
    content: @Composable RowScope.() -> Unit,
) {
    val colors = Ditto.colors
    val shape = RoundedCornerShape(Ditto.sizes.fieldRadius)
    val (line, width) = when (ring) {
        Ring.Rest -> colors.edge to 1.dp
        Ring.Pointed -> colors.outline to 1.dp
        Ring.Focused -> colors.primary to 2.dp
        Ring.Warned -> colors.warning to 1.dp
        Ring.Wrong -> colors.error to 2.dp
    }
    val measured = axis != Color.Unspecified
    Box(
        modifier.alpha(if (enabled) 1f else OFF).then(if (lines) Modifier.heightIn(min = height) else Modifier.height(height)).background(ground, shape).clip(shape),
        propagateMinConstraints = true,
    ) {
        if (fill != null || measured) Box(Modifier.matchParentSize().padding(2.dp).clip(RoundedCornerShape(Ditto.sizes.fieldRadius - 2.dp))) {
            if (fill != null && fill > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f, 1f)).background(colors.fieldFill.copy(alpha = FIELD_FILL))) {
                if (ring != Ring.Focused && ring != Ring.Wrong) Box(Modifier.align(Alignment.BottomStart).padding(start = 4.dp).fillMaxWidth().height(2.dp).background(if (past) colors.warning else colors.fieldLine))
            }
            if (measured) Box(Modifier.fillMaxHeight().width(3.dp).background(axis))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = if (measured) side + 3.dp else side, end = end),
            Arrangement.spacedBy(gap), if (lines) Alignment.Top else Alignment.CenterVertically,
        ) {
            // On a ground of its own, it is not coloured by the row it stands in.
            CompositionLocalProvider(LocalInk provides Color.Unspecified) {
                lead()
                content()
                trail()
            }
        }
        Box(Modifier.matchParentSize().insideLine(width, line, shape))
    }
}

internal const val FIELD_FILL = 0.52f

/** A control within a field, at its end: 20 square, or 40 by touch. */
@Composable
public fun FieldButton(icon: ImageVector, name: String, modifier: Modifier = Modifier, tint: Color = Ditto.colors.onSurfaceVariant, size: Dp = 14.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val box = if (Ditto.touch) 40.dp else 20.dp
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    Tooltip(name) {
        Box(modifier.size(box).pressable(RoundedCornerShape(6.dp), enabled, source = source, onClick = onClick), Alignment.Center) {
            Icon(icon, name, size = if (Ditto.touch) 20.dp else size, tint = if (pointed && (tint == Ditto.colors.onSurfaceVariant || tint == Ditto.quietInk)) Ditto.ink else tint)
        }
    }
}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun FieldButton(icon: ImageVector, name: String, modifier: Modifier = Modifier, tint: Color = Ditto.colors.onSurfaceVariant, size: Dp = 14.dp, onClick: () -> Unit): Unit =
    FieldButton(icon, name, modifier, tint, size, true, onClick)
