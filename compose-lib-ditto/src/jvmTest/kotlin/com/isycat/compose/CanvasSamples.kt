package com.isycat.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.isycat.compose.fields.Measure
import com.isycat.compose.fields.NumberField
import com.isycat.compose.fields.OnModelField
import com.isycat.compose.graph.GraphActions
import com.isycat.compose.graph.GraphLook
import com.isycat.compose.graph.GraphNode
import com.isycat.compose.graph.NodeGraph
import com.isycat.compose.graph.NodeRow
import com.isycat.compose.graph.NodeWork
import com.isycat.compose.graph.Socket
import com.isycat.compose.graph.SocketKind
import com.isycat.compose.graph.SocketShape
import com.isycat.compose.graph.Wire
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.HandleAxes
import com.isycat.compose.view.DimensionText
import com.isycat.compose.view.FaceArrow
import com.isycat.compose.view.Guide
import com.isycat.compose.view.Handle
import com.isycat.compose.view.HandleActions
import com.isycat.compose.view.HandleDrag
import com.isycat.compose.view.HandleInks
import com.isycat.compose.view.HandlePart
import com.isycat.compose.view.Moment
import com.isycat.compose.view.MoveHandle
import com.isycat.compose.view.ParallelSight
import com.isycat.compose.view.RotateRings
import com.isycat.compose.view.Rulers
import com.isycat.compose.view.ScaleHandle
import com.isycat.compose.view.Timeline
import com.isycat.compose.view.TimelineActions
import com.isycat.compose.view.Track
import com.isycat.compose.view.Turn
import com.isycat.compose.view.Vec3
import com.isycat.compose.view.ViewCube
import com.isycat.compose.view.draw
import com.isycat.compose.view.drawn
import com.isycat.compose.view.handles
import com.isycat.compose.view.pathOf
import kotlin.math.cos
import kotlin.math.sin

private object Still : HandleActions {
    override fun onDrag(drag: HandleDrag) = Unit
    override fun onDrop(drag: HandleDrag) = Unit
    override fun onBack(handle: Handle) = Unit
}

/** Turned [yaw] about what is up, and looking down by [pitch]. */
internal fun turned(yaw: Double, pitch: Double): Turn {
    val (y, p) = Math.toRadians(yaw) to Math.toRadians(pitch)
    return Turn.looking(Vec3(-cos(p) * sin(y), -cos(p) * cos(y), -sin(p)))
}

/** [handle] on a view of its own, [block] a box of that size under it. */
@Composable
private fun Stand(handle: Handle, at: Offset, turn: Turn = turned(145.0, 28.0), lit: HandlePart? = null, block: Vec3? = null) {
    val sight = ParallelSight(turn, at, 1.0)
    val colors = Ditto.colors
    val inks = HandleInks(HandleAxes, colors.onSurface, colors.primary, colors.tertiary)
    val shown = if (lit == null) Modifier.handles(listOf(handle), { sight }, Still) else Modifier.drawBehind {
        drawn(handle, sight, inks).sortedByDescending { it.depth }.forEach { draw(it, it.part == lit, 1f) }
    }
    Box(
        Modifier.size(200.dp, 170.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceLow)
            .drawBehind { if (block != null) block(sight, block, colors.surfaceHigh, colors.outline) }.then(shown),
    )
}

private fun DrawScope.block(sight: ParallelSight, size: Vec3, ground: Color, edge: Color) {
    val (w, d, h) = Vec3(size.x / 2, size.y / 2, size.z)
    val sides = listOf(
        Vec3.Z to listOf(Vec3(-w, -d, h), Vec3(w, -d, h), Vec3(w, d, h), Vec3(-w, d, h)),
        Vec3.X to listOf(Vec3(w, -d, 0.0), Vec3(w, d, 0.0), Vec3(w, d, h), Vec3(w, -d, h)),
        -Vec3.X to listOf(Vec3(-w, -d, 0.0), Vec3(-w, d, 0.0), Vec3(-w, d, h), Vec3(-w, -d, h)),
        Vec3.Y to listOf(Vec3(-w, d, 0.0), Vec3(w, d, 0.0), Vec3(w, d, h), Vec3(-w, d, h)),
        -Vec3.Y to listOf(Vec3(-w, -d, 0.0), Vec3(w, -d, 0.0), Vec3(w, -d, h), Vec3(-w, -d, h)),
    )
    for ((out, corners) in sides) if (out dot sight.turn.facing < 0) pathOf(corners.map(sight::at)).let {
        drawPath(it, ground)
        drawPath(it, edge, style = Stroke(1f))
    }
}

@Composable
private fun Stands(vararg rows: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    rows.forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row() } }
}

private object NoGraph : GraphActions {
    override fun onChoose(nodes: Set<Any>) = Unit
    override fun onMove(nodes: Set<Any>, by: Offset) = Unit
    override fun onWire(wire: Wire, instead: Wire?) = Unit
    override fun onCut(wires: List<Wire>) = Unit
}

private val Sound = SocketKind("Sound", Color(0xFF6FCF97))
private val Value = SocketKind("Value", Color(0xFFF2C14E), SocketShape.Diamond)

private val NODES = listOf(
    GraphNode("noise", "Noise", Offset(0f, 0f), NodeWork.Makes, listOf(NodeRow.Output("sound", "Sound", Sound), NodeRow.Output("loud", "Loudness", Value)), DittoIcons.Notifications, width = 160.dp),
    GraphNode(
        "filter", "Filter", Offset(290f, 0f), NodeWork.Changes,
        listOf(
            NodeRow.Input("in", "In", Sound),
            NodeRow.Input("cutoff", "Cutoff", Value) { NumberField(800.0, {}, "Cutoff", unit = Measure.Hertz) },
            NodeRow.Output("out", "Sound", Sound),
        ),
        DittoIcons.Tune, trouble = "Nothing reads this sound",
    ),
)

