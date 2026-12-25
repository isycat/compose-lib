package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Text in the theme's own style and colour, on one line and cut at its end unless [lines] says otherwise. */
@Composable
public fun Text(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Ditto.type.body,
    color: Color = Ditto.ink,
    lines: Int = 1,
    align: TextAlign = TextAlign.Unspecified,
    onLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    // Plain text is laid out for less than text with parts.
    if (LocalSigns.current != null) Text(AnnotatedString(text), modifier, style, color, lines, align, onLayout)
    else BasicText(text, modifier, style.merge(color = color, textAlign = align), onLayout, TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines)
}

/** [Text] with parts of it in styles of their own. */
@Composable
public fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = Ditto.type.body,
    color: Color = Ditto.ink,
    lines: Int = 1,
    align: TextAlign = TextAlign.Unspecified,
    onLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val signs = LocalSigns.current
    val drawn = remember(text, signs) { signs?.drawn(text) ?: text }
    BasicText(drawn, modifier, style.merge(color = color, textAlign = align), onLayout, TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines)
}

/** [icon] in the text's colour. Its [label] is what a screen reader says, null where words beside it say the same. */
@Composable
public fun Icon(icon: ImageVector, label: String?, modifier: Modifier = Modifier, size: Dp = Ditto.sizes.icon, tint: Color = Ditto.quietInk) {
    Image(icon, label, modifier.size(size), colorFilter = if (tint == Color.Unspecified) null else ColorFilter.tint(tint))
}

/** Lays the theme's violet step over what is under the pointer, and a stronger one while it is pressed. */
internal class StateLayer(private val colors: DittoColors) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource, colors)
    override fun equals(other: Any?): Boolean = other is StateLayer && other.colors === colors
    override fun hashCode(): Int = colors.hashCode()

    private class Node(private val source: InteractionSource, private val colors: DittoColors) : Modifier.Node(), DrawModifierNode {
        private var hovers = 0
        private var presses = 0
        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is HoverInteraction.Enter -> hovers++
                        is HoverInteraction.Exit -> hovers--
                        is PressInteraction.Press -> presses++
                        is PressInteraction.Release, is PressInteraction.Cancel -> presses--
                        is FocusInteraction -> return@collect
                    }
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            if (presses > 0) drawRect(colors.statePressed) else if (hovers > 0) drawRect(colors.stateHover)
            drawContent()
        }
    }
}

/** How far above what is behind it something floats. */
public enum class Elevation(internal val shadows: List<DropShadow>) {
    /** Panels, bars, tooltips. */
    Panel(listOf(DropShadow(2, 6, 0.30f), DropShadow(6, 20, 0.28f))),
    /** Menus, dialogs, what is carried. */
    Popup(listOf(DropShadow(6, 16, 0.38f), DropShadow(18, 48, 0.42f))),
}

/** A shadow [down] below its caster and [blur] wide, both in dp, as the standard's own CSS writes them. */
internal class DropShadow(val down: Int, val blur: Int, val alpha: Float)

/**
 * A shadow drawn only outside [shape]: under a see-through surface it would show as a dark middle in a lighter rim.
 */
public fun Modifier.outerShadow(elevation: Elevation, shape: Shape): Modifier = composed {
    val share = shadowShare(Ditto.colors)
    then(remember(elevation, shape, share) { Modifier.outerShadow(elevation, shape, share) })
}

private fun Modifier.outerShadow(elevation: Elevation, shape: Shape, share: Float): Modifier =
    outside(shape, elevation.shadows.map { shadowOf(it.blur.dp, Color.Black.copy(alpha = it.alpha * share), DpOffset(0.dp, it.down.dp)) })

private fun shadowShare(colors: DittoColors): Float = if (colors === LightColors) LIGHT_SHARE else 1f

