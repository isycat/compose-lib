package com.isycat.compose.graph

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.NodeGrounds
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

public enum class SocketShape { Disc, Diamond, Square }

/**
 * What flows along a wire: its colour says the kind, its shape the family. Each graph keeps the kinds its program has.
 * One that draws sockets of its own, as the sound editor's jacks, draws them in [socket] and its wires' ends in [plug].
 */
public open class SocketKind(public val name: String, public val color: Color, public val shape: SocketShape = SocketShape.Disc) {
    /** How far out of its socket a wire starts, where a plug stands in it. */
    public open val plugLength: Dp get() = 0.dp

    /** The socket at [at], [radius] big: full with a wire in it, an outline on [ground] without. */
    public open fun DrawScope.socket(at: Offset, radius: Float, wired: Boolean, ground: Color, color: Color) {
        val line = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round)
        val inner = radius - line.width / 2
        val path = Path().apply {
            when (shape) {
                SocketShape.Disc -> addOval(Rect(at, inner))
                SocketShape.Square -> addRect(Rect(at, inner * 0.9f))
                SocketShape.Diamond -> (radius * 1.04f).let { r ->
                    moveTo(at.x, at.y - r)
                    lineTo(at.x + r, at.y)
                    lineTo(at.x, at.y + r)
                    lineTo(at.x - r, at.y)
                    close()
                }
            }
        }
        drawPath(path, if (wired) color else ground)
        drawPath(path, color, style = line)
    }

    /** The end of a wire in the socket at [at]; it leaves to the right of an [output], to the left of an input. */
    public open fun DrawScope.plug(at: Offset, output: Boolean, scale: Float) {}
}

/** What a node does, said by the ground of its title. */
public enum class NodeWork {
    Makes, Reads, Maths, Shapes, Changes, Joins, Result,
    ;

    internal val color get() = NodeGrounds[ordinal]
}

/** A row of a node, by its [key]. */
public sealed interface NodeRow {
    public val key: Any
    public val name: String

    /** Something let in. While nothing is wired to it, it shows its value in [field]. */
    public class Input(override val key: Any, override val name: String, public val kind: SocketKind, public val field: (@Composable () -> Unit)? = null) : NodeRow

    /** Something given out. */
    public class Output(override val key: Any, override val name: String, public val kind: SocketKind) : NodeRow

    /** Something set on the node that no wire can give. */
    public class Setting(override val key: Any, override val name: String, public val field: @Composable () -> Unit) : NodeRow
}

/** A box of a graph, its corner [at] a place of the canvas, in dp at 100%. */
public class GraphNode(
    public val key: Any,
    public val name: String,
    public val at: Offset,
    public val work: NodeWork,
    public val rows: List<NodeRow>,
    public val icon: ImageVector? = null,
    /** What it is, where its name is one it was given. */
    public val kind: String = "",
    /** 160 to 240. */
    public val width: Dp = 208.dp,
    /** What is wrong with it, shown on it. */
    public val trouble: String = "",
    /** Passed over: it is there, and does nothing. */
    public val off: Boolean = false,
    /** What it makes, under its rows. */
    public val picture: (@Composable () -> Unit)? = null,
)

/** A row of a node: where a wire ends. */
public data class Socket(public val node: Any, public val row: Any)

/** From an output to an input. */
public data class Wire(public val from: Socket, public val to: Socket)

/** Where a graph's canvas is looked at: its own 0,0 at [pan] pixels of the view, and how near it is, 1 at 100%. */
@Stable
public class GraphLook(pan: Offset = Offset(40f, 40f), zoom: Float = 1f) {
    public var pan: Offset by mutableStateOf(pan)
    public var zoom: Float by mutableStateOf(zoom)
    internal val sizes = mutableMapOf<Any, Size>()
    internal var view = Size.Zero
    internal var density = 1f
    internal val scale get() = zoom * density

    public fun onCanvas(screen: Offset): Offset = (screen - pan) / scale
    public fun onScreen(canvas: Offset): Offset = canvas * scale + pan

    /** Nearer or farther by [factor], what is under [screen] staying there. */
    public fun zoomAt(screen: Offset, factor: Float) {
        val under = onCanvas(screen)
        zoom = (zoom * factor).coerceIn(0.15f, 2.5f)
        pan = screen - under * scale
    }

    /** Shows the whole of [nodes], no nearer than 100%. */
    public fun fit(nodes: List<GraphNode>) {
        if (nodes.isEmpty() || view.width <= 0f) return
        val around = nodes.map(::boxOf).reduce { a, b -> Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom)) }
        val room = Size(view.width / density - 96, view.height / density - 96)
        zoom = minOf(1f, room.width / around.width, room.height / around.height).coerceIn(0.15f, 2.5f)
        pan = Offset(view.width / 2, view.height / 2) - around.center * scale
    }

    internal fun boxOf(node: GraphNode) = Rect(node.at, sizes[node.key] ?: Size(node.width.value, HEAD + 2 * PAD + ROW * node.rows.size))
}

internal const val HEAD = 32f
internal const val ROW = 28f
internal const val PAD = 4f

/** Where the socket of the row [index] is on its node's edge. */
internal fun GraphNode.socketAt(index: Int, at: Offset = this.at): Offset = at + Offset(if (rows[index] is NodeRow.Output) width.value else 0f, HEAD + PAD + ROW * (index + 0.5f))

internal val NodeRow.socketKind: SocketKind?
    get() = when (this) {
        is NodeRow.Input -> kind
        is NodeRow.Output -> kind
        is NodeRow.Setting -> null
    }

/** The curve of a wire, level as it leaves and as it arrives, [scale] pixels to a dp. */
internal class Curve(private val from: Offset, private val to: Offset, scale: Float) {
    private val bend = max(40f * scale, abs(to.x - from.x) / 2)

    fun path() = Path().apply {
        moveTo(from.x, from.y)
        cubicTo(from.x + bend, from.y, to.x - bend, to.y, to.x, to.y)
    }

    private fun at(t: Float): Offset {
        val u = 1 - t
        return from * (u * u * u) + Offset(from.x + bend, from.y) * (3 * u * u * t) + Offset(to.x - bend, to.y) * (3 * u * t * t) + to * (t * t * t)
    }

    private val points = List(25) { at(it / 24f) }

    fun crosses(a: Offset, b: Offset) = points.zipWithNext().any { (c, d) -> side(a, b, c) != side(a, b, d) && side(c, d, a) != side(c, d, b) }
    fun touches(box: Rect) = points.any(box::contains)
    fun near(point: Offset, reach: Float) = points.zipWithNext().any { (a, b) ->
        val along = b - a
        val share = (((point - a).x * along.x + (point - a).y * along.y) / along.getDistanceSquared().coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
        (point - a - along * share).getDistance() <= reach
    }

    private fun side(a: Offset, b: Offset, p: Offset) = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x) > 0
}
