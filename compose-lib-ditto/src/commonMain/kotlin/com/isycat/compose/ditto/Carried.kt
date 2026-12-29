package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt

/** What a file without a picture of its own is drawn as: its [icon] over its [ending], “DXF”. */
public class CarriedKind(public val icon: ImageVector, public val ending: String)

/**
 * Files that are carried in from outside, as a slightly turned stack: the first one's [picture], or a sheet that names its
 * [kind], and behind it the [second]'s picture or another sheet. [count] stands on its corner from two on, and counts only
 * what is taken. [refused] turns it grey. [CarriedAtPointer] hangs it under the pointer. Pictures are drawn [pictureSize] large,
 * and cut to that: 96 by 64 where nothing else is asked, an upright one for what is upright itself, as a card or a page.
 */
@Composable
public fun CarriedStack(
    count: Int, modifier: Modifier = Modifier, kind: CarriedKind? = null, picture: Painter? = null, second: Painter? = null, refused: Boolean = false,
    pictureSize: DpSize = DpSize(96.dp, 64.dp),
) {
    if (picture == null && kind == null) return
    val size = if (picture != null) pictureSize else SHEET
    Box(modifier.clearAndSetSemantics {}.size(if (count > 1) size.width + COUNT_OUT else size.width, size.height)) {
        if (second != null) Held(pictureSize, 6.dp, 7f, Modifier.offset(16.dp, 6.dp)) { Shown(second, refused) }
        else if (count > 1 && kind != null) Held(SHEET, 8.dp, 7f, Modifier.offset(16.dp, 6.dp)) { Sheet(kind, refused) }
        if (picture != null) Held(pictureSize, 6.dp, -5f) { Shown(picture, refused) } else if (kind != null) Held(SHEET, 8.dp, -5f) { Sheet(kind, refused) }
        if (count > 1) Box(
            Modifier.align(Alignment.TopEnd).offset(12.dp, (-12).dp).ringed(EDGE, RoundedCornerShape(13.dp)).height(26.dp).defaultMinSize(minWidth = 26.dp)
                .background(Ditto.colors.primary, RoundedCornerShape(13.dp)).padding(horizontal = 6.dp),
            Alignment.Center,
        ) { Text("$count", style = Ditto.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold), color = Ditto.colors.onPrimary) }
    }
}

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun CarriedStack(count: Int, modifier: Modifier = Modifier, kind: CarriedKind? = null, picture: Painter? = null, second: Painter? = null, refused: Boolean = false): Unit =
    CarriedStack(count, modifier, kind, picture, second, refused, DpSize(96.dp, 64.dp))

/** One thing of a stack: [turn]ed, with an edge round it and the shadow of what is carried. */
@Composable
private fun Held(size: DpSize, radius: Dp, turn: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(radius)
    Box(modifier.rotate(turn).outerShadow(Elevation.Popup, shape).ringed(EDGE, shape).size(size).clip(shape), propagateMinConstraints = true) { content() }
}

@Composable
private fun Modifier.ringed(width: Dp, shape: Shape): Modifier = outerRing(width, Ditto.colors.surfaceHighest, shape)

@Composable
private fun Shown(picture: Painter, refused: Boolean) {
    Image(picture, null, Modifier.background(Ditto.colors.surfaceHigh), contentScale = ContentScale.Crop, colorFilter = if (refused) GREYED else null)
}

@Composable
private fun Sheet(kind: CarriedKind, refused: Boolean) {
    val (ground, ink) = with(Ditto.colors) { if (refused) surfaceBright to onSurfaceVariant else primaryContainer to onPrimaryContainer }
    Column(Modifier.background(ground), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(kind.icon, null, size = 24.dp, tint = ink)
        Text(kind.ending, style = Ditto.type.small.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.em), color = ink)
    }
}

/**
 * What letting go here would do, “Place 2 pictures”, and in a quieter voice what is left out: “Notes.docx is left out”.
 * [refused], it says why it cannot be let go, with a red edge.
 */
@Composable
public fun CarriedWords(text: String, modifier: Modifier = Modifier, more: String = "", icon: ImageVector? = null, refused: Boolean = false) {
    val shape = RoundedCornerShape(12.dp)
    val color = if (refused) Ditto.colors.error else Ditto.colors.primary
    val shown = icon ?: DittoIcons.Block.takeIf { refused }
    val style = Ditto.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp)
    Row(
        modifier.outerShadow(Elevation.Popup, shape).height(36.dp).background(Ditto.colors.surfaceHighest, shape).insideLine(1.5.dp, color, shape)
            .padding(start = if (shown != null) 10.dp else 14.dp, end = 14.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        if (shown != null) Icon(shown, null, size = 18.dp, tint = color)
        Text(text, style = style.copy(fontWeight = FontWeight.Medium), color = Ditto.colors.onSurface)
        if (more.isNotEmpty()) Text(more, style = style, color = Ditto.colors.onSurfaceVariant)
    }
}

/**
 * Hangs a [stack] ([CarriedStack]) under the pointer, which is [at] in the window's own pixels, and the [words]
 * ([CarriedWords]) at its right, or at its left where the window ends first. Above everything, and in nothing's way.
 */
