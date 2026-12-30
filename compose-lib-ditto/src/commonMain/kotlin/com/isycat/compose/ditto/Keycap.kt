package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A key, drawn small, under its name as the computer writes it. Arrows are drawn from the icons, so no font can lack them. */
@Composable
public fun Keycap(key: String, modifier: Modifier = Modifier): Unit = Keycap(key, modifier, null)

/** On a ground of its own colour, as the main action's, a key is in that ground's [ink], and what it lies on a little of it. */
@Composable
private fun Keycap(key: String, modifier: Modifier, ink: Color?) {
    val shape = RoundedCornerShape(4.dp)
    val color = ink ?: Ditto.colors.onSurfaceVariant
    Box(
        modifier.widthIn(min = 20.dp).height(18.dp).background(ink?.copy(alpha = 0.14f) ?: Ditto.tile, shape).insideLine(1.dp, Ditto.colors.edge, shape).padding(horizontal = 5.dp),
        Alignment.Center,
    ) {
        val arrow = ARROWS[key]
        if (arrow != null) Icon(arrow(), key, size = 12.dp, tint = color)
        else Text(key, style = Ditto.type.key, color = color)
    }
}

/**
 * The keys of one shortcut held together, such as Ctrl and D; a shortcut written whole, “Ctrl+D”, is drawn as its keys too, and
 * several of those, “Ctrl+K” and “Ctrl+S”, as steps pressed one after another.
 * [refused] strikes them through: the system keeps them for itself.
 */
@Composable
public fun Keycaps(keys: List<String>, modifier: Modifier = Modifier, refused: Boolean = false): Unit = Keycaps(keys, modifier, refused, null)

@Composable
internal fun Keycaps(keys: List<String>, modifier: Modifier, refused: Boolean, ink: Color?) {
    val color = Ditto.colors.onSurface
    val strike = if (!refused) Modifier else Modifier.drawWithContent {
        drawContent()
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
    }
    val steps = remember(keys) { stepsOf(keys) }
    Row(modifier.then(strike), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        for (step in steps) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) { step.forEach { Keycap(it, Modifier, ink) } }
    }
}

/** How wide the cap of [key] is, whose letters are [measured]; an arrow is drawn 12 wide. */
internal fun capWidth(key: String, measured: (String) -> Float): Float = maxOf(20f, 10f + if (key in ARROWS) 12f else measured(key))

/** A key as large as it is pressed, where keys are bound: one is [lit] while it waits for its press, and [faint] before its turn. */
@Composable
public fun KeyTile(key: String, modifier: Modifier = Modifier, lit: Boolean = false, faint: Boolean = false) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier.widthIn(min = 26.dp).height(26.dp).then(if (faint) Modifier.alpha(0.4f) else Modifier)
            .then(if (lit) Modifier.insideLine(2.dp, Ditto.colors.primary, shape) else Modifier.background(Ditto.colors.well, shape)).padding(horizontal = 5.dp),
        Alignment.Center,
    ) {
        val arrow = ARROWS[key]
        val ink = if (lit) Ditto.colors.primary else Ditto.colors.onSurface
        if (arrow != null) Icon(arrow(), key, size = 14.dp, tint = ink) else Text(key, style = Ditto.type.key.copy(fontSize = 12.sp, lineHeight = 14.sp), color = ink)
    }
}

/**
 * Four keys as they lie under the hand, [up] over [left], [down] and [right]. While they are bound one after another,
 * [waits] is the one waited for, counted in that order: those after it are faint.
 */
@Composable
public fun KeyCross(up: String, left: String, down: String, right: String, modifier: Modifier = Modifier, waits: Int? = null) {
    @Composable
    fun Tile(at: Int, key: String) = KeyTile(key, lit = at == waits, faint = waits != null && at > waits)
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Tile(0, up)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile(1, left)
            Tile(2, down)
            Tile(3, right)
        }
    }
}

/** A shortcut whose [steps] are pressed one after another, such as R then R. */
@Composable
public fun KeySequence(steps: List<List<String>>, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { steps.forEach { Keycaps(it) } }
}

/** [keys] held together in one line, as a menu says them: “Ctrl+Shift+S”, and a Mac's signs with nothing between, “⇧⌘S”. */
internal fun written(keys: List<String>): String =
    if (keys.size > 1 && keys.dropLast(1).all { it in MAC_MODIFIERS }) keys.joinToString("") else keys.joinToString("+")

/**
 * What a menu or a program writes of a shortcut, “Ctrl+Shift+S”, “Ctrl E” or “⇧⌘S”, as the keys of each of its steps:
 * “Ctrl+K Ctrl+S” has two, as has “G P”. A key's own name may have a space or a plus in it, “Page Up” and “Ctrl++”. Of several
 * shortcuts for the same, “Delete, Backspace”, it is the first.
 */
