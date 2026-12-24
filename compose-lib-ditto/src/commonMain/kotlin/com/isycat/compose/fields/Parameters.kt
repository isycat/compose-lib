package com.isycat.compose.fields

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The names a value may hold (dittoCAD's parameters, moonshine's variables), which every field under it draws as links:
 * underlined in the accent, lit while Ctrl is held over them, and gone to by Ctrl with a press or the pill above one chosen.
 */
public class Parameters(
    public val names: Set<String>,
    /** Goes to where the one named is set. */
    public val goTo: (name: String) -> Unit,
)

public val LocalParameters: ProvidableCompositionLocal<Parameters?> = staticCompositionLocalOf { null }

/** Where each of [names] stands in [text]. */
internal fun namesIn(text: String, names: Set<String>): List<IntRange> =
    if (names.isEmpty()) emptyList() else NAME.findAll(text).filter { it.value in names }.map { it.range }.toList()

private val NAME = Regex("[\\p{L}_][\\p{L}\\p{N}_.]*")
