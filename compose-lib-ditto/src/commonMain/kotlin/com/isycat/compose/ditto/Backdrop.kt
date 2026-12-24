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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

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

/** Draws what lies behind this, blurred; [ground] alone where this is itself part of that. */
internal fun Modifier.blurredBehind(backdrop: Backdrop, ground: Color): Modifier = composed {
    var at by remember { mutableStateOf(Offset.Zero) }
    var within by remember { mutableStateOf(true) }
    val blurred = rememberGraphicsLayer()
    onGloballyPositioned {
        at = it.positionInRoot()
        within = backdrop.holds(it)
    }.drawWithContent {
        if (within) {
            drawRect(ground)
            return@drawWithContent drawContent()
        }
        val from = backdrop.at - at
        blurred.renderEffect = BlurEffect(BLUR.toPx(), BLUR.toPx(), TileMode.Clamp)
        blurred.record { translate(from.x, from.y) { drawLayer(backdrop.layer) } }
        drawLayer(blurred)
        drawContent()
    }
}

private val BLUR = 24.dp
