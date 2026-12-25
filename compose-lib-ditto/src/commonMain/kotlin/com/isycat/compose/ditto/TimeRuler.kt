package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private const val CELLS = 32

/**
 * The time from nought to [end] milliseconds in cells, those before [limit] darker and the limit named under where it
 * stands: how long a press may last and still be a tap. [marks] are the moments something happened, each lighting its
 * cell; one past the end lights the last. [name] says what is timed, for who cannot see it.
 */
@Composable
public fun TimeRuler(limit: Int, end: Int, name: String, modifier: Modifier = Modifier, marks: List<Int> = emptyList()) {
    val lit = marks.mapTo(mutableSetOf()) { cellAt(it, end) }
    val before = cellsBefore(limit, end)
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = name
            stateDescription = marks.joinToString { "$it ms" }
        },
        Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
            for (cell in 0 until CELLS) {
                val ground = if (cell in lit) Ditto.colors.tertiary else if (cell < before) Ditto.colors.primaryContainer else Ditto.raised
                Box(Modifier.weight(1f).height(16.dp).background(ground, RoundedCornerShape(3.dp)))
            }
        }
        Layout(
            {
                Text("0", style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                Text("$limit ms", style = Ditto.type.heading, color = Ditto.colors.primary)
                Text(seconds(end), style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
            },
            Modifier.fillMaxWidth().height(18.dp),
        ) { parts, constraints ->
            val (nought, at, last) = parts.map { it.measure(Constraints()) }
            val width = constraints.maxWidth
            val gap = 4.dp.roundToPx()
            layout(width, constraints.maxHeight) {
                nought.place(0, 0)
                last.place(width - last.width, 0)
                // Under its moment, but never over the two ends.
                val least = nought.width + gap
                val most = (width - last.width - gap - at.width).coerceAtLeast(least)
                at.place(((width * (limit.toFloat() / end)) - at.width / 2f).roundToInt().coerceIn(least, most), 1.dp.roundToPx())
            }
        }
    }
}

/** The cell [time] falls in. */
internal fun cellAt(time: Int, end: Int): Int = (time.coerceIn(0, end - 1).toLong() * CELLS / end).toInt()

/** How many cells lie wholly before [limit]. */
internal fun cellsBefore(limit: Int, end: Int): Int = (limit.coerceIn(0, end).toLong() * CELLS / end).toInt()

/** [time], in milliseconds, in seconds to the hundredth: “1.20 s”. */
private fun seconds(time: Int): String = "${time / 1000}.${(time % 1000 / 10).toString().padStart(2, '0')} s"
