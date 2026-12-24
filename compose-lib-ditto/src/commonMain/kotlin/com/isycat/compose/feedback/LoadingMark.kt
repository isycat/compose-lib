package com.isycat.compose.feedback

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * The ditto blob, changing shape while something is on its way: 32 on a page, 48 on a splash, 16 within a button. It
 * shows only after 300 ms, unless [atOnce]; whoever shows it keeps it with [rememberLoading] so that it never flashes.
 */
@Composable
public fun LoadingMark(modifier: Modifier = Modifier, size: Dp = 32.dp, color: Color = Ditto.colors.primary, atOnce: Boolean = false) {
    var shown by remember { mutableStateOf(atOnce) }
    LaunchedEffect(Unit) {
        delay(WAIT)
        shown = true
    }
    val name = Ditto.words.loading
    val named = modifier.semantics { contentDescription = name }.alpha(if (shown) 1f else 0f)
    if (Ditto.motion.reduced) {
        Row(named, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.size(size).background(color, CircleShape))
            if (size >= 32.dp) Text(name, color = Ditto.quietInk)
        }
        return
    }
    val turn by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(TURN, easing = LinearEasing), RepeatMode.Restart))
    Canvas(named.size(size)) { drawPath(blob(turn, this.size.minDimension), color) }
}

/** Whether to show a [LoadingMark] for work that is [running]: after 300 ms of it, and then for at least 400 ms. */
@Composable
public fun rememberLoading(running: Boolean): Boolean {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        delay(if (running) WAIT else if (shown) LEAST else 0)
        shown = running
    }
    return shown
}

private const val WAIT = 300L
private const val LEAST = 400L
private const val TURN = 2400

/** Its outline [turn] of the way round, [across] wide: from ball to blob to rounded square and back, turning once. */
private fun blob(turn: Float, across: Float): Path {
    val shapes = listOf<(Double) -> Double>({ 1.0 }, { 0.92 + 0.08 * cos(3 * it) }, { 0.86 / (abs(cos(it)).pow(4) + abs(sin(it)).pow(4)).pow(0.25) })
    val at = turn * shapes.size
    val from = shapes[at.toInt() % shapes.size]
    val to = shapes[(at.toInt() + 1) % shapes.size]
    val part = (at - at.toInt()).let { it * it * (3 - 2 * it) }
    val half = across / 2
    return Path().apply {
        for (step in 0 until POINTS) {
            val angle = 2 * PI * step / POINTS
            val radius = half * (from(angle) * (1 - part) + to(angle) * part)
            val x = (half + radius * cos(angle + turn * 2 * PI)).toFloat()
            val y = (half + radius * sin(angle + turn * 2 * PI)).toFloat()
            if (step == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private const val POINTS = 96
