package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The questions ([Prompt]) over one view. One stands at a time, the one asked first; the others come after it in the order
 * they were asked, and the view's notices ([NoticeBar]) wait until none is left. A window has one of these in its theme; what
 * shows several documents gives each its own by [LocalQuestions].
 */
@Stable
public class Questions {
    private val asked = mutableStateListOf<Any>()

    /** What had the keyboard before the first was asked. */
    private var had: KeysNode? = null

    /** Whether one stands. What goes by itself after a while begins its time once none does. */
    public val stands: Boolean get() = asked.isNotEmpty()

    /** Whether the view is in sight. A question of one kept composed behind another waits for the keyboard until it is. */
    public var inSight: Boolean by mutableStateOf(true)

    internal fun ask(question: Any, place: KeysPlace?) {
        if (asked.isEmpty()) had = place?.at
        asked += question
    }

    internal fun turnOf(question: Any): Boolean = asked.firstOrNull() === question

    /** Once the last has gone, the keyboard goes back where it was, if nothing took it since. */
    internal fun answered(question: Any, place: KeysPlace?) {
        asked.remove(question)
        if (asked.isNotEmpty()) return
        place?.back = had
        had = null
    }
}

/** The [Questions] of the view this stands in; null in a popup or a dialog, whose question is its own. */
public val LocalQuestions: ProvidableCompositionLocal<Questions?> = staticCompositionLocalOf { null }

/** Asks here, and says whether it is this one's turn to stand. */
@Composable
internal fun asksHere(questions: Questions): Boolean {
    val place = LocalKeysPlace.current
    // At once, not after the first frame: two asked together never show both.
    val question = remember(questions) { Any().also { questions.ask(it, place) } }
    DisposableEffect(questions) { onDispose { questions.answered(question, place) } }
    return questions.turnOf(question)
}
