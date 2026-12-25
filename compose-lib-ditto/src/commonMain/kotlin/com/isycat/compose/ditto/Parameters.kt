package com.isycat.compose.ditto

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The names a value may hold (dittoCAD's parameters, moonshine's variables), which every field under it draws as links:
 * underlined in the accent, lit while Ctrl is held over them, and gone to by Ctrl with a press or the pill above one chosen.
 */
@Stable
public class Parameters(
    public val names: Set<String>,
    /** Finds the names in a text, where a program writes them its own way, as in quotes. */
    public val find: (text: String) -> List<NamedIn> = { namesIn(it, names) },
    /** Goes to where the one named is set. */
    public val goTo: (name: String) -> Unit,
)

/** A [name] standing at [range] of a text, with whatever it is written in. */
@Stable
public class NamedIn(public val range: IntRange, public val name: String)

internal fun List<NamedIn>.around(at: Int): NamedIn? = firstOrNull { at in it.range.first..it.range.last + 1 }

public val LocalParameters: ProvidableCompositionLocal<Parameters?> = staticCompositionLocalOf { null }

/** Where each of [names] stands in [text]. */
private fun namesIn(text: String, names: Set<String>): List<NamedIn> =
    if (names.isEmpty()) emptyList() else NAME.findAll(text).filter { it.value in names }.map { NamedIn(it.range, it.value) }.toList()

private val NAME = Regex("[\\p{L}_][\\p{L}\\p{N}_.]*")
