package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import kotlin.math.pow
import kotlin.math.roundToInt

/** What a graph does as its canvas is used. Each is one undo step. */
public interface GraphActions {
    public fun onChoose(nodes: Set<Any>)

    /** [nodes] go [by] so far, in dp of the canvas. */
    public fun onMove(nodes: Set<Any>, by: Offset)

    /** A wire was let go on a socket, [instead] of the one it was before if it was pulled off another input. */
    public fun onWire(wire: Wire, instead: Wire?)

    /** Cut with Shift, or pulled off and let go on empty ground. */
    public fun onCut(wires: List<Wire>)

    /** [node] was dropped on [wire], having gone [by] so far: it goes in between. */
    public fun onInsert(node: Any, wire: Wire, by: Offset) {}

    /** [node] was dragged out with Alt: what it was wired between closes behind it. */
    public fun onTakeOut(node: Any, by: Offset) {}

    /** A wire [from] a socket was let go on empty ground, at a place of the canvas: a small search of the nodes that fit. */
    public fun onSearch(at: Offset, from: Socket) {}

    /** [node] was pressed twice: to name it, or to go into it. */
    public fun onOpen(node: Any) {}

    /** The ground was pressed twice at a place of the canvas, or a wire, which the new node then goes [on]; with Shift it is only to be a [bend] of it. */
    public fun onAdd(at: Offset, on: Wire?, bend: Boolean) {}

    /** Why nothing may flow [from] this output to that input; null where it may. Asked of every socket as a wire is pulled. */
    public fun refuses(from: Socket, to: Socket): String? = null

    /** Whether [node] can stand in the middle of [wire]. */
    public fun fits(node: Any, wire: Wire): Boolean = false
}

/**
 * What the pointer has hold of on a canvas. Values alone: the pointer resting where it was, which Compose tells again
 * after each layout, then draws nothing anew.
 */
private sealed interface Held {
    /** A wire's loose end, [at] a place of the view: its other end is in [fixed], which is an [output] or an input. */
    data class Pulled(val fixed: Socket, val output: Boolean, val off: Wire?, val at: Offset, val over: Socket?, val why: String?) : Held

    data class Moved(val nodes: Set<Any>, val by: Offset, val out: Boolean, val into: Wire?) : Held
    data class Boxed(val from: Offset, val to: Offset) : Held
    data class Cutting(val from: Offset, val to: Offset) : Held
}

@Stable
private class Canvas(val look: GraphLook) {
    /** By their keys, in the order they lie. */
    var nodes: Map<Any, GraphNode> = emptyMap()
    var wires: List<Wire> = emptyList()
    var chosen: Set<Any> = emptySet()
    lateinit var actions: GraphActions
    var held: Held? by mutableStateOf(null)
    /** The list of the nodes that lie over each other under a press held still. */
    val stack = HeldPress()
    /** The node that the list points at. */
    var lit: Any? by mutableStateOf(null)

    /** Where [node] is now, on the canvas, with what it is dragged by. */
    fun at(node: GraphNode): Offset = (held as? Held.Moved)?.takeIf { node.key in it.nodes }?.let { node.at + it.by } ?: node.at

    /** Where the wires of [socket] end on the view; null where its row is gone. */
    fun placeOf(socket: Socket, nodes: Map<Any, GraphNode> = this.nodes): Pair<Offset, SocketKind>? {
        val node = nodes[socket.node] ?: return null
        val index = node.rows.indexOfFirst { it.key == socket.row && it.socketKind != null }.takeIf { it >= 0 } ?: return null
        return look.onScreen(node.socketAt(index, at(node))) to checkNotNull(node.rows[index].socketKind)
    }

    fun curveOf(wire: Wire, nodes: Map<Any, GraphNode> = this.nodes): Pair<WireCurve, SocketKind>? {
        val (from, kind) = placeOf(wire.from, nodes) ?: return null
        val (to, _) = placeOf(wire.to, nodes) ?: return null
        val plug = Offset(kind.plugLength.value * look.scale, 0f)
        return WireCurve(from + plug, to - plug, look.scale) to kind
    }

    fun nodeAt(point: Offset): GraphNode? = nodesAt(point).firstOrNull()

