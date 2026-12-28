package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** What a [ViewLabel] says of its thing. */
public enum class ViewLabelKind {
    /** Which thing it is, or one short fact about it. */
    Name,

    /** It is what the tool acts on. */
    Target,

    /** What is wrong with it. */
    Fault,
}

/**
 * A few words on a thing in a view while a tool or a check is on: its name, a fact, or both with a comma between them. Solid, so
 * that it reads on anything, of one size at every zoom, and no presses are for it. It stands 8 above its thing, or below where
 * there is no room; where two would touch, the one that isn't chosen gives way. A size that belongs to the drawing is a
 * [DimensionText] instead, and one being typed an [OnModelField].
 */
@Composable
public fun ViewLabel(text: String, modifier: Modifier = Modifier, kind: ViewLabelKind = ViewLabelKind.Name) {
    val colors = Ditto.colors
    val (ground, ink) = when (kind) {
        ViewLabelKind.Name -> colors.surfaceHigh to colors.onSurface
        ViewLabelKind.Target -> colors.secondaryContainer to colors.onSecondaryContainer
        ViewLabelKind.Fault -> colors.errorContainer to colors.onErrorContainer
    }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.height(20.dp).background(ground, shape).insideLine(1.dp, if (kind == ViewLabelKind.Name) colors.line else Color.Transparent, shape).padding(horizontal = 6.dp),
        Alignment.Center,
    ) { Text(text, style = Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), color = ink) }
}
