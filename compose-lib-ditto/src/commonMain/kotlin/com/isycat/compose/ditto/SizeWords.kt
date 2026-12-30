package com.isycat.compose.ditto

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

/**
 * The [text] of a size as it is drawn on a sketch, in a sum too: a unit after its number is smaller, behind a narrow space, and a
 * number with a unit has a space between each three digits before its point, 1 482.6 mm. Degrees have their sign against the
 * number, 90°, as large as it is.
 */
internal fun sizeWords(text: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    for (found in MEASURED.findAll(text)) {
        append(text.substring(at, found.range.first))
        at = found.range.last + 1
        val (number, unit) = found.destructured
        if (unit == "deg") {
            append("$number°")
            continue
        }
        append(if (number.endsWith(CUT)) number else grouped(number))
        append(NARROW)
        withStyle(UNIT) { append(unit) }
    }
    append(text.substring(at))
}

private fun grouped(number: String): String {
    val whole = number.substringBefore('.')
    val first = whole.length % 3
    return (listOf(whole.take(first)).filter { it.isNotEmpty() } + whole.drop(first).chunked(3)).joinToString("\u00A0") + number.drop(whole.length)
}

/** How big a unit is beside its number. */
private val UNIT = SpanStyle(fontSize = 0.8.em)
private const val NARROW = "\u202F"

/** What stands for the rest of a number that is cut short. */
private const val CUT = "…"

// A number standing on its own, never the digits that end a name (len_10mm), then its unit on its own.
private val MEASURED = Regex("""(?<![\p{L}_\d.])((?:\d+\.)?\d*[\d$CUT])[ \u00A0\u202F]?((?:mm|cm|m|km|µm|in|ft|rad)[²³]?|deg)(?![\p{L}\d_])""")
