package com.isycat.compose.ditto

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The texts a field had, for its own undo. It groups letters as Compose's text field does, whose own undo cannot be told to
 * begin anew: that one goes on to what the field said of another thing, which Enter would then write to this one.
 */
internal class TextUndo(private val time: TimeSource = TimeSource.Monotonic) {
    private val done = ArrayDeque<TextFieldValue>()
    private val undone = ArrayDeque<TextFieldValue>()
    private var taken = time.markNow()
    private var seen: TextFieldValue? = null

    /** Another value stands there, not typed: nothing before it can come back. */
    fun begin(text: TextFieldValue) {
        done.clear()
        undone.clear()
        done += text
        seen = text
        taken = time.markNow()
    }

    /** [now] is shown. A step holds what is typed within five seconds; what is put in as one piece is one. */
    fun shows(now: TextFieldValue) {
        val before = seen ?: return begin(now)
        val piece = now.text.length - before.text.length > 1
        seen = now
        if (piece) keeps(before)
        if (piece || taken.elapsedNow() > STEP) keeps(now)
    }

    private fun keeps(now: TextFieldValue) {
        taken = time.markNow()
        val last = done.lastOrNull()
        if (last?.text == now.text) {
            done[done.lastIndex] = now
            return
        }
        done += now
        undone.clear()
        while (done.size > 2 && done.sumOf { it.text.length } > MOST) done.removeFirst()
    }

    /** What stood before [now], or null where nothing did. */
    fun undo(now: TextFieldValue): TextFieldValue? {
        keeps(now)
        if (done.size < 2) return null
        undone += done.removeLast()
        return done.last().also { seen = it }
    }

    /** What was last undone, unless something was typed since. */
    fun redo(now: TextFieldValue): TextFieldValue? {
        if (done.lastOrNull()?.text != now.text) return null
        val next = undone.removeLastOrNull() ?: return null
        done += next
        seen = next
        return next
    }

    private companion object {
        val STEP = 5.seconds
        const val MOST = 100_000
    }
}

/** Whether this asks a text for its undo, false, or its redo, true; null for any other key. */
internal val KeyEvent.undoes: Boolean?
    get() {
        val held = if (onMac) isMetaPressed && !isCtrlPressed else isCtrlPressed && !isMetaPressed
        return when {
            !held || isAltPressed -> null
            key == Key.Z -> isShiftPressed
            key == Key.Y && !onMac && !isShiftPressed -> true
            else -> null
        }
    }