internal fun capsOf(text: String): List<List<String>> {
    fun step(text: String): List<String> = when {
        text.isEmpty() -> emptyList()
        text.length > 1 && text.all { it in '←'..'↓' } -> text.map { it.toString() }
        text.length > 1 && text.take(1) in MAC_MODIFIERS -> listOf(text.take(1)) + step(text.drop(1))
        text == "+" -> listOf(text)
        text.endsWith('+') -> text.dropLast(1).let { step(it.substringBeforeLast('+', "")) + (it.substringAfterLast('+') + "+") }
        '+' in text -> text.split('+')
        text.substringBefore(' ') in MODIFIERS && ' ' in text -> listOf(text.substringBefore(' ')) + step(text.substringAfter(' '))
        else -> listOf(text)
    }
    fun begins(word: String) = word.take(1) in MAC_MODIFIERS || word.substringBefore('+', "") in MODIFIERS
    val steps = mutableListOf<String>()
    for (word in text.substringBefore(", ").split(' ').filter { it.isNotEmpty() }) if (steps.isEmpty() || begins(word) || word.length == 1 && steps.last().length == 1) steps += word else steps[steps.lastIndex] += " $word"
    return steps.map(::step)
}

/** A shortcut as it is read out, and found by its text, however the program wrote it: “Ctrl V” and “Ctrl+V” both say “Ctrl+V”, and the steps of one with several stay apart, “G P”. */
internal fun keysWritten(text: String): String = capsOf(text).joinToString(" ", transform = ::written)

/**
 * Whether [steps] are keys, and not other words a program puts where a menu has its keys, as “18 styles” or “× 1”: only
 * keys are drawn as such. A key's name is in the reader's language, so it is told by its look: one sign, or a capital first.
 */
internal fun areKeys(steps: List<List<String>>): Boolean = steps.isNotEmpty() && steps.all { step ->
    // With one held down goes what the mouse does as well, “Alt+click”.
    step.size > 1 && (step[0] in MODIFIERS || step[0] in MAC_MODIFIERS) && step.all { it.isNotEmpty() } ||
        step.isNotEmpty() && step.all { it != "×" && it.length == 1 || it.firstOrNull()?.let { first -> first.isLetter() && !first.isLowerCase() } == true }
}

/** The keys of each step in [key], a name for one cap that may hold a whole shortcut, “Ctrl+D” or “R R”; a key's own name stays whole. */
private fun apart(key: String): List<List<String>> =
    if (key.length > 1 && (key.take(1) in MAC_MODIFIERS || key.all { it in '←'..'↓' } || key.indexOf('+', 1) in 1 until key.lastIndex || key.split(' ').let { it.size > 1 && it.all { word -> word.length == 1 } })) capsOf(key) else listOf(listOf(key))

/**
 * A tooltip's [text] and the shortcut a program wrote after it, “Reload (Ctrl+R)”, which is drawn as keys; none for any other
 * words in brackets. A key alone, “Play  (Space)”, stands two spaces after the text, as one there may be a unit or an axis.
 */
internal fun keysAtEnd(text: String): Pair<String, String?> {
    val at = text.lastIndexOf(" (")
    if (at <= 0 || !text.endsWith(')')) return text to null
    val (words, keys) = text.take(at).trimEnd() to text.substring(at + 2, text.length - 1)
    val steps = capsOf(keys)
    val sure = text[at - 1] == ' ' || steps.any { it.size > 1 } || FUNCTION_KEY.matches(keys)
    return if (words.isNotEmpty() && sure && areKeys(steps)) words to keys else text to null
}

/** [keys] in the steps they are pressed in: one for keys held together, and one for each where every one is a shortcut itself. */
internal fun stepsOf(keys: List<String>): List<List<String>> {
    val each = keys.map(::apart)
    return if (each.size == 1 || each.all { it.size > 1 || it[0].size > 1 }) each.flatten() else listOf(each.flatten().flatten())
}

private val MAC_MODIFIERS = setOf("⌃", "⌥", "⇧", "⌘")
private val FUNCTION_KEY = Regex("F[0-9]{1,2}")
private val MODIFIERS = setOf("Ctrl", "Shift", "Alt", "Cmd", "Option", "Win")

private val ARROWS: Map<String, () -> ImageVector> = mapOf(
    "Up" to { DittoIcons.ArrowUpward }, "↑" to { DittoIcons.ArrowUpward },
    "Down" to { DittoIcons.ArrowDownward }, "↓" to { DittoIcons.ArrowDownward },
    "Left" to { DittoIcons.ArrowBack }, "←" to { DittoIcons.ArrowBack },
    "Right" to { DittoIcons.ArrowForward }, "→" to { DittoIcons.ArrowForward },
)