    /** All that lie there, the one on top first. */
    fun nodesAt(point: Offset): List<GraphNode> = look.onCanvas(point).let { on -> nodes.values.filter { look.boxOf(it).contains(on) }.asReversed().sortedBy { it.key !in chosen } }

    /** Lists the nodes at [point], where there is another under the one on top. */
    fun list(point: Offset) {
        val under = nodesAt(point)
        if (under.size > 1) stack.open(point, under.map { node ->
            UnderPress(node.name, node.icon, detail = node.kind, light = { on -> if (on) lit = node.key else if (lit == node.key) lit = null }) { adds ->
                actions.onChoose(if (!adds) setOf(node.key) else if (node.key in chosen) chosen - node.key else chosen + node.key)
            }
        }, pressed = true)
    }

    fun socketAt(point: Offset): Pair<Socket, NodeRow>? {
        val reach = 12 * look.density * look.zoom.coerceAtLeast(FAR)
        return nodes.values.flatMap { node -> node.rows.mapIndexedNotNull { index, row -> if (row.socketKind == null) null else Triple(Socket(node.key, row.key), row, (look.onScreen(node.socketAt(index)) - point).getDistance()) } }
            .filter { it.third <= reach }.minByOrNull { it.third }?.let { it.first to it.second }
    }

    fun refusal(fixed: Socket, output: Boolean, other: Socket): String? = if (output) actions.refuses(fixed, other) else actions.refuses(other, fixed)
}

/**
 * The canvas every graph is drawn and wired on: its [nodes] and the [wires] between them, over a dotted ground.
 *
 * Pulling from a socket makes a wire; pulling a wired input takes its wire off. Dragging a node moves all that are
 * [chosen]; dropped on a wire it goes in between; with Alt it is taken out. Dragging the ground chooses what is in the
 * box, and with Shift cuts the wires it crosses. The wheel zooms at the pointer; the middle or right button pans; a
 * right press alone, or a finger that rests, opens [menu], given where it was on the canvas and the node or wire there, or
 * the [socketMenu] of a socket. Ctrl holds a dragged node to the dots. A press held still where nodes lie over each other
 * lists them, to choose one through the others ([HeldPress]).
 */
