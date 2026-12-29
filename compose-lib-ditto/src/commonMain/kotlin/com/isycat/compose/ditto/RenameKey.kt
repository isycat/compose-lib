package com.isycat.compose.ditto

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * The key that renames what has the keyboard, for a program whose keys can be set: whether an event [hears] it, and what the menus
 * have [written] beside Rename, which is empty where it has none. Without one it is F2.
 */
@Stable
public class RenameKey(public val written: String, private val hears: (KeyEvent) -> Boolean) {
    internal fun pressed(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown && hears(event)
}

/** The key that renames in every part: headings of panels and sections, lists and trees. */
public val LocalRenameKey: ProvidableCompositionLocal<RenameKey> = staticCompositionLocalOf {
    RenameKey("F2") { it.key == Key.F2 && !it.isCtrlPressed && !it.isMetaPressed && !it.isAltPressed && !it.isShiftPressed }
}
