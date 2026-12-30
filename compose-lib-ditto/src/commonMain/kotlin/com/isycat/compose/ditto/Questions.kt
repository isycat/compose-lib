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
    private val asked = mutableStateListOf<StandingQuestion>()

    /** What had the keyboard before the first was shown. */
    private var had: KeysNode? = null

    /** Whether any is unanswered, [held] or not. What goes by itself after a while begins its time once none is. */
    public val stands: Boolean get() = asked.isNotEmpty()

    /** Whether the view is in sight. A question of one kept composed behind another waits for the keyboard until it is. */
    public var inSight: Boolean by mutableStateOf(true)

    /**
     * Whether work under way keeps them back, as a drag, typing or a tool that waits for a pick: none shows and none has the
     * keyboard. Each keeps its place, so once this is false again the one asked first shows, and Enter and Escape answer it.
     */
    public var held: Boolean by mutableStateOf(false)

    /** The one that shows and can be answered now; null while they are [held], out of sight or under a dialog. */
    public val standing: StandingQuestion? get() = asked.firstOrNull()?.takeIf { !held && inSight && it.seen }

    internal fun ask(question: StandingQuestion) {
        asked += question
    }

    internal fun turnOf(question: StandingQuestion): Boolean = !held && asked.firstOrNull() === question

    internal fun shows(place: KeysPlace?) {
        if (had == null) had = place?.at
    }

    /** Where no other takes its place, the keyboard goes back where it was, if nothing took it since. */
    internal fun leaves(question: StandingQuestion, place: KeysPlace?) {
        if (!held && asked.any { it !== question }) return
        place?.back = had
        had = null
    }

    internal fun answered(question: StandingQuestion) {
        asked.remove(question)
    }
}

/** A question that stands ([Questions.standing]), to read and to answer from outside its [Prompt], as by a program's keymap. */
@Stable
public class StandingQuestion internal constructor() {
    /** What it asks. */
    public var text: String by mutableStateOf("")
        internal set

    /** Its answers, the likely one last. */
    public var answers: List<Answer> = emptyList()
        internal set

    internal var seen by mutableStateOf(false)

    /** Gives the answer that Enter gives, the last. */
    public fun accept(): Unit = answers.last().onClick()

    /** Gives the answer that Escape gives: the one that [Answer.escapes], else the first. */
    public fun dismiss(): Unit = (answers.firstOrNull { it.escapes } ?: answers.first()).onClick()
}

/** The [Questions] of the view this stands in; null in a popup or a dialog, whose question is its own. */
public val LocalQuestions: ProvidableCompositionLocal<Questions?> = staticCompositionLocalOf { null }

/** Asks here, and gives the question while it is this one's turn to stand. */
@Composable
internal fun asksHere(questions: Questions): StandingQuestion? {
    // At once, not after the first frame: two asked together never show both.
    val question = remember(questions) { StandingQuestion().also(questions::ask) }
    DisposableEffect(questions) { onDispose { questions.answered(question) } }
    if (!questions.turnOf(question)) return null
    val place = LocalKeysPlace.current
    remember(questions) { questions.shows(place) }
    DisposableEffect(questions) { onDispose { questions.leaves(question, place) } }
    return question
}
