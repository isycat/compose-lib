package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Questions that come by themselves while something else has the keyboard: Enter and Escape answer at once, one stands at a time. */
@OptIn(ExperimentalTestApi::class)
class PromptKeysTest {
    private val said = mutableListOf<String>()
    private val asked = mutableStateListOf<String>()
    private var dialog by mutableStateOf(false)
    private var notice by mutableStateOf(false)
    private var rootHears = false
    private val view = Questions()

    /** As a window's root that takes the keyboard while nothing in it has it. */
    private fun Modifier.hearsWhileNoneDoes() = composed {
        val keys = remember { FocusRequester() }
        var within by remember { mutableStateOf(false) }
        LaunchedEffect(within) { if (!within) keys.requestFocus() }
        focusRequester(keys).onFocusChanged { within = it.hasFocus }.standsInForKeys().focusTarget()
    }

    private fun work(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Column(Modifier.size(700.dp, 500.dp).let { if (rootHears) it.hearsWhileNoneDoes() else it }) {
                    Field("", {}, "Name", Modifier.testTag("name"))
                    CompositionLocalProvider(LocalQuestions provides view) {
                        // In no order of when they were asked.
                        for (name in listOf("A", "B", "C")) if (name in asked) Prompt("Remove $name?", listOf(Answer("Keep") { answer("keep $name") }, Answer("Remove", deletes = true) { answer("remove $name") }))
                        if (notice) NoticeBar("Saved")
                    }
                    if (dialog) Dialog("Export", "Export", { said += "export" }, { dialog = false }) { Text("One file") }
                }
            }
        }
        onNodeWithTag("name").performClick()
        waitForIdle()
        test()
    }

    private fun answer(what: String) {
        said += what
        asked -= what.takeLast(1)
    }

    private fun ComposeUiTest.ask(vararg names: String) {
        asked += names
        waitForIdle()
    }

    private fun ComposeUiTest.key(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.there(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test
    fun enterAnswersOneThatCameByItselfAtOnce() = work {
        ask("A")
        key(Key.Enter)
        assertEquals(listOf("remove A"), said)
    }

    @Test
    fun escapeAnswersItAtOnceAndTheFieldHasTheKeyboardAgain() = work {
        ask("A")
        onNode(hasSetTextAction()).assertIsNotFocused()
        key(Key.Escape)
        assertEquals(listOf("keep A"), said)
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun aFieldPressedMeanwhileAndLeftGivesItTheKeyboardAgain() = work {
        ask("A")
        onNodeWithTag("name").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
        key(Key.Enter)
        assertEquals(emptyList(), said, "the field's own Enter")
        key(Key.Escape)
        assertEquals(listOf("keep A"), said)
    }

    @Test
    fun oneStandsAtATimeTheFirstAskedFirst() = work {
        ask("B")
        ask("C")
        ask("A")
        assertEquals(listOf(0, 1, 0), listOf("A", "B", "C").map { there("Remove $it?") })
        key(Key.Enter)
        assertEquals(listOf(0, 0, 1), listOf("A", "B", "C").map { there("Remove $it?") })
        key(Key.Escape)
        key(Key.Enter)
        assertEquals(listOf("remove B", "keep C", "remove A"), said)
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun oneThatIsNoLongerAskedLeavesItsPlaceToTheNext() = work {
        ask("A", "B", "C")
        asked -= listOf("A", "B")
        waitForIdle()
        assertEquals(1, there("Remove C?"))
        key(Key.Enter)
        assertEquals(listOf("remove C"), said)
    }

    @Test
    fun theViewsNoticesWaitUntilNoneIsLeft() = work {
        notice = true
        waitForIdle()
        assertEquals(1, there("Saved"))
        ask("A", "B")
        assertEquals(0, there("Saved"))
        key(Key.Enter)
        assertEquals(0, there("Saved"))
        key(Key.Enter)
        assertEquals(1, there("Saved"))
    }

    @Test
    fun aDialogOverItIsAnsweredFirst() = work {
        dialog = true
        waitForIdle()
        ask("A")
        key(Key.Escape)
        assertEquals(emptyList(), said)
        assertEquals(false, dialog)
        key(Key.Enter)
        assertEquals(listOf("remove A"), said)
    }

    @Test
    fun oneOutOfSightTakesTheKeyboardOnceItIsSeen() = work {
        view.inSight = false
        ask("A")
        onNode(hasSetTextAction()).assertIsFocused()
        view.inSight = true
        waitForIdle()
        key(Key.Enter)
        assertEquals(listOf("remove A"), said)
    }

    @Test
    fun aFieldLeftGivesItTheKeyboardOfTheWindowsRootToo() {
        rootHears = true
        work {
            ask("A")
            onNodeWithTag("name").performClick()
            waitForIdle()
            key(Key.Enter)
            assertEquals(emptyList(), said, "the field's own Enter")
            key(Key.Escape)
            assertEquals(listOf("keep A"), said)
        }
    }

    @Test
    fun heldOnesComeBackInTheOrderTheyWereAsked() = work {
        notice = true
        ask("B")
        view.held = true
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
        ask("A")
        assertEquals(listOf(0, 0, 0), listOf("Remove A?", "Remove B?", "Saved").map { there(it) })
        assertEquals(null, view.standing)
        key(Key.Escape)
        assertEquals(emptyList(), said)
        view.held = false
        waitForIdle()
        assertEquals(listOf(0, 1), listOf("A", "B").map { there("Remove $it?") })
        key(Key.Enter)
        key(Key.Escape)
        assertEquals(listOf("remove B", "keep A"), said)
        assertEquals(1, there("Saved"))
    }

    @Test
    fun theKeyboardGoesBackWhileHeldAndAfterTheAnswer() = work {
        ask("A")
        for (held in listOf(true, false)) {
            view.held = held
            waitForIdle()
            onNode(hasSetTextAction()).run { if (held) assertIsFocused() else assertIsNotFocused() }
        }
        key(Key.Enter)
        assertEquals(listOf("remove A"), said)
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun oneNoLongerAskedWhileHeldDoesNotComeBack() = work {
        ask("A", "B")
        view.held = true
        waitForIdle()
        asked -= "A"
        waitForIdle()
        view.held = false
        waitForIdle()
        assertEquals("Remove B?", view.standing?.text)
    }

    @Test
    fun theOneThatStandsIsReadAndAnsweredFromOutside() = work {
        assertEquals(null, view.standing)
        ask("A", "B")
        assertEquals("Remove A?", view.standing?.text)
        assertEquals(listOf("Keep", "Remove"), view.standing?.answers?.map { it.text })
        view.standing?.accept()
        waitForIdle()
        assertEquals("Remove B?", view.standing?.text)
        view.inSight = false
        assertEquals(null, view.standing)
        view.inSight = true
        dialog = true
        waitForIdle()
        assertEquals(null, view.standing)
        dialog = false
        waitForIdle()
        view.standing?.dismiss()
        waitForIdle()
        assertEquals(listOf("remove A", "keep B"), said)
        assertEquals(null, view.standing)
    }
}
