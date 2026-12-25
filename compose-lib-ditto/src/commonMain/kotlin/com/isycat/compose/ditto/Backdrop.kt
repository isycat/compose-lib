package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.SamplingMode

/** What lies behind a window's dialogs, kept as drawn so that a dialog can blur it. */
internal class Backdrop(val layer: GraphicsLayer) {
    var at by mutableStateOf(Offset.Zero)
    var place: LayoutCoordinates? = null

    /** Whether [coordinates] are in what is kept: a dialog there cannot blur it, being part of it. */
    fun holds(coordinates: LayoutCoordinates): Boolean = generateSequence(coordinates) { it.parentCoordinates }.any { it === place }
}

internal val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Holds a window's [content] and, over it, its [dialogs], which blur what they lie on. Dialogs are drawn here and not
 * in a popup of their own, since a popup's layer cannot see the window's. Where a window shows its dialogs otherwise
 * nothing is blurred and they take the panels' ground.
 */
@Composable
public fun DialogLayer(modifier: Modifier = Modifier, dialogs: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    val backdrop = rememberBackdrop()
    Box(modifier) {
        Box(Modifier.matchParentSize().keptIn(backdrop), content = content)
        CompositionLocalProvider(LocalBackdrop provides backdrop) { dialogs() }
    }
}

/**
 * Holds a window's [content] where its dialogs are popups that the same surface draws, as all are but on Android: opened from
 * anywhere in it, they blur it as those of a [DialogLayer] do. A dialog that is no popup would lie behind itself, and blurs nothing.
 */
@Composable
public fun BehindPopups(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val backdrop = rememberBackdrop()
    Box(modifier.keptIn(backdrop), propagateMinConstraints = true) { CompositionLocalProvider(LocalBackdrop provides backdrop, content) }
}

@Composable
private fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

private fun Modifier.keptIn(backdrop: Backdrop) = onGloballyPositioned {
    backdrop.place = it
    backdrop.at = it.positionInRoot()
}.drawWithContent {
    backdrop.layer.record { this@drawWithContent.drawContent() }
    drawLayer(backdrop.layer)
}

/**
 * Fills this with what lies behind it, blurred, and [over] on that; on [ground] where this is itself part of it.
 * It is blurred again in each frame, since what scrolls or plays there on a layer of its own tells nobody that it changed.
 */
internal fun Modifier.blurredBehind(backdrop: Backdrop, over: Color, ground: Color): Modifier = composed {
    var at by remember { mutableStateOf(Offset.Zero) }
    var within by remember { mutableStateOf(true) }
    val blurred = rememberGraphicsLayer()
    onGloballyPositioned {
        at = it.positionInRoot()
        within = backdrop.holds(it)
    }.drawWithCache {
        if (size.isEmpty()) return@drawWithCache onDrawBehind { }
        val blur = Blur(size, BLUR.toPx(), over)
        onDrawBehind {
            if (within) {
                drawRect(ground)
                return@onDrawBehind drawRect(over)
            }
            val from = backdrop.at - at
            blurred.renderEffect = blur.effect
            blurred.record {
                scale(blur.across, blur.down, Offset.Zero) { translate(from.x, from.y) { drawLayer(backdrop.layer) } }
            }
            drawLayer(blurred)
        }
    }
}

/**
 * A blur of [radius] with [over] on it, for something of [size] that is drawn smaller by [across] and [down]. Only a
 * quarter of its width and height is blurred, which looks the same and takes a small part of the time without a graphics card.
 */
private class Blur(size: Size, radius: Float, over: Color) {
    private val wide = ceil(size.width / SMALLER).toInt().coerceAtLeast(1)
    private val high = ceil(size.height / SMALLER).toInt().coerceAtLeast(1)

    // Drawn at half its size and halved once more: each pixel is then the mean of those it stands for, and text keeps its weight.
    val across = wide * 2 / size.width
    val down = high * 2 / size.height

    val effect: RenderEffect = run {
        val halved = ImageFilter.makeMatrixTransform(Matrix33.makeScale(0.5f, 0.5f), SamplingMode.LINEAR, null)
        // Compose's own blurs deviate by so much of their radius.
        val deviation = radius * 0.57735f + 0.5f
        val blurred = ImageFilter.makeBlur(deviation * across / 2, deviation * down / 2, FilterTileMode.CLAMP, halved, IRect.makeWH(wide, high))
        val filled = ImageFilter.makeColorFilter(ColorFilter.makeBlend(over.toArgb(), BlendMode.SRC_OVER), blurred, null)
        ImageFilter.makeMatrixTransform(Matrix33.makeScale(2 / across, 2 / down), SamplingMode.LINEAR, filled).asComposeRenderEffect()
    }
}

private const val SMALLER = 4
private val BLUR = 24.dp
