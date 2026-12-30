package com.isycat.compose.ditto

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A [Text] whose shortcuts are drawn as keycaps where they stand in it, “Format on save is for Ctrl+S”. Several keys with
 * a plus, a Mac's signs, F2 and the names that mean nothing but a key are found by themselves; [keys] names those in it that
 * could be other words too, as Tab and Space. Brackets round a shortcut alone go, and it is read out as it is written.
 */
@Composable
public fun KeyedText(
    text: String, modifier: Modifier = Modifier, style: TextStyle = Ditto.type.body, color: Color = Ditto.ink, lines: Int = Int.MAX_VALUE, keys: List<String> = emptyList(),
): Unit = Keyed(text, remember(text, keys) { keyedParts(text, keys) }, modifier, style, color, lines)

/**
 * A [Text] that may have names in it which a person gave, as a notice's or a dialog's: only what can be nothing but a shortcut,
 * keys with a plus or a Mac's signs, is on keycaps, and a file named Shift stays a word.
 */
@Composable
internal fun NamingText(text: String, modifier: Modifier = Modifier, style: TextStyle = Ditto.type.body, color: Color = Ditto.ink, lines: Int = 1): Unit =
    Keyed(text, remember(text) { keyedParts(text, alone = false) }, modifier, style, color, lines)

@Composable
private fun Keyed(text: String, parts: List<KeyedPart>, modifier: Modifier, style: TextStyle, color: Color, lines: Int) {
    if (parts.none { it.keys }) return Text(text, modifier, style, color, lines)
    val signs = LocalSigns.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cap = Ditto.type.key
    val caps = remember(parts, density, cap) {
        with(density) {
            parts.filter { it.keys }.map { it.text }.distinct().associateWith { written ->
                val steps = capsOf(written)
                val wide = steps.sumOf { step -> step.sumOf { key -> capWidth(key) { measurer.measure(it, cap).size.width.toDp().value }.toDouble() } + (step.size - 1) * 3 } + (steps.size - 1) * 8
                // A little wider than measured, so that rounding never squeezes a cap, and higher, so that caps on two lines stay apart.
                InlineTextContent(Placeholder((wide + 1).dp.toSp(), 20.dp.toSp(), PlaceholderVerticalAlign.TextCenter)) { Keycaps(listOf(written)) }
            }
        }
    }
    val drawn = remember(parts, signs) {
        buildAnnotatedString { for (part in parts) if (part.keys) appendInlineContent(part.text, part.text) else append(signs?.drawn(AnnotatedString(part.text)) ?: AnnotatedString(part.text)) }
    }
    var cut by remember { mutableStateOf(false) }
    BasicText(drawn, modifier.tellsWhole(text, cut), style.merge(color = color), { cut = it.hasVisualOverflow }, TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines, inlineContent = caps)
}

/** A part of a [KeyedText]: words, or a shortcut. */
internal data class KeyedPart(val text: String, val keys: Boolean = false)

/** [text] in its words and the shortcuts in it, those of [named] too, in the order they stand. Keys by themselves are left as words unless [alone]. */
internal fun keyedParts(text: String, named: List<String> = emptyList(), alone: Boolean = true): List<KeyedPart> = buildList {
    val found = ((if (alone) SHORTCUT else SEVERAL).findAll(text).map { it.range } + named.asSequence().filter { it.isNotEmpty() }.flatMap { key -> Regex(Regex.escape(key)).findAll(text).map { it.range } })
        .filter { it.isApart(text) && !(text.substring(it) in ALSO_WORDS && text.substring(it) !in named && it.first.startsSentence(text)) }
        .sortedWith(compareBy({ it.first }, { -it.last }))
    var from = 0
    for (range in found) {
        if (range.first < from) continue
        val bracketed = range.first > from && text[range.first - 1] == '(' && text.getOrNull(range.last + 1) == ')'
        val words = text.substring(from, if (bracketed) range.first - 1 else range.first)
        if (words.isNotEmpty()) add(KeyedPart(words))
        add(KeyedPart(text.substring(range), keys = true))
        from = range.last + if (bracketed) 2 else 1
    }
    if (from < text.length) add(KeyedPart(text.substring(from)))
}

/** Whether no longer word, sum or file's name goes on at either end: not the Ctrl of “Ctrl.txt”. */
private fun IntRange.isApart(text: String): Boolean {
    fun goesOn(beside: Char?, beyond: Char?) = beside != null && (beside.isLetterOrDigit() && beside < '\u0250' || beside in "._-+\\" && beyond?.isLetterOrDigit() == true)
    return !goesOn(text.getOrNull(first - 1), text.getOrNull(first - 2)) && !goesOn(text.getOrNull(last + 1), text.getOrNull(last + 2))
}

private fun Int.startsSentence(text: String): Boolean = text.take(this).trimEnd().let { it.isEmpty() || it.last() in ".!?:\n" }

/** Names of keys that are words as well where a sentence begins, “Shift the rows down”. */
private val ALSO_WORDS = setOf("Alt", "Shift", "Enter")

private const val HELD = "(?:Ctrl|Strg|Shift|Umschalt|Maj|Alt|Cmd|Option|Win)"
private const val PRESSED = "(?:Page Up|Page Down|(?:double-)?click|drag|F[0-9]{1,2}|[A-Z][a-z]+|[^\\s\\p{L}]|\\p{L})"
private const val TOGETHER = "(?:$HELD\\+)+$PRESSED|[⌃⌥⇧⌘]+(?:F[0-9]{1,2}|[^\\s])"
private val SEVERAL = Regex(TOGETHER)
private val SHORTCUT = Regex("$TOGETHER|F(?:1[0-9]|2[0-4]|[1-9])|Ctrl|Strg|Cmd|Esc|Alt|Shift|Enter")