internal val CANVAS: Map<String, Sample> = mapOf(
    "MoveHandle" to Sample(570) {
        val (whole, at) = MoveHandle(0, Vec3.Zero) to Offset(75f, 120f)
        Stands(
            { Stand(whole, at); Stand(whole, at, lit = HandlePart.Arrow(2)); Stand(whole, at, lit = HandlePart.Square(2)) },
            { Stand(whole, at, lit = HandlePart.Centre); Stand(whole, at, turned(92.0, 3.0)); Stand(MoveHandle(0, Vec3.Zero, shown = setOf(2)), at) },
            { Stand(MoveHandle(0, Vec3.Zero, shown = setOf(0, 2)), at) },
        )
    },
    "FaceArrow" to Sample(390) {
        val (box, at, on) = Triple(Vec3(110.0, 80.0, 44.0), Offset(100f, 125f), Vec3(0.0, 0.0, 44.0))
        Stands(
            {
                Stand(FaceArrow(0, on, Vec3.Z), at, block = box)
                Stand(FaceArrow(0, on, Vec3.Z), at, lit = HandlePart.Arrow(0), block = box)
                Stand(FaceArrow(0, on, Vec3.Z, waiting = true), at, block = box)
            },
            {
                Stand(FaceArrow(0, on, Vec3.Z, locked = true), at, block = box)
                Stand(FaceArrow(0, on, Vec3.Z, keeps = DittoIcons.JoinInner), at, block = box)
            },
        )
    },
    "RotateRings" to Sample(210) {
        val at = Offset(100f, 85f)
        Stands({
            Stand(RotateRings(0, Vec3.Zero), at)
            Stand(RotateRings(0, Vec3.Zero), at, lit = HandlePart.Ring(0))
            Stand(RotateRings(0, Vec3.Zero, about = Vec3(0.5, 0.3, 0.8)), at)
        })
    },
    "ScaleHandle" to Sample(390) {
        val (box, at) = Vec3(110.0, 90.0, 50.0) to Offset(75f, 120f)
        Stands(
            { Stand(ScaleHandle(0, Vec3.Zero), at); Stand(ScaleHandle(0, Vec3.Zero), at, lit = HandlePart.Arrow(2)); Stand(ScaleHandle(0, Vec3.Zero), at, lit = HandlePart.Centre) },
            { Stand(ScaleHandle(0, Vec3.Zero), at, block = box) },
        )
    },
    "ViewCube" to Sample(130) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            for (turn in listOf(turned(135.0, 35.26), turned(160.0, 20.0), turned(-30.0, -30.0), turned(180.0, 0.0))) ViewCube({ turn }, {}, {})
        }
    },
    "NodeCard" to Sample(420) {
        val wires = listOf(Wire(Socket("noise", "sound"), Socket("filter", "in")))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(680.dp, 200.dp)) { NodeGraph(NODES, wires, setOf("filter"), NoGraph, look = remember { GraphLook(Offset(20f, 20f)) }) }
            Box(Modifier.size(680.dp, 160.dp)) { NodeGraph(NODES, wires + Wire(Socket("noise", "loud"), Socket("filter", "cutoff")), emptySet(), NoGraph, look = remember { GraphLook(Offset(20f, 20f), 0.55f) }) }
        }
    },
    "Rulers" to Sample(340) {
        Box(Modifier.size(680.dp, 300.dp)) {
            Rulers(Offset(60f, 60f), 5.2f, Measure.Millimetres, chosen = Rect(20f, 5f, 60f, 30f), pointer = { Offset(480f, 250f) }, guides = listOf(Guide(0, true, 75.0), Guide(1, false, 40.0)))
        }
    },
    "Timeline" to Sample(280) {
        val still = object : TimelineActions {
            override fun onScrub(to: Double) = Unit
            override fun onPlay() = Unit
            override fun onStart() = Unit
            override fun onChoose(moments: Set<Any>) = Unit
            override fun onMove(moments: Set<Any>, by: Double) = Unit
            override fun onStretch(moments: Set<Any>, from: Double, by: Double) = Unit
        }
        fun keys(track: String, vararg at: Int) = at.map { Moment("$track$it", it.toDouble()) }
        Column(Modifier.width(560.dp), Arrangement.spacedBy(20.dp)) {
            Timeline(listOf(Track(0, "Ear, left", keys("e", 0, 8, 16)), Track(1, "Head", keys("h", 0, 20))), { 8.0 }, 32.0, setOf("e8"), still)
            Timeline(
                listOf(Track(0, "Ear, left", keys("e", 0, 8, 16)), Track(1, "Head", keys("h", 0, 20)), Track(2, "Sound", listOf(Moment("s", 4.0, 14.0, "Footsteps"), Moment("t", 18.0, 27.0, "Wind")))),
                { 11.0 }, 32.0, setOf("e8", "h20", "s"), still,
            )
        }
    },
    "DimensionText" to Sample(110) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF3A3946), RoundedCornerShape(8.dp)).padding(16.dp), Arrangement.spacedBy(28.dp), Alignment.CenterVertically) {
            DimensionText(260.0, Measure.Millimetres, onOpen = {})
            DimensionText(100.0, Measure.Millimetres, before = "Ø")
            OnModelField(50.0, {}, "Height", unit = Measure.Millimetres, focused = true)
        }
    },
)
