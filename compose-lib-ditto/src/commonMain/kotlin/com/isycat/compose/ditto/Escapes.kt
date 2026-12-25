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

    /** Escape pressed: takes back what is dragged, or says there was nothing. */
    public fun escape(): Boolean = dragged.lastOrNull()?.let { it(); true } ?: false

    /** Has [onEscape] called on Escape, until [remove]d as the drag ends. */
    public fun add(onEscape: () -> Unit) {
        dragged += onEscape
    }

    public fun remove(onEscape: () -> Unit) {
        dragged -= onEscape
    }
}

public val LocalEscapes: ProvidableCompositionLocal<Escapes> = staticCompositionLocalOf { Escapes() }