@Composable
public fun NodeGraph(
    nodes: List<GraphNode>,
    wires: List<Wire>,
    chosen: Set<Any>,
    actions: GraphActions,
    modifier: Modifier = Modifier,
    look: GraphLook = remember { GraphLook() },
    menu: (at: Offset, node: Any?, wire: Wire?) -> List<MenuEntry> = { _, _, _ -> emptyList() },
    socketMenu: (Socket) -> List<MenuEntry> = { emptyList() },
) {
    val canvas = remember(look) { Canvas(look) }
    val byKey = remember(nodes) { nodes.associateBy { it.key } }
    canvas.nodes = byKey
    canvas.wires = wires
    canvas.chosen = chosen
    canvas.actions = actions
    look.density = LocalDensity.current.density
    val colors = Ditto.colors
    val escapes = LocalEscapes.current
    val opens by rememberUpdatedState(menu)
    val opensSocket by rememberUpdatedState(socketMenu)
    var asked by remember { mutableStateOf<Pair<IntOffset, List<MenuEntry>>?>(null) }
    val far by remember(look) { derivedStateOf { look.zoom < FAR } }

    fun ask(at: Offset) {
        val socket = canvas.socketAt(at)?.first
        val node = canvas.nodeAt(at)
        // The menu speaks of what is chosen, so a right press on another node chooses that first.
        if (node != null && node.key !in canvas.chosen) canvas.actions.onChoose(setOf(node.key))
        val entries = socket?.let(opensSocket).orEmpty().ifEmpty { opens(look.onCanvas(at), node?.key, if (node != null) null else canvas.wires.wireAt(canvas, at)) }
        if (entries.isNotEmpty()) asked = at.round() to entries
    }
    fun twice(at: Offset, bend: Boolean) {
        val node = canvas.nodeAt(at)
        if (node != null) canvas.actions.onOpen(node.key) else canvas.actions.onAdd(look.onCanvas(at), canvas.wires.wireAt(canvas, at), bend)
    }
    val input = Modifier.pointerInput(canvas) {
        takePinches()
        var last: PointerInputChange? = null
        awaitEachGesture {
            // A socket goes before what lies on the node, and everything on the node before the canvas.
            val early = awaitPointerEvent(PointerEventPass.Initial)
            val change = early.changes.first()
            if (early.type == PointerEventType.Press && (early.buttons.isPrimaryPressed || change.type != PointerType.Mouse)) {
                val socket = canvas.socketAt(change.position)
                if (socket != null) {
                    change.consume()
                    return@awaitEachGesture pull(canvas, escapes, change, socket.first, socket.second)
                }
            }
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed }) return@awaitEachGesture
            if (event.type == PointerEventType.Scroll) {
                val pinched = event.touchpadZoom()
                look.zoomAt(change.position, if (pinched != 1f) pinched else 1.1f.pow(-change.scrollDelta.y / wheelNotch))
                change.consume()
            }
            if (event.type != PointerEventType.Press) return@awaitEachGesture
            change.consume()
            val buttons = event.buttons
            val keys = event.keyboardModifiers
            val node = canvas.nodeAt(change.position)
            when {
                change.type == PointerType.Mouse && (buttons.isTertiaryPressed || buttons.isSecondaryPressed) -> {
                    val panned = pan(look, change)
                    if (!panned && buttons.isSecondaryPressed) ask(change.position)
                }
                change.type != PointerType.Mouse -> {
                    val before = last.takeIf { follows(change, it) }
                    last = null
                    when (rests(change)) {
                        Finger.Rested -> ask(change.position)
                        Finger.Left -> if (before != null) twice(change.position, bend = false) else {
                            last = change
                            canvas.actions.onChoose(setOfNotNull(node?.key))
                        }
                        Finger.Stirred -> if (node != null) move(canvas, escapes, change, node, more = false, out = false) else pinch(look, change)
                    }
                }
                // The second press of two, where the first was: neither moves nor chooses.
                follows(change, last) -> {
                    last = null
                    if (!follow(canvas, escapes, change, { _, _ -> }) {}) twice(change.position, keys.isShiftPressed)
                }
                node != null -> last = change.takeUnless { move(canvas, escapes, change, node, more = keys.isShiftPressed || keys.isCtrlPressed || keys.isMetaPressed, out = keys.isAltPressed) }
                else -> last = change.takeUnless { sweep(canvas, escapes, change, cuts = keys.isShiftPressed, more = keys.isCtrlPressed || keys.isMetaPressed) }
            }
        }
    }

    Box(
        modifier.fillMaxSize().clipToBounds().onSizeChanged { look.view = Size(it.width.toFloat(), it.height.toFloat()) }.then(input)
            .graphGround(look)
            .drawBehind {
                val held = canvas.held
                val off = (held as? Held.Pulled)?.off
                val cut = held as? Held.Cutting
                for (wire in wires) {
                    if (wire == off) continue
                    val (curve, kind) = canvas.curveOf(wire, byKey) ?: continue
                    val doomed = cut != null && curve.crosses(cut.from, cut.to)
                    val lit = chosen.isEmpty() || wire.from.node in chosen || wire.to.node in chosen || wire == (held as? Held.Moved)?.into
                    val color = if (doomed) colors.error else if (wire == (held as? Held.Moved)?.into) colors.primary else kind.color
                    drawWire(curve, color, look.scale, lit || doomed)
                }
            }
            .drawWithContent {
                drawContent()
                plugs(canvas, byKey, wires)
                when (val held = canvas.held) {
                    is Held.Pulled -> loose(canvas, held, colors.error)
                    is Held.Boxed -> Rect(minOf(held.from.x, held.to.x), minOf(held.from.y, held.to.y), maxOf(held.from.x, held.to.x), maxOf(held.from.y, held.to.y)).let {
                        drawRect(colors.primary.copy(alpha = 0.12f), it.topLeft, it.size)
                        drawRect(colors.primary, it.topLeft, it.size, style = Stroke(1.dp.toPx()))
                    }
                    is Held.Cutting -> drawLine(colors.error, held.from, held.to, 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                    else -> Unit
                }
                canvas.lit?.let(byKey::get)?.let { node ->
                    val box = look.boxOf(node)
                    val round = CornerRadius(12 * look.scale)
                    drawRoundRect(colors.primary, look.onScreen(box.topLeft), box.size * look.scale, round, Stroke(2.dp.toPx()))
                }
            },
    ) {
        Cards(canvas, nodes, byKey, wires, chosen, far)
        RefusedWire(canvas)
        HeldList(canvas.stack)
        asked?.let { (point, entries) -> MenuPopup(remember(point) { AtPoint(point) }, { asked = null }, { entries }, 200.dp, Int.MAX_VALUE) { asked = null } }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun NodeGraph(
    nodes: List<GraphNode>, wires: List<Wire>, chosen: Set<Any>, actions: GraphActions, modifier: Modifier = Modifier, look: GraphLook = remember { GraphLook() },
    menu: (at: Offset, node: Any?, wire: Wire?) -> List<MenuEntry> = { _, _, _ -> emptyList() },
): Unit = NodeGraph(nodes, wires, chosen, actions, modifier, look, menu) { emptyList() }

/** Why the wire being pulled may not go where it is, beside the pointer. */
@Composable
private fun RefusedWire(canvas: Canvas) {
    val pulled = canvas.held as? Held.Pulled ?: return
    if (pulled.why == null) return
    Box(Modifier.offset { pulled.at.round() + IntOffset(16.dp.roundToPx(), 16.dp.roundToPx()) }) {
        Box(Modifier.floating(Floating.Tooltip).drawOutsideLine(RoundedCornerShape(8.dp), 1.dp, Ditto.colors.error).padding(horizontal = 8.dp, vertical = 4.dp)) {
            FloatingContent { Text(pulled.why, style = Ditto.type.small) }
        }
    }
}

/** The nodes, laid out at 100% and moved and scaled as one as they are drawn, so that looking about lays out nothing. */
@Composable
private fun Cards(canvas: Canvas, nodes: List<GraphNode>, byKey: Map<Any, GraphNode>, wires: List<Wire>, chosen: Set<Any>, far: Boolean) {
    val look = canvas.look
    val density = LocalDensity.current.density
    val given = remember(wires) { wires.mapTo(HashSet()) { it.from } }
    val taken = remember(wires) { wires.groupBy { it.to } }
    val off by remember(canvas) { derivedStateOf { (canvas.held as? Held.Pulled)?.off } }
    Layout(
        {
            for (node in nodes) key(node.key) {
                NodeCard(
                    node, Modifier.zIndex(if (node.key in chosen) 1f else 0f).onSizeChanged { look.sizes[node.key] = Size(it.width / density, it.height / density) }, node.key in chosen,
                    wired = { row ->
                        val socket = Socket(node.key, row.key)
                        if (row is NodeRow.Output) if (socket in given) "" else null
                        else taken[socket]?.firstOrNull { it != off }?.let { wire -> byKey[wire.from.node]?.name ?: "" }
                    },
                    onUnplug = { row -> canvas.actions.onCut(taken[Socket(node.key, row.key)].orEmpty()) },
                    state = { row ->
                        val pulled = canvas.held as? Held.Pulled
                        val socket = Socket(node.key, row.key)
                        when {
                            pulled == null || socket == pulled.fixed -> SocketState.Rest
                            row is NodeRow.Output != pulled.output && canvas.refusal(pulled.fixed, pulled.output, socket) == null -> SocketState.Fits
                            else -> SocketState.Dim
                        }
                    },
                    far,
                )
            }
        },
        Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = look.zoom
            scaleY = look.zoom
            translationX = look.pan.x
            translationY = look.pan.y
        },
    ) { measurables, constraints ->
        val placed = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.forEachIndexed { index, card -> card.place((canvas.at(nodes[index]) * density).round()) }
        }
    }
}

