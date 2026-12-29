package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * How strongly the grid of a view shows, the same in every program: each kind of its lines by the one opacity a person
 * sets ([gridOpacitySetting]), 0 to 1. At 0 nothing of the grid is to be drawn, or worked out; at 1 every line is solid.
 * These are the strengths where colours are mixed as they are written; a renderer that mixes them in linear light has to
 * turn them so that the picture is the same.
 */
public object GridLook {
    /** The opacity until a person sets another. */
    public const val OPACITY: Float = 0.2f

    /** The strong lines, every fifth or tenth. */
    public fun strong(opacity: Float): Float = opacity.coerceIn(0f, 1f)

    /** The thin lines: about half as strong as the [strong] ones while those are faint, and solid with them. */
    public fun thin(opacity: Float): Float = strong(opacity).let { it * (0.5f + 0.5f * it) }

    /** The world's axes on the grid, in [gridX], [gridY] and [gridZ]. */
    public fun axis(opacity: Float): Float = (1f - strong(opacity)).let { 1f - it * it * it }
}

/** The grid's lines. */
public val DittoColors.gridLine: Color get() = onSurfaceVariant

/** The world's X axis on a grid: a pastel of [DittoColors.axisX], which handles, fields and the view cube keep. */
public val DittoColors.gridX: Color get() = if (light) Color(0xFFD98080) else Color(0xFFE8A5A0)

/** The world's Y axis on a grid, as [gridX]. */
public val DittoColors.gridY: Color get() = if (light) Color(0xFF7FB083) else Color(0xFFA3D1A6)

/** The world's Z axis on a grid, as [gridX]. */
public val DittoColors.gridZ: Color get() = if (light) Color(0xFF7F9FDD) else Color(0xFFA5C3F0)

private val DittoColors.light: Boolean get() = surface.luminance() > 0.5f

/**
 * The setting “Grid opacity”, for the page of [Preferences] that has a program's other settings of its view, right after
 * “Dynamic grid”, or after “Grid” where there is no such one. It is there beside every switch that shows or hides the grid
 * and replaces none. [opacity] is 0 to 1, and [onOpacity] hears it change, while it is dragged too.
 */
public fun gridOpacitySetting(opacity: Float, onOpacity: (Float) -> Unit, words: DittoWords = DittoWords()): Setting {
    fun percent(of: Float) = (of * 100).roundToInt()
    return Setting(
        words.gridOpacity,
        default = "${percent(GridLook.OPACITY)}%".takeIf { percent(opacity) != percent(GridLook.OPACITY) },
        onDefault = { onOpacity(GridLook.OPACITY) },
    ) {
        val set = { value: Double -> onOpacity((value / 100).toFloat()) }
        NumberField(
            percent(opacity).toDouble(), set, words.gridOpacity, Modifier.width(120.dp),
            unit = Measure.Percent, onLive = set, limits = Limits(0.0, 100.0), decimals = 0,
        )
    }
}
