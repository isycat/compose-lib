package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupPositionProvider

/** The cut text the pointer rests on, whole. The theme shows it, so that no row makes room for a tooltip among its parts. */
internal class CutTexts {
    var shown: CutText? by mutableStateOf(null)
}

internal class CutText(val whole: String, val place: IntRect)

/** Null where a tooltip around the text says something already. */
internal val LocalCutTexts = compositionLocalOf<CutTexts?> { null }

/** Shows [whole] as the pointer rests on what this is on, where that is [cut]. */
@Composable
internal fun Modifier.tellsWhole(whole: String, cut: Boolean): Modifier {
    val texts = LocalCutTexts.current
    if (!cut || texts == null || whole.isEmpty()) return this
    val open = remember { mutableStateOf(false) }
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (open.value) DisposableEffect(texts, whole) {
        val at = place[0]?.takeIf { it.isAttached }
        val shown = at?.let { CutText(whole, IntRect(it.positionInWindow().round(), it.size)) }
        texts.shown = shown
        onDispose { if (texts.shown === shown) texts.shown = null }
    }
    return onPlaced { place[0] = it }.then(Rests(open, shows = true, warmed = true, wait = DittoMotion.TIP, told = false))
}

/** The tooltip of the [texts] a theme has in it. */
@Composable
internal fun CutTextTip(texts: CutTexts) {
    val text = texts.shown ?: return
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    Layer(remember(text, gap) { At(text.place, Beside(Side.Below, Along.Middle, gap, gap)) }) { TooltipBody(text.whole, emptyList()) }
}

/** As [place] puts it, for something at [anchor] in the window and not where the popup is called. */
private class At(private val anchor: IntRect, private val place: PopupPositionProvider) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        place.calculatePosition(anchor, windowSize, layoutDirection, popupContentSize)
}