private fun DrawScope.plugs(canvas: Canvas, nodes: Map<Any, GraphNode>, wires: List<Wire>) {
    val off = (canvas.held as? Held.Pulled)?.off
    for (wire in wires) if (wire != off) for (end in listOf(wire.from, wire.to)) canvas.placeOf(end, nodes)?.let { (at, kind) ->
        if (kind.plugLength > 0.dp) with(kind) { plug(at, end == wire.from, canvas.look.scale) }
    }
}

/** The wire being pulled: dashed and red over a socket it may not go in. */
private fun DrawScope.loose(canvas: Canvas, held: Held.Pulled, error: Color) {
    val scale = canvas.look.scale
    val (fixed, kind) = canvas.placeOf(held.fixed) ?: return
    val end = held.over?.takeIf { held.why == null }?.let(canvas::placeOf)?.first ?: held.at
    val curve = if (held.output) WireCurve(fixed, end, scale) else WireCurve(end, fixed, scale)
    drawWire(curve, if (held.why == null) kind.color else error, scale, refused = held.why != null)
    if (kind.plugLength > 0.dp) with(kind) { plug(fixed, held.output, scale) }
}

private fun List<Wire>.wireAt(canvas: Canvas, point: Offset) = lastOrNull { canvas.curveOf(it)?.first?.near(point, 6 * canvas.look.density) == true }

