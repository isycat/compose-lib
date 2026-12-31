package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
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
    else {
        var cut by remember { mutableStateOf(false) }
        BasicText(
            text, modifier.tellsWhole(text, cut), style.merge(color = color, textAlign = align),
            {
                cut = it.hasVisualOverflow
                onLayout?.invoke(it)
            },
            TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines,
        )
    }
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
    var cut by remember { mutableStateOf(false) }
    BasicText(
        drawn, modifier.tellsWhole(text.text, cut), style.merge(color = color, textAlign = align),
        {
            cut = it.hasVisualOverflow
            onLayout?.invoke(it)
        },
        TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines,
    )
}

/** [icon] in the text's colour. Its [label] is what a screen reader says, null where words beside it say the same. */
@Composable
public fun Icon(icon: ImageVector, label: String?, modifier: Modifier = Modifier, size: Dp = Ditto.sizes.icon, tint: Color = Ditto.quietInk) {
    val pictures = LocalIconPictures.current
    if (pictures != null && tint != Color.Unspecified && remember(icon) { IconPictures.holds(icon) }) {
        val named = if (label == null) modifier.size(size) else modifier.size(size).semantics {
            contentDescription = label
            role = Role.Image
        }
        return Spacer(named.then(Pictured(icon, tint, pictures)))
    }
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
            // Listens at once: a turn of the dispatcher for each is felt where a window opens with hundreds.
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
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
    val kept = LocalShadows.current
    then(remember(elevation, shape, share, kept) { Modifier.outerShadow(elevation, shape, share, kept) })
}

private fun Modifier.outerShadow(elevation: Elevation, shape: Shape, share: Float, kept: Shadows?): Modifier =
    outside(shape, elevation.shadows(share), kept)

/** Its shadows, with [share] of their strength. */
internal fun Elevation.shadows(share: Float): List<Shadow> = shadows.map { shadowOf(it.blur.dp, Color.Black.copy(alpha = it.alpha * share), DpOffset(0.dp, it.down.dp)) }

/** Past three deviations nothing of a blur is left, and Compose's is 0.577 of the radius. */
internal fun Density.reachOf(shadow: Shadow): Int = ceil(shadow.radius.toPx() * 0.577f * 3).toInt() + 2

/** The radii of [shape]'s corners at [size]; null where it is more than a rectangle with those. */
internal fun DrawScope.corners(shape: Shape, size: Size): List<CornerRadius>? = when (val outline = shape.createOutline(size, layoutDirection, this)) {
    is Outline.Rounded -> outline.roundRect.run { listOf(topLeftCornerRadius, topRightCornerRadius, bottomLeftCornerRadius, bottomRightCornerRadius) }
    is Outline.Rectangle -> listOf(CornerRadius.Zero)
    is Outline.Generic -> null
}

/**
 * Shadows blurred once and kept, for whatever has the same corners: Compose's painter blurs the whole of one again each
 * time it draws, which costs more than all else in a menu or a list of suggestions, that open and change their size as
 * one types. Only as much is blurred as holds the corners, and its middle is stretched.
 */
internal class Shadows {
    private data class Asked(val shape: Shape, val blur: Dp, val size: IntSize, val density: Float, val towards: LayoutDirection)

    private val made = LinkedHashMap<Asked, ImageBitmap>()

    /** Draws [shadow] of a caster of [shape], as large as what is drawn on. */
    fun draw(on: DrawScope, shape: Shape, shadow: Shadow) = with(on) {
        val reach = reachOf(shadow)
        val corners = corners(shape, size)
        val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
        // A size between two pixels, or a shape of its own, is drawn as it is.
        if (corners == null || size.width != whole.width.toFloat() || size.height != whole.height.toFloat()) return with(DropShadowPainter(shape, shadow)) { draw(size) }
        val least = 2 * (ceil(corners.maxOf { maxOf(it.x, it.y) }).toInt() + reach) + 1
        // Corners that are a share of the size are other ones on a smaller caster: that is then blurred whole.
        val caster = IntSize(minOf(whole.width, least), minOf(whole.height, least)).takeIf { it == whole || corners(shape, Size(it.width.toFloat(), it.height.toFloat())) == corners } ?: whole
        val image = of(Asked(shape, shadow.radius, caster, density, layoutDirection), this, reach)
        val tint = ColorFilter.tint(shadow.color)
        val across = pieces(whole.width, caster.width, reach)
        val down = pieces(whole.height, caster.height, reach)
        translate((shadow.offset.x.toPx()).roundToInt().toFloat() - reach, (shadow.offset.y.toPx()).roundToInt().toFloat() - reach) {
            for (y in down) for (x in across) drawImage(
                image, IntOffset(x.from, y.from), IntSize(x.length, y.length), IntOffset(x.to, y.to), IntSize(x.drawn, y.drawn), colorFilter = tint, filterQuality = FilterQuality.None,
            )
        }
    }

    private class Piece(val from: Int, val length: Int, val to: Int, val drawn: Int)

    /** One side of the picture in its pieces: whole where it is as long as it was blurred, else its ends and the pixel between them stretched. */
    private fun pieces(whole: Int, blurred: Int, reach: Int): List<Piece> {
        val picture = blurred + reach * 2
        if (whole == blurred) return listOf(Piece(0, picture, 0, picture))
        val end = picture / 2
        return listOf(Piece(0, end, 0, end), Piece(end, 1, end, whole - blurred + 1), Piece(end + 1, picture - end - 1, end + 1 + whole - blurred, picture - end - 1))
    }

