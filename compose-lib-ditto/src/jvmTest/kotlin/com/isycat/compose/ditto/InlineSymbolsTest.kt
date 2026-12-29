package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Symbols in a text that is typed in, what is offered at its caret, and a button that puts text in there. */
@OptIn(ExperimentalTestApi::class)
class InlineSymbolsTest {
    private val green = Color(0xFF00FF00)
    private var drafted: String? = null
    private var kept: String? = null
    private val find = { text: String -> Regex("\\[(\\w+)\\]").findAll(text).map { InlineSymbol(it.range, SymbolPicture(green), name = it.range.first + 1..it.range.last - 1) }.toList() }
    private val offers = { text: String, caret: Int ->
        val from = text.lastIndexOf(' ', caret - 1) + 1
        val word = text.substring(from, caret)
        if (word.isEmpty()) emptyList() else listOf("flying ", "first strike ").filter { it.startsWith(word) }.map { CaretOffer(Suggestion(it.trim()), from..<caret, it) }
    }

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Column(Modifier.width(300.dp)) { content() } } }
        test()
    }

    /** Both kinds of field with [text] in them. */
    private fun both(text: String, caret: FieldCaret? = null, test: ComposeUiTest.() -> Unit) {
        val trail: @Composable () -> Unit = { if (caret != null) FieldButton(DittoIcons.Add, "Add") { caret.insert("[c]") } }
        for (area in listOf(true, false)) {
            drafted = null
            kept = null
            var value by mutableStateOf(text)
            val set = { it: String -> kept = it; value = it }
            shown({
                if (area) TextArea(value, set, "Text", onDraft = { drafted = it }, suggestAt = offers, symbols = find, caret = caret, trail = { trail() })
                else Field(value, set, "Text", onDraft = { drafted = it }, suggestAt = offers, symbols = find, caret = caret, trail = { trail() })
            }, test)
        }
    }

    private fun ComposeUiTest.text() = onNode(hasSetTextAction())
    private fun ComposeUiTest.chosen() = text().fetchSemanticsNode().config.getOrNull(SemanticsProperties.TextSelectionRange)
    private fun ComposeUiTest.typed() = text().fetchSemanticsNode().config[SemanticsProperties.InputText].text
    private fun ComposeUiTest.caretAt(at: Int) {
        text().requestFocus()
        text().performTextInputSelection(TextRange(at))
        waitForIdle()
    }

    /** Where the symbols are drawn: from where to where each is, along the first line. */
    private fun ComposeUiTest.drawn(): List<IntRange> {
        waitForIdle()
        val pixels = text().captureToImage().toPixelMap()
        val lit = (0..<pixels.width).filter { x -> (0..<minOf(pixels.height, 30)).any { y -> pixels[x, y].let { it.green > 0.95f && it.red < 0.05f } } }
        return lit.fold(emptyList()) { all, x -> if (all.isNotEmpty() && all.last().last == x - 1) all.dropLast(1) + listOf(all.last().first..x) else all + listOf(x..x) }
    }

    @Test
    fun tabGoesOnFromBothOnceTheOffersHaveHadIt() {
        for (area in listOf(true, false)) {
            var value by mutableStateOf("fl")
            shown({
                Field("Above", {}, "Before")
                if (area) TextArea(value, { value = it }, "Text", suggestAt = offers, symbols = find) else Field(value, { value = it }, "Text", suggestAt = offers, symbols = find)
                Field("Below", {}, "After")
            }) {
                val text = onNodeWithContentDescription("Text")
                fun tab(shift: Boolean = false) {
                    text.performKeyInput { if (shift) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab) }
                    waitForIdle()
                }
                text.requestFocus()
                text.performTextInputSelection(TextRange(2))
                text.performTextInput("y")
                waitForIdle()
                tab()
                text.assertIsFocused()
                tab()
                onNodeWithContentDescription("After").assertIsFocused()
                assertEquals("flying ", value)
                text.requestFocus()
                tab(shift = true)
                onNodeWithContentDescription("Before").assertIsFocused()
                assertEquals("flying ", value)
            }
        }
    }

    @Test
    fun aSymbolIsDrawnUntilTheCaretIsInIt() = both("Pay [P] or [C] now") {
        val all = drawn()
        assertEquals(2, all.size)
        all.forEach { assertTrue(it.last - it.first in 13..19, "$it") }
        caretAt(6)
        assertEquals(1, drawn().size)
        caretAt(4)
        assertEquals(2, drawn().size, "beside it")
    }

    @Test
    fun backspaceAndDeleteTakeAWholeSymbolAndArrowsStepIntoIt() = both("a[P][C]b") {
        caretAt(7)
        text().performKeyInput { pressKey(Key.Backspace) }
        assertEquals("a[P]b", drafted)
        caretAt(1)
        text().performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(TextRange(2), chosen())
        assertEquals(0, drawn().size)
        text().performKeyInput { pressKey(Key.DirectionLeft) }
        text().performKeyInput { pressKey(Key.Delete) }
        assertEquals("ab", drafted)
    }

    @Test
    fun insideASymbolBackspaceTakesALetter() = both("[PQ]") {
        caretAt(3)
        text().performKeyInput { pressKey(Key.Backspace) }
        assertEquals("[P]", drafted)
    }

    @Test
    fun aPressOnASymbolChoosesItsName() = both("Pay [psy] now") {
        val at = drawn().single()
        text().performMouseInput { click(Offset((at.first + at.last) / 2f, 12f)) }
        waitForIdle()
        assertEquals(TextRange(5, 8), chosen())
        text().performTextInput("C")
        assertEquals("Pay [C] now", drafted)
        text().performMouseInput { click(Offset(3f, 12f)) }
        waitForIdle()
        assertTrue(chosen()!!.collapsed)
    }

    @Test
    fun theWordAtTheCaretIsFinished() = both("Has  now") {
        caretAt(4)
        onNodeWithText("flying").assertDoesNotExist()
        text().performTextInput("f")
        waitForIdle()
        onNodeWithText("first strike").assertIsDisplayed()
        text().performKeyInput { pressKey(Key.DirectionDown) }
        text().performKeyInput { pressKey(Key.Enter) }
        assertEquals("Has first strike now", drafted)
        assertEquals(TextRange(17), chosen())
        onNodeWithText("flying").assertDoesNotExist()
        text().performTextInput("f")
        text().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("flying").assertDoesNotExist()
        assertEquals("Has first strike fnow", typed())
    }

    @Test
    fun aButtonPutsTextInWhereTheCaretWas() = both("ab", FieldCaret()) {
        caretAt(1)
        onNodeWithContentDescription("Add").performClick()
        waitForIdle()
        assertEquals("a[c]b", typed())
        assertEquals(TextRange(4), chosen())
        text().performTextInput("d")
        assertEquals("a[c]db", drafted)
    }

    @Test
    fun aButtonPutsTextInAtTheEndOfAFieldNeverEntered() = both("ab", FieldCaret()) {
        onNodeWithContentDescription("Add").performClick()
        waitForIdle()
        assertEquals("ab[c]", typed())
        text().performTextInput("d")
        assertEquals("ab[c]d", drafted)
    }

    @Test
    fun aLiveFieldOffersAndKeepsWhatIsTaken() {
        var value by mutableStateOf("")
        shown({ Field(value, { value = it }, "Text", live = true, suggest = { typed -> listOf("Fire", "Fighting").filter { it.startsWith(typed) }.map { Suggestion(it) } }) }) {
            text().requestFocus()
            text().performTextInput("F")
            waitForIdle()
            onNodeWithText("Fighting").assertIsDisplayed()
            text().performKeyInput { pressKey(Key.DirectionDown) }
            text().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals("Fire", value)
            onNodeWithText("Fighting").assertDoesNotExist()
            // Enter with none lit keeps what is typed, and the offers go.
            text().performTextInputSelection(TextRange(0, 4))
            text().performTextInput("F")
            waitForIdle()
            onNodeWithText("Fighting").assertIsDisplayed()
            text().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals("F", value)
            onNodeWithText("Fighting").assertDoesNotExist()
        }
    }

    @Test
    fun enterLeavesALiveFieldWithSymbolsAndItsTextAsItWas() {
        var value by mutableStateOf("[P] draw")
        shown({ Field(value, { value = it }, "Text", live = true, symbols = find) }) {
            caretAt(0)
            text().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals("[P] draw", value)
            text().assertIsNotFocused()
        }
    }

    @Test
    fun aLiveAreaIsKeptAtEachLetterAndShowsWhatIsSetFromOutside() {
        var value by mutableStateOf("one")
        shown({ TextArea(value, { value = it }, "Text", live = true) }) {
            caretAt(3)
            text().performTextInput("s")
            waitForIdle()
            assertEquals("ones", value)
            value = "one"
            waitForIdle()
            assertEquals("one", typed())
            onNodeWithContentDescription("Text").assertIsFocused()
            runOnIdle { keepTyped() }
            waitForIdle()
            assertEquals("one", value)
        }
    }

    @Test
    fun aFieldTooNarrowForItsTextKeepsTheKeyboard() {
        val long = "more and ".repeat(12)
        shown({ Field(long, { kept = it }, "Text") }) {
            waitForIdle()
            text().performClick()
            waitForIdle()
            text().assertIsFocused()
        }
    }

    @Test
    fun aFieldKeepsOneLineAndShowsItsCaret() {
        val long = "[P] " + "more and ".repeat(12) + "[C]"
        shown({ Field(long, { kept = it }, "Text", symbols = find) }) {
            assertEquals(1, drawn().size, "${drawn()}")
            caretAt(long.length)
            assertEquals(1, drawn().size)
            assertTrue(drawn().single().first > 200, "${drawn()}")
            text().performTextInput("x\ny")
            assertEquals(long + "x y", typed())
            text().performKeyInput { pressKey(Key.Enter) }
            assertEquals(long + "x y", kept)
        }
    }

    @Test
    fun anInsertedWordStandsApart() {
        val caret = FieldCaret()
        shown({ Field("ab", {}, "Text", caret = caret) }) {
            caretAt(1)
            runOnIdle { caret.insert("Fire", apart = true) }
            assertEquals("a Fire b", typed())
        }
    }

    /** Every width a text is cut at: its symbols come to stand before the ellipsis, at it and behind it. */
    @Test
    fun aTextTooLongForItsFieldIsDrawnWhereverItIsCut() {
        var wide by mutableStateOf(300)
        var text by mutableStateOf("")
        var area by mutableStateOf(false)
        shown({
            Column(Modifier.width(wide.dp).testTag("all")) {
                if (area) TextArea(text, {}, "Text", symbols = find) else Field(text, {}, "Text", symbols = find)
            }
        }) {
            val counts = mutableSetOf<Int>()
            for (lines in listOf(false, true)) for (said in listOf("Pay [P] or [C] now", "[P][C][P][C]", "[P]", "A long text and then [fire]", "[fire] and then a long text")) for (at in 24..200 step 4) {
                area = lines
                text = said
                wide = at
                waitForIdle()
                val drawn = onNodeWithTag("all").captureToImage().toPixelMap().let { pixels -> (0..<pixels.width).count { x -> (0..<pixels.height).any { y -> pixels[x, y].let { it.green > 0.95f && it.red < 0.05f } } } }
                if (!lines && said == "[P][C][P][C]") counts += (drawn + 8) / 16
            }
            assertEquals(setOf(0, 1, 2, 3, 4), counts, "how many stand before the ellipsis")
        }
    }
}
