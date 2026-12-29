package com.isycat.compose.ditto

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter

/** An oval of [color], [aspect] times as wide as high. */
internal data class SymbolPicture(val color: Color, val aspect: Float = 1f) : Painter() {
    override val intrinsicSize = Size(32f * aspect, 32f)
    override fun DrawScope.onDraw() = drawOval(color)
}