/** The soft glow round what ends in an answer. */
internal fun Modifier.glow(color: Color, shape: Shape): Modifier = outside(shape, listOf(shadowOf(18.dp, color.copy(alpha = 0.22f), DpOffset.Zero)))

/** Compose's shadows spread by [Shadow.radius] × 0.577, CSS's by half their blur. */
private fun shadowOf(blur: Dp, color: Color, offset: DpOffset) = Shadow(radius = blur * 0.866f, color = color, offset = offset)

private const val LIGHT_SHARE = 0.43f

/** Keep what this gives for as long as nothing in it changes ([remember]): its blurs are made anew for each one. */
private fun Modifier.outside(shape: Shape, shadows: List<Shadow>): Modifier = drawWithCache {
    val painters = shadows.map { DropShadowPainter(shape, it) }
    val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawBehind { clipPath(edge, ClipOp.Difference) { painters.forEach { with(it) { draw(size) } } } }
}

/** What a floating surface is. All but [Dialog] stand on one ground. */
public enum class Floating(internal val radius: Dp, internal val elevation: Elevation) {
    Panel(12.dp, Elevation.Panel),
    /** A panel or question that ends in an answer: the coloured outline and its glow. */
    OneOff(12.dp, Elevation.Panel),
    Bar(12.dp, Elevation.Panel),
    Tooltip(8.dp, Elevation.Panel),
    Menu(16.dp, Elevation.Popup),
    Dialog(18.dp, Elevation.Popup),
}

/**
 * The ground, line, corners and shadow of everything that floats, and the only place any of them is drawn. What is
 * laid on it is told so ([Ditto.ground]) by [FloatingContent]. Its blank places keep the pointer from what is under it.
 */
public fun Modifier.floating(kind: Floating, shape: Shape = RoundedCornerShape(kind.radius)): Modifier = composed {
    val colors = Ditto.colors
    val oneOff = kind == Floating.OneOff
    val backdrop = LocalBackdrop.current.takeIf { kind == Floating.Dialog && LocalBlurDialogs.current && colors.dialog.alpha < 1f }
    then(
        remember(kind, shape, colors, backdrop) {
            Modifier
                .outerShadow(kind.elevation, shape, shadowShare(colors))
                .then(if (oneOff) Modifier.glow(colors.primary, shape) else Modifier)
                .drawOutsideLine(shape, if (oneOff) 2.dp else 1.dp, if (oneOff) colors.lineTool else colors.line)
                .clip(shape)
                .then(if (backdrop != null) Modifier.blurredBehind(backdrop, colors.glass) else Modifier)
                .background(if (backdrop != null) colors.dialog else colors.glass)
                .keepsPointer()
        },
    )
}

/** Takes part in every pointer event, and uses none: without it a press on a blank place would go to what lies under it. */
private fun Modifier.keepsPointer() = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

/** Tells what lies on a floating surface so, for the fills that depend on it. */
@Composable
public fun FloatingContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGround provides Ground.Glass, LocalInk provides Color.Unspecified, content = content)
}

/** A card's ground on the window: a step of tone, 16 corners, no line. What lies on it is told so. */
public fun Modifier.card(shape: Shape = RoundedCornerShape(16.dp)): Modifier = composed { clip(shape).background(Ditto.colors.card) }

@Composable
public fun CardContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGround provides Ground.Card, content = content)
}

/** A line just outside [shape], so it takes nothing from what is inside and never doubles with a see-through ground. */
internal fun Modifier.drawOutsideLine(shape: Shape, width: Dp, color: Color): Modifier = drawWithCache {
    val line = width.toPx()
    val inner = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val stroke = Stroke(line * 2)
    onDrawBehind { clipPath(inner, ClipOp.Difference) { drawPath(inner, color, style = stroke) } }
}

/** A line just inside [shape], so nothing moves as it comes and goes. */
internal fun Modifier.insideLine(width: Dp, color: Color, shape: Shape): Modifier = if (color.alpha == 0f) this else border(width, color, shape)