@Composable
public fun CarriedAtPointer(at: Offset, words: @Composable () -> Unit, stack: @Composable () -> Unit) {
    var hung by remember { mutableStateOf(IntSize.Zero) }
    val hangs = with(LocalDensity.current) { IntOffset(at.x.roundToInt() + 4.dp.roundToPx(), at.y.roundToInt() + 42.dp.roundToPx()) }
    val gap = with(LocalDensity.current) { 22.dp.roundToPx() }
    val before = with(LocalDensity.current) { 14.dp.roundToPx() }
    Popup(remember(hangs) { placed { _, _ -> hangs } }, properties = UNTOUCHED) { Box(Modifier.onSizeChanged { hung = it }) { stack() } }
    val beside = remember(hangs, hung) {
        placed { window, own ->
            val right = hangs.x + hung.width + gap
            val x = if (right + own.width <= window.width) right else (hangs.x - before - own.width).coerceAtLeast(0)
            IntOffset(x, hangs.y + (hung.height - own.height) / 2)
        }
    }
    Popup(beside, properties = UNTOUCHED) { words() }
}

private fun placed(at: (window: IntSize, own: IntSize) -> IntOffset) = object : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = at(windowSize, popupContentSize)
}

private val UNTOUCHED = PopupProperties(focusable = false, clippingEnabled = false)

/** What a place says of what is carried over the window. */
public enum class DropPlace {
    None,
    /** One of a few places that could take it: a thin ring. */
    Could,
    /** The place that takes it if it is let go now. */
    Lit,
}

/**
 * Shows that this place takes what is carried: a row or a field by a ring and a tint; a [large] one, as a page or a card, by a wider
 * ring and a glow round it. [inside] is for the whole window, which has no room round it: ring and glow lie within its edge.
 */
public fun Modifier.takesDrop(state: DropPlace, large: Boolean = false, shape: Shape = RoundedCornerShape(8.dp), inside: Boolean = false): Modifier = composed {
    val color = Ditto.colors.primary
    when {
        state == DropPlace.None -> Modifier
        state == DropPlace.Could -> if (inside) Modifier.overLine(1.dp, color, shape) else Modifier.outerRing(1.dp, color, shape)
        inside -> Modifier.shines(color.copy(alpha = 0.2f), shape, inside = true).overLine(3.dp, color, shape)
        large -> Modifier.shines(color.copy(alpha = 0.3f), shape, inside = false).outerRing(3.dp, color, shape)
        else -> Modifier.outerRing(2.dp, color, shape, tint = 0.12f)
    }
}

/**
 * A glow of [color] from the edge of [shape] to 40 away from it, round it or [inside] it. In lines one over the other, not a
 * shadow: Compose cuts those off before they have faded, which shows where they are as light as this.
 */
private fun Modifier.shines(color: Color, shape: Shape, inside: Boolean): Modifier = drawWithCache {
    val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val reach = 40.dp.toPx()
    fun at(step: Int) = (1f - step.toFloat() / GLOW_STEPS).let { it * it }
    val lines = (1..GLOW_STEPS).map { color.copy(alpha = color.alpha * (at(it - 1) - at(it))) to Stroke(reach * 2 * it / GLOW_STEPS, join = StrokeJoin.Round) }
    onDrawWithContent {
        drawContent()
        clipPath(edge, if (inside) ClipOp.Intersect else ClipOp.Difference) { lines.forEach { (light, line) -> drawPath(edge, light, style = line) } }
    }
}

private const val GLOW_STEPS = 20

/** Lights the row or tab that lies at [place] as [takesDrop] does: a ring of 2 just outside it, and a tint over it. */
internal fun DrawScope.lights(place: Rect, color: Color) {
    val round = 8.dp.toPx()
    drawRoundRect(color, place.topLeft, place.size, CornerRadius(round), alpha = 0.12f)
    val ring = place.inflate(1.dp.toPx())
    drawRoundRect(color, ring.topLeft, ring.size, CornerRadius(round + 1.dp.toPx()), Stroke(2.dp.toPx()))
}

/** A ring just outside [shape], and over what is in it a [tint] of its colour. */
private fun Modifier.outerRing(width: Dp, color: Color, shape: Shape, tint: Float = 0f): Modifier = drawWithCache {
    val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val line = Stroke(width.toPx() * 2)
    onDrawWithContent {
        drawContent()
        if (tint > 0f) drawPath(edge, color.copy(alpha = tint))
        clipPath(edge, ClipOp.Difference) { drawPath(edge, color, style = line) }
    }
}

/** A line just inside [shape], over what is in it. */
private fun Modifier.overLine(width: Dp, color: Color, shape: Shape): Modifier = drawWithCache {
    val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val line = Stroke(width.toPx() * 2)
    onDrawWithContent {
        drawContent()
        clipPath(edge) { drawPath(edge, color, style = line) }
    }
}

private val SHEET = DpSize(72.dp, 84.dp)
private val EDGE = 3.dp

/** How far the number reaches past the first thing's side. */
private val COUNT_OUT = 14.dp
private val GREYED = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f); timesAssign(ColorMatrix().apply { setToScale(0.62f, 0.62f, 0.62f, 1f) }) })