    private fun of(asked: Asked, density: Density, reach: Int): ImageBitmap {
        val image = made.remove(asked) ?: ImageBitmap(asked.size.width + reach * 2, asked.size.height + reach * 2, ImageBitmapConfig.Alpha8).also { image ->
            val still = Shadow(radius = asked.blur, color = Color.Black)
            CanvasDrawScope().draw(density, asked.towards, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
                translate(reach.toFloat(), reach.toFloat()) { with(DropShadowPainter(asked.shape, still)) { draw(Size(asked.size.width.toFloat(), asked.size.height.toFloat())) } }
            }
        }
        made[asked] = image
        if (made.size > MOST_SHADOWS) made.remove(made.keys.first())
        return image
    }
}

private const val MOST_SHADOWS = 16

internal val LocalShadows: ProvidableCompositionLocal<Shadows?> = staticCompositionLocalOf { null }

private fun shadowShare(colors: DittoColors): Float = if (colors === LightColors) LIGHT_SHARE else 1f

/** The soft glow round what ends in an answer. */
internal fun Modifier.glow(color: Color, shape: Shape, kept: Shadows? = null): Modifier = outside(shape, listOf(shadowOf(18.dp, color.copy(alpha = 0.22f), DpOffset.Zero)), kept)

/** Compose's shadows spread by [Shadow.radius] × 0.577, CSS's by half their blur. */
private fun shadowOf(blur: Dp, color: Color, offset: DpOffset) = Shadow(radius = blur * 0.866f, color = color, offset = offset)

private const val LIGHT_SHARE = 0.43f

/** Keep what this gives for as long as nothing in it changes ([remember]). */
private fun Modifier.outside(shape: Shape, shadows: List<Shadow>, kept: Shadows?): Modifier = drawWithCache {
    val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val blurred = kept ?: Shadows()
    onDrawBehind { clipPath(edge, ClipOp.Difference) { shadows.forEach { blurred.draw(this, shape, it) } } }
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
public fun Modifier.floating(kind: Floating, shape: Shape = RoundedCornerShape(kind.radius)): Modifier = floating(kind, shape, bare = false)

/** [bare], what is laid on it brings the grounds: here is only what lies behind, blurred where that is on. */
internal fun Modifier.floating(kind: Floating, shape: Shape, bare: Boolean): Modifier = then(CoverElement).composed {
    val colors = Ditto.colors
    val oneOff = kind == Floating.OneOff
    val kept = LocalShadows.current
    val backdrop = LocalBackdrop.current.takeIf { kind == Floating.Dialog && LocalBlurDialogs.current && colors.dialog.alpha < 1f }
    val shade = LocalShade.current
    // Only the largest of them: the others are drawn for little, and would each keep a picture.
    val pictures = LocalPictures.current.takeIf { kind == Floating.Dialog }
    then(
        remember(kind, shape, colors, backdrop, kept, pictures, shade, bare) {
            val glass = if (bare) Color.Transparent else colors.glass
            val pictured = pictures != null && kept != null
            val round = if (pictured) Modifier.surface(shape, kind.elevation, shadowShare(colors), colors.line, if (backdrop == null) glass else Color.Transparent, kept, pictures)
            else Modifier
                .outerShadow(kind.elevation, shape, shadowShare(colors), kept)
                .then(if (oneOff) Modifier.glow(colors.primary, shape, kept) else Modifier)
                .drawOutsideLine(shape, if (oneOff) 2.dp else 1.dp, if (oneOff) colors.lineTool else colors.line)
            round.clip(shape)
                .then(if (backdrop != null) Modifier.blurredBehind(backdrop, if (bare) Color.Transparent else colors.dialog, glass, shade) else if (pictured) Modifier else Modifier.background(glass))
                .keepsPointer()
        },
    )
}

/** Takes part in every pointer event, and uses none: without it a press on a blank place would go to what lies under it. */
private fun Modifier.keepsPointer() = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

/** Tells what lies on a floating surface so, for the fills that depend on it. */
@Composable
public fun FloatingContent(content: @Composable () -> Unit): Unit = FloatingContent(blurred = false, content)

/** As [FloatingContent], on a [Floating.Dialog]: its ground is see-through while it blurs what is behind it, whatever the panels' is. */
@Composable
internal fun DialogContent(content: @Composable () -> Unit) =
    FloatingContent(blurred = LocalBackdrop.current != null && LocalBlurDialogs.current && Ditto.colors.dialog.alpha < 1f, content)

@Composable
private fun FloatingContent(blurred: Boolean, content: @Composable () -> Unit) {
    // What opens from a panel is no part of it: a colour in a dialog opens beside its own field.
    CompositionLocalProvider(LocalGround provides Ground.Glass, LocalOnBlur provides blurred, LocalLifted provides false, LocalInk provides Color.Unspecified, LocalPanelAround provides null, LocalPanelSized provides false, LocalPanelInside provides null, LocalInHeading provides false, LocalUnfolded provides null, content = content)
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

/** A line just inside [shape] and over what is in it, as fine as [drawOutsideLine] draws it: nothing around can cut it off. */
internal fun Modifier.drawInsideLine(shape: Shape, width: Dp, color: Color): Modifier = drawWithCache {
    val outer = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val stroke = Stroke(width.toPx() * 2)
    onDrawWithContent {
        drawContent()
        clipPath(outer) { drawPath(outer, color, style = stroke) }
    }
}

/** A line just inside [shape], so nothing moves as it comes and goes. */
internal fun Modifier.insideLine(width: Dp, color: Color, shape: Shape): Modifier = if (color.alpha == 0f) this else border(width, color, shape)
