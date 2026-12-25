package com.isycat.compose.ditto

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/**
 * Icons of one shape and one colour, each filled once at a size and kept for all that show it: Compose's own image of a
 * vector builds its parts and a picture anew for every one of them, much of what a window of buttons costs as it opens.
 */
internal class IconPictures {
    private data class Asked(val icon: ImageVector, val side: Int)

    private val made = LinkedHashMap<Asked, ImageBitmap>()

    fun of(icon: ImageVector, side: Int): ImageBitmap {
        val asked = Asked(icon, side)
        val image = made.remove(asked) ?: filled(icon, side)
        made[asked] = image
        if (made.size > MOST) made.remove(made.keys.first())
        return image
    }

    private fun filled(icon: ImageVector, side: Int) = ImageBitmap(side, side, ImageBitmapConfig.Alpha8).also { image ->
        val shape = checkNotNull(shapeOf(icon))
        val group = icon.root.first() as? VectorGroup
        val path = shape.pathData.toPath().apply { fillType = shape.pathFillType }
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(side.toFloat(), side.toFloat())) {
            scale(side / icon.viewportWidth, side / icon.viewportHeight, Offset.Zero) {
                translate(group?.translationX ?: 0f, group?.translationY ?: 0f) { drawPath(path, Color.Black) }
            }
        }
    }

    companion object {
        private const val MOST = 256

        /** Whether [icon] is one filled shape, as [DittoIcons.symbol] makes them. Any other is Compose's to draw. */
        fun holds(icon: ImageVector): Boolean = shapeOf(icon) != null

        private fun shapeOf(icon: ImageVector): VectorPath? {
            if (icon.autoMirror || icon.defaultWidth != icon.defaultHeight || icon.viewportWidth != icon.viewportHeight) return null
            val only = icon.root.singleOrNull()
            val shape = (if (only is VectorGroup && only.moves()) only.singleOrNull() else only) as? VectorPath ?: return null
            return shape.takeIf {
                (it.fill as? SolidColor)?.value?.alpha == 1f && it.fillAlpha == 1f && it.stroke == null &&
                    it.trimPathStart == 0f && it.trimPathEnd == 1f && it.trimPathOffset == 0f
            }
        }

        /** Whether it does no more to what it holds than move it. */
        private fun VectorGroup.moves() = clipPathData.isEmpty() && rotation == 0f && scaleX == 1f && scaleY == 1f
    }
}

internal val LocalIconPictures: ProvidableCompositionLocal<IconPictures?> = staticCompositionLocalOf { null }

/** Draws [icon] in [tint], as large as fits, in the middle. */
internal data class Pictured(val icon: ImageVector, val tint: Color, val pictures: IconPictures) : ModifierNodeElement<PicturedNode>() {
    override fun create() = PicturedNode(icon, tint, pictures)
    override fun update(node: PicturedNode) {
        node.icon = icon
        node.tint = tint
        node.pictures = pictures
        node.invalidateDraw()
    }
}

internal class PicturedNode(var icon: ImageVector, var tint: Color, var pictures: IconPictures) : Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        val side = size.minDimension.roundToInt()
        if (side > 0) translate(((size.width - side) / 2).roundToInt().toFloat(), ((size.height - side) / 2).roundToInt().toFloat()) {
            drawImage(pictures.of(icon, side), colorFilter = ColorFilter.tint(tint))
        }
        drawContent()
    }
}
