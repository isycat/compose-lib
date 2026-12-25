package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Large see-through things drawn from finished pictures of them. Without a graphics card a see-through fill is mixed pixel
 * by pixel, which takes ten times as long as laying a picture of the same down, so long as it is the whole of a picture, and not stretched.
 */
internal class Pictures {
    private val shades = LinkedHashMap<Color, ImageBitmap>()
    private val surfaces = LinkedHashMap<Pair<Surface, Int>, List<ImageBitmap>>()

    // Without soft edges of their own the pieces meet with no seam, also while what they are on grows into place.
    private val paint = Paint().apply { isAntiAlias = false; filterQuality = FilterQuality.Low }

    /** Fills what is drawn on with [color]. */
    fun shade(on: DrawScope, color: Color) = with(on) {
        if (color.alpha == 0f) return@with
        val wide = ceil(size.width).toInt()
        val high = ceil(size.height).toInt()
        if (color.alpha == 1f || wide.toFloat() != size.width || high.toFloat() != size.height) return@with drawRect(color)
        val tile = shades.kept(color) {
            ImageBitmap(TILE, TILE).also { Canvas(it).drawRect(0f, 0f, TILE.toFloat(), TILE.toFloat(), Paint().apply { this.color = color }) }
        }
        clipRect { for (y in 0 until high step TILE) for (x in 0 until wide step TILE) piece(tile, IntOffset(x, y), IntSize(TILE, TILE)) }
    }

    /** Draws [surface] as large as what is drawn on; false where that is narrower than its picture, or between two pixels. */
    fun surface(on: DrawScope, surface: Surface, shadows: Shadows): Boolean = with(on) {
        val wide = size.width.toInt()
        val high = size.height.toInt()
        val corners = corners(surface.shape, size)
        if (corners == null || wide.toFloat() != size.width || high.toFloat() != size.height) return false
        val reach = surface.reach(this)
        // Further from its corners than a shadow reaches, a side is the same all along.
        val end = ceil(corners.maxOf { maxOf(it.x, it.y) }).toInt() + reach
        val side = end * 2 + MIDDLE
        // One lower than that is a picture of its own height, as a list that shortens while one types.
        val tall = if (high < side) high else side
        val drawn = Size(side.toFloat(), tall.toFloat())
        if (wide < side || corners(surface.shape, drawn) != corners) return false
        fun rows(high: Int) = if (tall < side) listOf(Piece(0, 0, high + reach * 2)) else pieces(high + reach * 2, end + reach)
        // Three rows of three: its corners, a part of each side and one of its middle. Or one row of three.
        val pictures = surfaces.kept(surface to tall) {
            rows(tall).flatMap { y ->
                pieces(side + reach * 2, end + reach).map { x ->
                    ImageBitmap(x.length, y.length).also { image ->
                        val canvas = Canvas(image).apply { translate((reach - x.to).toFloat(), (reach - y.to).toFloat()) }
                        CanvasDrawScope().draw(this, layoutDirection, canvas, drawn) { surface.draw(this, surface.edge(this), shadows) }
                    }
                }
            }
        }
        val across = pieces(wide + reach * 2, end + reach)
        val hollow = surface.ground.alpha == 0f && tall == side
        for (y in rows(high)) for (x in across) if (!hollow || x.of != 1 || y.of != 1) piece(pictures[y.of * 3 + x.of], IntOffset(x.to - reach, y.to - reach), IntSize(x.length, y.length))
        true
    }

    private class Piece(val of: Int, val to: Int, val length: Int)

    /** One side, [whole] long, in the pieces that are pictures: the [end]s, and between them the middle as often as it takes. */
    private fun pieces(whole: Int, end: Int): List<Piece> = buildList {
        add(Piece(0, 0, end))
        for (to in end until whole - end step MIDDLE) add(Piece(1, to, minOf(MIDDLE, whole - end - to)))
        add(Piece(2, whole - end, end))
    }

    private fun DrawScope.piece(picture: ImageBitmap, to: IntOffset, size: IntSize) = drawContext.canvas.drawImageRect(picture, IntOffset.Zero, size, to, size, paint)

    private inline fun <K, V> LinkedHashMap<K, V>.kept(key: K, make: () -> V): V {
        // Taken out and put back last, so the ones long unused are the first to go.
        val picture = remove(key) ?: make()
        put(key, picture)
        if (size > MOST) remove(keys.first())
        return picture
    }

    private companion object {
        const val TILE = 256
        const val MIDDLE = 128
        const val MOST = 4
    }
}

/** What stands behind a floating thing's content: its shadow, the line round it and its see-through [ground], if it is not another's to draw. */
internal data class Surface(val shape: Shape, val elevation: Elevation, val share: Float, val line: Color, val ground: Color, val density: Float, val towards: LayoutDirection) {
    private val shadows = elevation.shadows(share)

    /** How far its shadow goes past it. */
    fun reach(density: Density): Int = shadows.maxOf { density.reachOf(it) + ceil(with(density) { it.offset.y.toPx() }).toInt() }

    fun edge(on: DrawScope): Path = with(on) { Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@with)) } }

    fun draw(on: DrawScope, edge: Path, kept: Shadows) = with(on) {
        clipPath(edge, ClipOp.Difference) {
            shadows.forEach { kept.draw(this, shape, it) }
            drawPath(edge, line, style = Stroke(1.dp.toPx() * 2))
        }
        if (ground.alpha > 0f) clipPath(edge) { drawRect(ground) }
    }
}

internal val LocalPictures: ProvidableCompositionLocal<Pictures?> = staticCompositionLocalOf { null }

/** [color] over the whole of what this is on, as a window's shade under what is asked in it. */
@Composable
internal fun Modifier.shade(color: Color): Modifier {
    val pictures = LocalPictures.current
    return drawBehind { if (pictures != null) pictures.shade(this, color) else drawRect(color) }
}

/** A floating thing's shadow, line and [ground], drawn from a picture where it is large enough for that. */
internal fun Modifier.surface(shape: Shape, elevation: Elevation, share: Float, line: Color, ground: Color, kept: Shadows, pictures: Pictures): Modifier = drawWithCache {
    val surface = Surface(shape, elevation, share, line, ground, density, layoutDirection)
    var edge: Path? = null
    onDrawBehind { if (!pictures.surface(this, surface, kept)) surface.draw(this, edge ?: surface.edge(this).also { edge = it }, kept) }
}