/**
 * Follows [down] until it is let go, once it has gone 4: [each] hears where it is. [end] hears whether it was let go
 * rather than taken back by Escape, and [onHeld] that it was held still. What comes back is whether it was more than a press: it went somewhere, or what is around took it.
 */
private suspend fun AwaitPointerEventScope.follow(canvas: Canvas, escapes: Escapes, down: PointerInputChange, each: (Offset, PointerEvent) -> Unit, onHeld: (() -> Unit)? = null, end: () -> Unit): Boolean {
    var far = false
    var waits = onHeld != null
    var last = down.uptimeMillis
    var over = false
    val back = {
        over = true
        canvas.held = null
    }
    try {
        while (true) {
            val event = if (waits) nextOrHeld(down, last, DittoMotion.HOLD, PointerEventPass.Initial) else awaitPointerEvent(PointerEventPass.Initial)
            if (event == null) {
                waits = false
                onHeld?.invoke()
                continue
            }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed) return true
            change.consume()
            last = change.uptimeMillis
            if (!far && (change.position - down.position).getDistance() > 4.dp.toPx()) {
                far = true
                waits = false
                canvas.stack.close()
                escapes.add(back)
            }
            if (far && !over) each(change.position, event)
            if (!change.pressed) {
                if (far && !over) end()
                break
            }
        }
    } finally {
        escapes.remove(back)
        canvas.held = null
        canvas.stack.letGo()
    }
    return far
}

private suspend fun AwaitPointerEventScope.pull(canvas: Canvas, escapes: Escapes, down: PointerInputChange, socket: Socket, row: NodeRow) {
    val off = if (row is NodeRow.Input) canvas.wires.firstOrNull { it.to == socket } else null
    val fixed = off?.from ?: socket
    val output = off != null || row is NodeRow.Output
    follow(canvas, escapes, down, { at, _ ->
        val over = canvas.socketAt(at)?.takeIf { (under, other) -> under != fixed && other is NodeRow.Output != output }?.first
        canvas.held = Held.Pulled(fixed, output, off, at, over, over?.let { canvas.refusal(fixed, output, it) })
    }) {
        val held = canvas.held as? Held.Pulled ?: return@follow
        val over = held.over
        when {
            over != null && held.why == null -> (if (output) Wire(fixed, over) else Wire(over, fixed)).let { if (it != off) canvas.actions.onWire(it, off) }
            over != null || canvas.nodeAt(held.at) != null -> Unit
            off != null -> canvas.actions.onCut(listOf(off))
            else -> canvas.actions.onSearch(canvas.look.onCanvas(held.at), fixed)
        }
    }
}

