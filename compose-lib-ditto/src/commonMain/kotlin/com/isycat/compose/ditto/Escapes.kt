package com.isycat.compose.ditto

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What Escape takes back while the pointer drags it. The keys stay with whatever has them during a drag, so what is
 * dragged hears Escape from the window's root, where [DittoTheme] listens, instead of itself.
 */
@Stable
public class Escapes {
    private val dragged = mutableListOf<() -> Unit>()

    /** Heard as the first drag begins (true) and the last ends, so that Escape is heard also where nothing has the keyboard. */
    internal var listens: (Boolean) -> Unit = {}

    internal val any: Boolean get() = dragged.isNotEmpty()

    /** Escape pressed: takes back what is dragged, or says there was nothing. */
    public fun escape(): Boolean = dragged.lastOrNull()?.let { it(); true } ?: false

    /** Has [onEscape] called on Escape, until [remove]d as the drag ends. */
    public fun add(onEscape: () -> Unit) {
        dragged += onEscape
        if (dragged.size == 1) listens(true)
    }

    public fun remove(onEscape: () -> Unit) {
        if (dragged.remove(onEscape) && dragged.isEmpty()) listens(false)
    }
}

public val LocalEscapes: ProvidableCompositionLocal<Escapes> = staticCompositionLocalOf { Escapes() }
