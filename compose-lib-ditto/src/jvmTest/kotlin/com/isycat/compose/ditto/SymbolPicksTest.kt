package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The symbols a field offers in a small popup of its own. */
@OptIn(ExperimentalTestApi::class)
class SymbolPicksTest {
    private var text by mutableStateOf("")
    private val names = listOf("grass", "fire", "water", "lightning", "psychic", "fighting", "darkness", "metal", "fairy", "dragon", "colorless")

    private fun picks(names: List<String> = this.names, onPress: Boolean = false, apart: Boolean = true) = SymbolPicks("Symbols", apart, onPress) {
        listOf(PickGroup("Types", names.map { Pick(it, it.uppercase(), "[$it]") { Image(SymbolPicture(Color.Green), null, Modifier.size(20.dp)) } }))
    }

    private fun shown(picks: SymbolPicks, area: Boolean = false, low: Boolean = false, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.fillMaxSize().padding(20.dp), if (low) Alignment.BottomEnd else Alignment.TopEnd) {
                    Column(Modifier.width(300.dp), Arrangement.spacedBy(8.dp)) {
                        val caret = remember { FieldCaret(picks) }
                        if (area) TextArea(text, { text = it }, "Text", symbols = { emptyList() }, caret = caret, live = true)
                        else Field(text, { text = it }, "Text", symbols = { emptyList() }, caret = caret, live = true)
                        if (!low) Field("", {}, "Other")
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.field() = onNode(hasSetTextAction() and hasContentDescription("Text"))
    private fun ComposeUiTest.smiley() = onNodeWithContentDescription("Symbols").also { waitForIdle() }
    private fun ComposeUiTest.open(name: String = "FIRE"): Boolean {
        waitForIdle()
        return onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.key(key: Key) = field().performKeyInput { pressKey(key) }

    @Test
    fun theSmileyOpensAndClosesThemAndSeveralArePickedInARow() = listOf(true, false).forEach { area ->
        text = ""
        shown(picks(), area) {
            field().performMouseInput { click(Offset(3f, 10f)) }
            assertTrue(!open(), "a press in the text")
            smiley().performMouseInput { click() }
            assertTrue(open())
            field().assertIsFocused()
            onNodeWithContentDescription("PSYCHIC").performMouseInput { click() }
            onNodeWithContentDescription("PSYCHIC").performMouseInput { click() }
            onNodeWithContentDescription("FIRE").performMouseInput { click() }
            waitForIdle()
            assertEquals("psychic psychic fire", text)
            field().performTextInput("x")
            assertEquals("psychic psychic firex", text)
            assertTrue(open(), "typing goes on")
            // A slow press, as a hand's.
            smiley().performMouseInput { moveTo(center); press() }
            mainClock.advanceTimeBy(300)
            waitForIdle()
            smiley().performMouseInput { release() }
            assertTrue(!open(), "the smiley again")
            field().assertIsFocused()
            smiley().performMouseInput { click() }
            assertTrue(open())
            key(Key.Escape)
            assertTrue(!open(), "Escape")
            field().assertIsFocused()
        }
    }

    @Test
    fun aFieldOfSymbolsOpensThemByAPressInItsText() = shown(picks(onPress = true)) {
        field().performMouseInput { click(Offset(3f, 10f)) }
        assertTrue(open())
        field().performMouseInput { click(Offset(60f, 10f)) }
        assertTrue(open(), "a press in the text again")
        // Beside the popup, which hangs over the rest of it.
        onNodeWithContentDescription("Other").performMouseInput { click(Offset(3f, 10f)) }
        assertTrue(!open(), "another field")
    }

    @Test
    fun itNeverLiesOverItsField() {
        for (area in listOf(true, false)) for (low in listOf(true, false)) shown(picks(), area, low) {
            smiley().performMouseInput { click() }
            assertTrue(open())
            val at = field().fetchSemanticsNode().boundsInWindow
            for (name in names) {
                val cell = onNodeWithContentDescription(name.uppercase()).fetchSemanticsNode().let { it.positionOnScreen.y..it.positionOnScreen.y + it.size.height }
                if (low) assertTrue(cell.endInclusive <= at.top, "$name $cell $at") else assertTrue(cell.start >= at.bottom, "$name $cell $at")
            }
        }
    }

    @Test
    fun theArrowsGoAboutThem() = shown(picks(onPress = true)) {
        field().performMouseInput { click(Offset(3f, 10f)) }
        waitForIdle()
        key(Key.DirectionDown)
        key(Key.DirectionRight)
        key(Key.Enter)
        assertEquals("fire", text)
        key(Key.DirectionDown)
        key(Key.Enter)
        assertEquals("fire dragon", text)
        // Something typed goes to the text, and Enter with none lit is the field's own.
        field().performTextInput(" x")
        key(Key.DirectionUp)
        key(Key.DirectionUp)
        key(Key.Enter)
        assertEquals("fire dragon x", text)
        assertTrue(!open())
    }

    @Test
    fun veryManyComeWithASearch() = shown(picks((0..<60).map { "n$it" }, apart = false)) {
        smiley().performMouseInput { click() }
        assertTrue(open("N7"))
        onNodeWithContentDescription("Search").performTextInput("n42")
        assertTrue(!open("N7"))
        onNodeWithContentDescription("Search").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("n42", text)
        onNodeWithContentDescription("N42").performMouseInput { click() }
        waitForIdle()
        assertEquals("n42n42", text)
        onNodeWithContentDescription("Search").performKeyInput { pressKey(Key.Escape) }
        onNodeWithContentDescription("Search").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(!open("N42"))
        field().assertIsFocused()
    }
}