private suspend fun AwaitPointerEventScope.move(canvas: Canvas, escapes: Escapes, down: PointerInputChange, node: GraphNode, more: Boolean, out: Boolean): Boolean {
    val before = canvas.chosen
    val took = node.key !in before
    val nodes = if (out || took && !more) setOf(node.key) else before + node.key
    if (took) canvas.actions.onChoose(nodes)
    val alone = nodes.size == 1 && (out || canvas.wires.none { it.from.node == node.key || it.to.node == node.key })
    val went = follow(canvas, escapes, down, { at, event ->
        val free = (at - down.position) / canvas.look.scale
        // Held to the dots, by the corner of the node the pointer has.
        val by = if (event.keyboardModifiers.isCtrlPressed) (node.at + free).let { Offset((it.x / DOTS).roundToInt() * DOTS, (it.y / DOTS).roundToInt() * DOTS) } - node.at else free
        val box = canvas.look.boxOf(node).translate(by).let { Rect(canvas.look.onScreen(it.topLeft), canvas.look.onScreen(it.bottomRight)) }
        val into = if (!alone || out) null else canvas.wires.lastOrNull { canvas.curveOf(it)?.first?.touches(box) == true && canvas.actions.fits(node.key, it) }
        canvas.held = Held.Moved(nodes, by, out, into)
    }, onHeld = { canvas.list(down.position) }.takeIf { down.type == PointerType.Mouse }) {
        val held = canvas.held as? Held.Moved ?: return@follow
        when {
            held.out -> canvas.actions.onTakeOut(node.key, held.by)
            held.into != null -> canvas.actions.onInsert(node.key, held.into, held.by)
            held.by != Offset.Zero -> canvas.actions.onMove(held.nodes, held.by)
        }
    }
    // Pressed and let go: with a key it joins or leaves what is chosen, without one it alone is.
    if (!went && !took) canvas.actions.onChoose(if (more) before - node.key else setOf(node.key))
    return went
}

/** Over the ground: a box that chooses, or a line that [cuts]. */
private suspend fun AwaitPointerEventScope.sweep(canvas: Canvas, escapes: Escapes, down: PointerInputChange, cuts: Boolean, more: Boolean): Boolean {
    val went = follow(canvas, escapes, down, { at, _ -> canvas.held = if (cuts) Held.Cutting(down.position, at) else Held.Boxed(down.position, at) }) {
        when (val held = canvas.held) {
            is Held.Cutting -> canvas.wires.filter { canvas.curveOf(it)?.first?.crosses(held.from, held.to) == true }.takeIf { it.isNotEmpty() }?.let(canvas.actions::onCut)
            is Held.Boxed -> {
                val (a, b) = canvas.look.onCanvas(held.from) to canvas.look.onCanvas(held.to)
                val box = Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
                val within = canvas.nodes.values.filter { canvas.look.boxOf(it).overlaps(box) }.map { it.key }.toSet()
                canvas.actions.onChoose(if (more) canvas.chosen + within else within)
            }
            else -> Unit
        }
    }
    if (!went && !cuts && !more && canvas.chosen.isNotEmpty()) canvas.actions.onChoose(emptySet())
    return went
}

private suspend fun AwaitPointerEventScope.pan(look: GraphLook, down: PointerInputChange): Boolean {
    var far = false
    var last = down.position
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if ((change.position - down.position).getDistance() > 3.dp.toPx()) far = true
        if (far) {
            look.pan += change.position - last
            last = change.position
        }
        if (!change.pressed) break
    }
    return far
}

/** Whether [change] is the second press of two, where the [first] was. */
private fun AwaitPointerEventScope.follows(change: PointerInputChange, first: PointerInputChange?): Boolean =
    first != null && change.uptimeMillis - first.uptimeMillis < viewConfiguration.doubleTapTimeoutMillis && (change.position - first.position).getDistance() < (if (change.type == PointerType.Mouse) 4.dp.toPx() else 2 * viewConfiguration.touchSlop)

private enum class Finger { Rested, Left, Stirred }

/** What a finger does where it came [down]: goes elsewhere or is joined by another, leaves, or rests, and is then followed until it leaves. */
private suspend fun AwaitPointerEventScope.rests(down: PointerInputChange): Finger = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null || change.isConsumed || event.changes.size > 1 || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull Finger.Stirred
        change.consume()
        if (!change.pressed) return@withTimeoutOrNull Finger.Left
    }
    @Suppress("UNREACHABLE_CODE") Finger.Stirred
} ?: Finger.Rested.also {
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}

/** One finger pans, two also zoom. */
private suspend fun AwaitPointerEventScope.pinch(look: GraphLook, down: PointerInputChange): Boolean {
    var far = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }) far = true
        if (far) {
            look.pan += event.calculatePan()
            val zoom = event.calculateZoom()
            if (zoom != 1f) look.zoomAt(event.calculateCentroid(useCurrent = true), zoom)
        }
        event.changes.forEach { it.consume() }
        if (event.changes.none { it.pressed }) return far
    }
}

/** Under this nearness a node shows only its name. */
private const val FAR = 0.6f
