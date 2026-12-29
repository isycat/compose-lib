package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What the fields do when they are typed in, dragged and pressed. */
@OptIn(ExperimentalTestApi::class)
class FieldsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Column { content() } } }
        test()
    }

    /** The field, a number's before it is typed in too, when it is only drawn. */
    private fun ComposeUiTest.box(): SemanticsNodeInteraction = onNode(hasSetTextAction() or hasContentDescription("Width"))

    @Test
    fun aLightIsTypedByNumbersAboveOneOrAsAColour() {
        assertEquals(LightColour(4f, 0.5f, 0f), LightColour.typed("4, 0.5, 0", linear = false))
        assertEquals(LightColour(2f, 2f, 2f), LightColour.typed("2", linear = false))
        assertEquals(LightColour(1f, 0f, 0f), LightColour.typed("#FF0000", linear = true))
        assertEquals(null, LightColour.typed("1, 2", linear = false))
        assertEquals(null, LightColour.typed("-1, 0, 0", linear = false))
        // Drawn as bright as a screen is, whatever it is.
        assertEquals(Color(1f, 0.5f, 0f), LightColour(4f, 2f, 0f).drawn(linear = false))
        assertEquals(LightColour(4f, 1f, 0f, 0.5f), LightColour.typed("4, 1, 0, 0.5", linear = false))
        assertEquals(LightColour(4f, 0f, 0f), LightColour.typed("#FF0000 ×4", linear = true))
        assertEquals(null, LightColour.typed("×4", linear = true))
        assertEquals(Color(1f, 0.5f, 0f, 0.5f), LightColour(4f, 2f, 0f, 0.5f).drawn(linear = false))
    }

    @Test
    fun aColourAboveWhiteIsItsCodeAndItsStrength() {
        var colour by mutableStateOf(LightColour(1f, 0f, 0f))
        val set = mutableListOf<LightColour>()
        shown({
            Box(Modifier.padding(start = 300.dp).width(200.dp)) {
                ColourField(colour, { colour = it; set += it }, "Glow", onLive = { colour = it }, linear = true)
            }
        }) {
            fun typed(text: String, into: String) {
                onNodeWithContentDescription(into).performTextReplacement(text)
                onNodeWithContentDescription(into).performKeyInput { pressKey(Key.Enter) }
                waitForIdle()
            }
            onNodeWithText("#FF0000").assertExists()
            onNodeWithContentDescription("Glow").performClick()
            onNodeWithContentDescription("Intensity").performClick()
            typed("4", "Intensity")
            assertEquals(LightColour(4f, 0f, 0f), colour)
            // Another colour is as strong; numbers and a strength typed behind a code say it themselves.
            typed("#00FF00", "Hex")
            assertEquals(LightColour(0f, 4f, 0f), colour)
            typed("3, 1.5, 0", "Hex")
            assertEquals(LightColour(3f, 1.5f, 0f), colour)
            typed("#0000FF x2.5", "Hex")
            assertEquals(LightColour(0f, 0f, 2.5f), colour)
            assertEquals(emptyList(), set)
            onNodeWithContentDescription("Glow").performClick()
            waitForIdle()
            assertEquals(listOf(colour), set)
            onNodeWithText("#0000FF ×2.5").assertExists()
        }
    }

    @Test
    fun aSwatchAloneOpensThePickerAndIsOneStep() {
        var colour by mutableStateOf(LightColour(4f, 0f, 0f, 0.5f))
        var enabled by mutableStateOf(false)
        val set = mutableListOf<LightColour>()
        shown({ Box(Modifier.padding(start = 300.dp)) { ColourSwatch(colour, { set += it }, "Glow", onLive = { colour = it }, linear = true, enabled = enabled) } }) {
            onNodeWithContentDescription("Glow").assertWidthIsEqualTo(16.dp)
            onNodeWithContentDescription("Glow").performClick()
            onNodeWithContentDescription("Hex").assertDoesNotExist()
            enabled = true
            waitForIdle()
            onNodeWithContentDescription("Glow").performClick()
            for (code in listOf("#0000FF", "#00FF00")) {
                onNodeWithContentDescription("Hex").performTextReplacement(code)
                onNodeWithContentDescription("Hex").performKeyInput { pressKey(Key.Enter) }
                waitForIdle()
            }
            assertEquals(LightColour(0f, 4f, 0f, 0.5f), colour, "as strong and as clear as it was")
            assertEquals(emptyList(), set)
            onNodeWithContentDescription("Glow").performClick()
            waitForIdle()
            assertEquals(listOf(colour), set)
        }
    }

    @Test
    fun aLightsOpacityIsItsFourthNumberWhereItHasOne() {
        var colour by mutableStateOf(LightColour(3f, 1f, 0f, 0.5f))
        var opacity by mutableStateOf(true)
        shown({ LightColourField(colour, { colour = it }, "Glow", opacity = opacity) }) {
            fun typed(text: String) {
                onNode(hasSetTextAction()).performTextReplacement(text)
                onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
                waitForIdle()
            }
            typed("2, 1, 0, 0.25")
            assertEquals(LightColour(2f, 1f, 0f, 0.25f), colour)
            opacity = false
            waitForIdle()
            typed("4, 1, 0")
            assertEquals(LightColour(4f, 1f, 0f, 0.25f), colour)
        }
    }

    @Test
    fun threeLetteredNumbersShareALineAndStayThereWhileTyped() {
        var width by mutableStateOf(200.0)
        val mm = Measure.Millimetres
        // A panel 308 wide, with 12 at its sides.
        shown({ Box(Modifier.width(284.dp)) { TripleField("Inside", Triple("W", "H", "D"), Part(width, { width = it }), Part(52.0, {}), Part(148.0, {}), unit = mm) } }) {
            fun top(word: String) = onNodeWithContentDescription("Inside $word").getBoundsInRoot()
            val wide = listOf("W", "H", "D").map { top(it) }
            assertEquals(1, wide.map { it.top }.toSet().size)
            assertTrue(wide[0].top < onNodeWithText("Inside").getBoundsInRoot().bottom, "beside the name: $wide")
            onNodeWithContentDescription("Inside W").performClick()
            onNodeWithContentDescription("Inside W").performTextReplacement("200 + 1000000")
            waitForIdle()
            assertEquals(wide[0].top, top("W").top)
            onNodeWithContentDescription("Inside W").performKeyInput { pressKey(Key.Enter) }
            assertEquals(1000200.0, width)
        }
    }

    /** Rooms in a panel 380, 308, and 220 wide, with 12 at its sides. */
    @Test
    fun aPairIsAlikeAndEndsWhereOtherRowsDo() {
        class Case(val room: Dp, val value: Double, val lines: Int, val beside: Boolean)
        for (case in listOf(Case(356.dp, 52.92, 1, true), Case(284.dp, 52.92, 1, true), Case(284.dp, 1207.55, 1, true), Case(196.dp, 52.92, 1, false), Case(196.dp, 1207.55, 1, false), Case(176.dp, 1207.55, 2, false))) for (linked in listOf(true, null)) shown({
            PropertyRows(Modifier.width(case.room)) {
                PropertyRow("Other") { NumberField(1.0, {}, "Other value", Modifier.weight(1f)) }
                PairField("Card size", "W" to "H", Part(case.value, {}), Part(28.35, {}), unit = Measure.Millimetres, linked = linked)
            }
        }) {
            val says = "${case.room}, ${case.value}, $linked"
            val other = onNodeWithContentDescription("Other value").getBoundsInRoot()
            val name = onNodeWithText("Card size").getBoundsInRoot()
            // Each field from its letter to its number, and the 8 it keeps free at both sides.
            val (w, h) = listOf("W", "H").map {
                val number = onNodeWithContentDescription("Card size $it").getBoundsInRoot()
                DpRect(onNodeWithText(it, useUnmergedTree = true).getBoundsInRoot().left - 8.dp, number.top, number.right + 8.dp, number.bottom)
            }
            // The longest have too little room to be alike, but still share a line.
            if (case.value < 1000 || case.lines == 2 || case.room == 284.dp && linked == null) assertEquals((w.right - w.left).value, (h.right - h.left).value, 1f, says)
            assertEquals(case.lines, setOf(w.top, h.top).size, says)
            val beside = case.beside
            // Where the values' column is too narrow the fields reach into the room that the name leaves.
            val reaches = case.room == 284.dp && (linked != null || case.value > 1000)
            assertEquals(beside, w.top < name.bottom, says)
            if (reaches) assertTrue(w.left < other.left && w.left > name.right, says) else assertEquals(if (beside) other.left.value else 0f, w.left.value, 1f, says)
            assertEquals(if (beside && linked != null) other.right.value - 26f else other.right.value, h.right.value, 1f, says)
        }
    }

    @Test
    fun aDraggedPairStaysWhereItIsUntilItIsLetGo() {
        var width by mutableStateOf(99.0)
        shown({ Box(Modifier.width(180.dp)) { PairField("Size", "W" to "H", Part(width, { width = it }, { width = it }), Part(20.0, {}), unit = Measure.Millimetres) } }) {
            fun top() = onNodeWithContentDescription("Size W").getBoundsInRoot().top
            val before = top()
            onNodeWithContentDescription("Size W").performMouseInput {
                moveTo(center)
                press()
                repeat(20) { moveBy(Offset(1000f, 0f)) }
            }
            waitForIdle()
            assertTrue(width > 1000, "$width")
            assertEquals(before, top())
            onNodeWithContentDescription("Size W").performMouseInput { release() }
            waitForIdle()
            assertTrue(top() > before)
        }
    }

    @Test
    fun aNumberWithAnIconIsDraggedAndTypedAsAnyOther() {
        var set by mutableStateOf(8.0)
        shown({ NumberField(set, { set = it }, "Padding across", Modifier.width(120.dp), unit = Measure.Millimetres, icon = DittoIcons.SwapHoriz) }) {
            val field = onNodeWithContentDescription("Padding across")
            // Begun on the icon.
            field.performMouseInput {
                moveTo(Offset(14f, centerY))
                press()
                moveBy(Offset(10f, 0f))
                moveBy(Offset(10f, 0f))
                release()
            }
            waitForIdle()
            assertTrue(set > 8.0, "dragged to $set")
            field.performMouseInput { click(Offset(14f, centerY)) }
            waitForIdle()
            onNode(isFocused()).performTextInput("3")
            onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(3.0, set)
        }
    }

    @Test
    fun aColourThatIsNotSetIsAsQuietAsMixed() {
        var paint by mutableStateOf<Paint>(Paint.None)
        var none by mutableStateOf("None")
        shown({ ColourField(paint, { paint = Paint.Solid(it) }, "Fill", Modifier.width(170.dp), none = none) }) {
            fun ink(text: String): Color {
                waitForIdle()
                val lines = ArrayList<TextLayoutResult>()
                onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(lines)
                return lines.single().layoutInput.style.color
            }
            val quiet = ink("None")
            none = "Not set"
            assertEquals(quiet, ink("Not set"))
            paint = Paint.Mixed
            assertEquals(quiet, ink("Mixed"))
            paint = Paint.Solid(Color.Red)
            assertNotEquals(quiet, ink("#FF0000"))
        }
    }

    @Test
    fun aNumberCutShortKeepsItsUnit() {
        /** How high the last 5 pixels of what is written are: a letter, or the dots of an ellipsis. */
        fun ending(unit: Measure?, word: String, width: Dp = if (word.isEmpty()) 60.dp else 76.dp): Int {
            val scene = ImageComposeScene(120, 40, Density(1f)) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { NumberField(123456.78, {}, "Width", Modifier.width(width), unit = unit, word = word) }
            }
            try {
                scene.render()
                val pixels = scene.render(1_000_000_000).toComposeImageBitmap().toPixelMap()
                fun rows(x: Int) = (4 until 28).filter { y -> pixels[x, y].red > 0.35f }
                val last = (4 until width.value.toInt() - 4).last { rows(it).isNotEmpty() }
                return (last - 4..last).flatMap(::rows).toSet().size
            } finally {
                scene.close()
            }
        }
        for (word in listOf("", "W")) {
            assertTrue(ending(Measure.Millimetres, word) > 4, "it ends in its unit, word “$word”")
            assertTrue(ending(null, word) <= 3, "it ends in dots, word “$word”")
        }
        // Wide enough for the number alone: the same with a unit as without one.
        assertEquals(ending(null, "", 84.dp), ending(Measure.Millimetres, "", 84.dp))
    }

    @Test
    fun aSumIsWorkedOutAndKeptOnce() {
        var value by mutableStateOf(12.5)
        val kept = mutableListOf<Double>()
        shown({ NumberField(value, { value = it; kept += it }, "Width", Modifier.width(150.dp), unit = Measure.Millimetres) }) {
            box().performClick()
            box().performTextReplacement("2 cm + 5")
            box().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf(25.0), kept)
        }
    }

    @Test
    fun escapeBringsTheOldNumberBack() {
        val kept = mutableListOf<Double>()
        shown({ NumberField(12.5, { kept += it }, "Width", Modifier.width(150.dp)) }) {
            box().performClick()
            box().performTextReplacement("99")
            box().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals(emptyList(), kept)
        }
    }

    @Test
    fun aNumberTypedAndLeftWithinOneFrameIsKept() {
        var value by mutableStateOf(8.0)
        val kept = mutableListOf<Double>()
        lateinit var focus: FocusManager
        shown({
            focus = LocalFocusManager.current
            NumberField(value, { value = it; kept += it }, "Width", Modifier.width(150.dp))
        }) {
            box().performClick()
            waitForIdle()
            val type = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsActions.SetText].action!!
            runOnIdle {
                type(AnnotatedString("12"))
                focus.clearFocus()
            }
            waitForIdle()
            assertEquals(listOf(12.0), kept)
            assertEquals(12.0, value)
        }
    }

    @Test
    fun aSearchIsEmptiedByItsCrossAndByEscapeWhileItIsTypedIn() {
        var text by mutableStateOf("")
        shown({ SearchField(text, { text = it }, "Find", Modifier.width(200.dp), focused = true) }) {
            box().performTextInput("oak")
            onNodeWithContentDescription("Clear").performMouseInput { click() }
            waitForIdle()
            assertEquals("", text)
            box().assertIsFocused()
            box().performTextInput("ash")
            assertEquals("ash", text)
            box().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            box().performTextInput("elm")
            assertEquals("elm", text)
        }
    }

    @Test
    fun aSearchEmptiedIsLeftByTheNextEscape() {
        var text by mutableStateOf("")
        var left = 0
        shown({ SearchField(text, { text = it }, "Find", Modifier.width(200.dp), focused = true, onEscape = { true.also { left++ } }) }) {
            box().performTextInput("oak")
            box().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals("" to 0, text to left)
            box().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals(1, left)
            box().performTextInput("a")
            box().performKeyInput { pressKey(Key.Backspace) }
            waitForIdle()
            box().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals("" to 2, text to left)
        }
    }

    @Test
    fun aNumberIsHeldToItsLimits() {
        var value by mutableStateOf(5.0)
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(150.dp), limits = Limits(0.0, 30.0)) }) {
            box().performClick()
            box().performTextReplacement("400")
            box().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(30.0, value)
        }
    }

    @Test
    fun draggingANumberIsOneStep() {
        var value by mutableStateOf(10.0)
        val kept = mutableListOf<Double>()
        val live = mutableListOf<Double>()
        shown({ NumberField(value, { value = it; kept += it }, "Width", Modifier.width(150.dp), onLive = { live += it }) }) {
            onNodeWithContentDescription("Width").performMouseInput {
                moveTo(center)
                press()
                repeat(10) { moveBy(Offset(4f, 0f)) }
                release()
            }
            waitForIdle()
            assertTrue(live.size > 1, "$live")
            assertEquals(1, kept.size)
            assertTrue(value > 10.0)
        }
    }

    /** Wherever it is pressed, however wide the range and its step, the fill ends under the pointer while it is dragged. */
    @Test
    fun aFillsEndIsDraggedUnderThePointer() {
        val cases = listOf(
            Limits(0.0, 100.0) to 1.0, Limits(-180.0, 180.0) to 1.0, Limits(0.0, 1.0) to 1.0, Limits(0.0, 24.0) to 0.05,
            Limits(0.0, 180.0) to 5.0, Limits(0.0, 100.0, soft = true) to 1.0, Limits(0.01, 100.0, logarithmic = true) to 1.0,
        )
        for ((limits, step) in cases) for (press in listOf(0.1f, 0.8f)) {
            var value by mutableStateOf(limits.at(0.37))
            shown({ NumberField(value, { value = it }, "Width", Modifier.width(300.dp), limits = limits, step = step, onLive = { value = it }) }) {
                val field = onNodeWithContentDescription("Width")
                field.performMouseInput {
                    moveTo(Offset(width * press, centerY))
                    press()
                }
                waitForIdle()
                assertEquals(0.37f, limits.filled(value), 0.001f, "Pressed, it stays")
                for (at in listOf(0.5f, 0.2f, 0.93f, 0.61f)) {
                    field.performMouseInput { moveTo(Offset(width * at, centerY)) }
                    waitForIdle()
                    val room = field.fetchSemanticsNode().size.width
                    val apart = abs((room - 4) * limits.filled(value) + 2 - room * at)
                    assertTrue(apart <= 2.5f, "${limits.min} to ${limits.max} by $step, pressed at $press: $apart from the pointer at $at")
                }
                // Past either end it stays there.
                field.performMouseInput { moveTo(Offset(width + 40f, centerY)) }
                waitForIdle()
                assertEquals(limits.max, value, 1e-9)
                field.performMouseInput { release() }
            }
        }
    }

    /** With Shift a drag goes on from where the number stood, ten times slower, and does not leap as Shift is let go. */
    @Test
    fun shiftDragsAFillFromWhereItStands() {
        var value by mutableStateOf(37.0)
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(204.dp), limits = Limits(0.0, 100.0), onLive = { value = it }) }) {
            val field = onNodeWithContentDescription("Width")
            field.performKeyInput { keyDown(Key.ShiftLeft) }
            field.performMouseInput {
                moveTo(Offset(150f, centerY))
                press()
                repeat(6) { moveBy(Offset(4f, 0f)) }
            }
            waitForIdle()
            assertTrue(value in 37.5..38.5, "$value")
            val slow = value
            field.performKeyInput { keyUp(Key.ShiftLeft) }
            field.performMouseInput { moveBy(Offset(2f, 0f)) }
            waitForIdle()
            assertEquals(slow + 1, value, 0.6)
            field.performMouseInput { release() }
        }
    }

    /** The pointer may lie still once Escape is pressed, so the number is back before it moves again. */
    @Test
    fun escapePutsADraggedNumberBackAtOnce() {
        var value by mutableStateOf(10.0)
        var kept = 0
        val escapes = Escapes()
        shown({
            CompositionLocalProvider(LocalEscapes provides escapes) {
                NumberField(value, { value = it; kept++ }, "Width", Modifier.width(150.dp), onLive = { value = it })
            }
        }) {
            val field = onNodeWithContentDescription("Width")
            field.performMouseInput {
                moveTo(center)
                press()
                repeat(10) { moveBy(Offset(4f, 0f)) }
            }
            waitForIdle()
            assertTrue(value > 10.0)
            runOnIdle { assertTrue(escapes.escape()) }
            waitForIdle()
            assertEquals(10.0, value)
            field.performMouseInput {
                moveBy(Offset(8f, 0f))
                release()
            }
            waitForIdle()
            assertEquals(10.0 to 0, value to kept)
        }
    }

    /** Also the movement that makes it a drag counts a tenth, however far that one went. */
    @Test
    fun aDragBegunWithShiftIsSlowFromItsFirstMovement() {
        var value by mutableStateOf(10.0)
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(150.dp), onLive = { value = it }) }) {
            val field = onNodeWithContentDescription("Width")
            field.performKeyInput { keyDown(Key.ShiftLeft) }
            field.performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(43f, 0f))
            }
            waitForIdle()
            assertEquals(11.0, value, 0.05)
            field.performMouseInput { release() }
            field.performKeyInput { keyUp(Key.ShiftLeft) }
        }
    }

    /** Across the whole field it goes from the least to the most, evenly by what it multiplies. */
    @Test
    fun aWideRangeIsDraggedByWhatItMultiplies() {
        fun after(from: Double, limits: Limits): Double {
            var value by mutableStateOf(from)
            shown({ NumberField(value, { value = it }, "Width", Modifier.width(150.dp), limits = limits) }) {
                onNodeWithContentDescription("Width").performMouseInput {
                    moveTo(center)
                    press()
                    repeat(10) { moveBy(Offset(4f, 0f)) }
                    release()
                }
                waitForIdle()
            }
            return value
        }
        val wide = Limits(0.01, 100.0, logarithmic = true)
        // Dragged to 115 of 150: the fill ends there, whatever it was.
        assertEquals(wide.at((115.0 - 2) / 146), after(0.1, wide), 0.1)
        assertEquals(after(0.1, wide), after(90.0, wide))
        // With nothing to multiply from, it is straight.
        assertEquals(after(10.0, Limits(0.0, 100.0)), after(10.0, Limits(0.0, 100.0, logarithmic = true)))
        assertEquals(0.5f, wide.filled(1.0))
    }

    /** What is around takes a press at once, or a later movement, in either pass: the number stays as it was, and is not entered. */
    @Test
    fun aGestureOfWhatIsAroundLeavesTheNumber() {
        for (pass in listOf(PointerEventPass.Initial, PointerEventPass.Main)) for (from in 0..8) {
            // In the Main pass what the field drags is used already, so only what comes before the drag can be taken.
            if (pass == PointerEventPass.Main && from !in 1..1) continue
            var value by mutableStateOf(10.0)
            val kept = mutableListOf<Double>()
            var shownLive = 10.0
            val around = Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    var heard = -1
                    while (true) {
                        val event = awaitPointerEvent(pass)
                        if (event.changes.any { it.pressed }) heard++
                        if (heard >= from) event.changes.forEach { it.consume() }
                    }
                }
            }
            shown({ Box(around) { NumberField(value, { value = it; kept += it }, "Width", Modifier.width(150.dp), onLive = { shownLive = it }) } }) {
                onNodeWithContentDescription("Width").performTouchInput {
                    down(center)
                    moveBy(Offset(2f, 0f))
                    repeat(10) { moveBy(Offset(8f, 0f)) }
                    up()
                }
                waitForIdle()
                assertEquals(emptyList<Double>() to 10.0, kept to shownLive, "$pass from $from")
                onNode(hasSetTextAction()).assertDoesNotExist()
            }
        }
    }

    @Test
    fun aSliderDraggedByWhatIsAroundGoesBack() {
        var value by mutableStateOf(5.0)
        val kept = mutableListOf<Double>()
        var moves = 0
        val around = Modifier.pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.pressed && it.previousPressed && ++moves > 3) it.consume() } }
        }
        shown({ Box(around) { Slider(value, { value = it; kept += it }, Limits(0.0, 10.0), "Wear", "", Modifier.width(200.dp), onLive = { value = it }) } }) {
            onNodeWithContentDescription("Wear").performTouchInput {
                down(centerLeft)
                repeat(8) { moveBy(Offset(4f, 0f)) }
                up()
            }
            waitForIdle()
            assertEquals(emptyList<Double>() to 5.0, kept to value)
        }
    }

    /** Undone, refused, or held to what it was: typed in again, a number begins from its value, not from what was typed last. */
    @Test
    fun aNumberIsTypedInAgainFromItsValue() {
        for (takes in listOf<(Double) -> Double>({ it }, { 2.0 })) {
            var value by mutableStateOf(2.0)
            shown({ NumberField(value, { value = takes(it) }, "Width", Modifier.width(150.dp)) }) {
                box().performClick()
                box().performTextReplacement("5")
                box().performKeyInput { pressKey(Key.Enter) }
                waitForIdle()
                assertEquals(takes(5.0), value)
                value = 2.0
                waitForIdle()
                box().performClick()
                waitForIdle()
                onNode(hasSetTextAction()).assertTextEquals("2")
            }
        }
    }

    /** One the program does not take, and stays as it was. */
    @Test
    fun aTextNotTakenGoesBackToItsValue() {
        val asked = mutableListOf<String>()
        shown({ Field("Bore", { asked += it }, "Name", Modifier.width(150.dp)) }) {
            box().performClick()
            box().performTextReplacement("Shaft")
            box().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("Shaft"), asked)
            box().assertTextEquals("Bore")
        }
    }

    @Test
    fun aRefusedNameIsNotKept() {
        val kept = mutableListOf<String>()
        shown({ Field("Bore", { kept += it }, "Name", Modifier.width(150.dp), check = { if ('/' in it) Refusal("A name cannot hold a slash.") else null }) }) {
            box().performClick()
            box().performTextReplacement("Bore/2")
            box().performKeyInput { pressKey(Key.Enter) }
            onNodeWithText("A name cannot hold a slash.").assertExists()
            assertEquals(emptyList(), kept)
        }
    }

    @Test
    fun aSelectOpensAndIsChosenFromByKeys() {
        var chosen by mutableStateOf(0)
        shown({ SelectField(listOf(Option(0, "Smooth"), Option(1, "Linear"), Option(2, "Sharp")), chosen, { chosen = it }, "Falloff", Modifier.width(150.dp)) }) {
            onNodeWithContentDescription("Falloff").performClick()
            onNodeWithText("Linear").performClick()
            waitForIdle()
            assertEquals(1, chosen)
            onNodeWithText("Sharp").assertDoesNotExist()
            // The press left the keyboard with the view: Tab brings it to the field.
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            onNodeWithContentDescription("Falloff").performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
            assertEquals(2, chosen)
        }
    }

    @Test
    fun aLineStandsBetweenTheGroupsOfASelect() {
        var chosen by mutableStateOf(0)
        val blends = listOf(Option(0, "Normal"), Option(1, "Darken", line = true), Option(2, "Multiply"), Option(3, "Lighten", line = true))
        shown({ SelectField(blends, chosen, { chosen = it }, "Blend", Modifier.width(150.dp), placeholder = "none") }) {
            onNodeWithContentDescription("Blend").performClick()
            waitForIdle()
            fun top(name: String) = onNodeWithText(name).fetchSemanticsNode().positionInRoot.y
            assertTrue(top("Lighten") - top("Multiply") > top("Multiply") - top("Darken"), "no line over Lighten")
            onNodeWithText("Lighten").performClick()
            waitForIdle()
            assertEquals(3, chosen)
        }
    }

    @Test
    fun aTagIsAddedByACommaAndTakenOutByBackspace() {
        var tags by mutableStateOf(listOf("panels"))
        shown({ TagField(tags, { tags = it }, "Tags", Modifier.width(300.dp)) }) {
            box().performClick()
            box().performTextInput("ux,")
            waitForIdle()
            assertEquals(listOf("panels", "ux"), tags)
            box().performKeyInput {
                pressKey(Key.Backspace)
                pressKey(Key.Backspace)
            }
            waitForIdle()
            assertEquals(listOf("panels"), tags)
        }
    }

    @Test
    fun aKeyFieldTakesAChord() {
        var keys by mutableStateOf<Shortcut>(emptyList())
        shown({ KeyField(keys, { keys = it }, "Extrude", sequences = false) }) {
            onNodeWithContentDescription("Extrude").performClick()
            onNodeWithContentDescription("Extrude").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.E) } }
            waitForIdle()
            assertEquals(listOf("Shift", "E"), keys.single())
        }
    }

    @Test
    fun anInlineEditKeepsItsNameOnEnterAndDropsItOnEscape() {
        for ((key, expected) in listOf(Key.Enter to listOf("Rib"), Key.Escape to emptyList())) {
            val names = mutableListOf<String>()
            var ended = 0
            shown({ InlineEdit("Seat", { names += it }, { ended++ }, Modifier.width(200.dp)) }) {
                waitForIdle()
                box().performTextReplacement("Rib")
                box().performKeyInput { pressKey(key) }
                waitForIdle()
                assertEquals(expected, names)
                assertEquals(1, ended)
            }
        }
    }

    @Test
    fun aPressOnAnythingElseEndsAName() {
        val names = mutableListOf<String>()
        var ended = 0
        shown({ Column { InlineEdit("Seat", { names += it }, { ended++ }, Modifier.width(200.dp), takesEmpty = true); Box(Modifier.size(60.dp).testTag("gap")) } }) {
            waitForIdle()
            box().performTextReplacement("")
            box().performMouseInput { click() }
            waitForIdle()
            assertEquals(0, ended)
            onNodeWithTag("gap").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf(""), names)
            assertEquals(1, ended)
        }
    }

    @Test
    fun aProgramSeesTheKeysOfEveryTextTypedIn() {
        val keys = mutableListOf<Key>()
        val hears = Modifier.onPreviewKeyEvent { false.also { _ -> if (it.type == KeyEventType.KeyDown) keys += it.key } }
        shown({ CompositionLocalProvider(LocalTypedIn provides hears) { InlineEdit("Seat", {}, {}, Modifier.width(200.dp)) } }) {
            waitForIdle()
            box().performKeyInput { pressKey(Key.B) }
            assertEquals(listOf(Key.B), keys)
        }
    }

    @Test
    fun aPickIsFoundByNameAndTakenWithEnter() {
        var picked = -1
        shown({ PickerGrid(listOf("Soft", "Hard", "Horn").mapIndexed { at, name -> Pick(at, name) {} }, 0, { picked = it }, "Search", Modifier.width(280.dp)) }) {
            waitForIdle()
            box().performTextInput("hor")
            box().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(2, picked)
        }
    }

    /** Letters and Enter that come within one frame: what the last frame listed is no longer what was asked for. */
    @Test
    fun aSearchedChoiceTakesWhatIsTypedBeforeItIsDrawn() {
        var chosen by mutableStateOf(0)
        shown({ SelectField(List(20) { Option(it, "Font ${'a' + it}") }, chosen, { chosen = it }, "Font", Modifier.width(150.dp)) }) {
            onNodeWithContentDescription("Font").performClick()
            waitForIdle()
            val field = onNode(hasSetTextAction())
            val type = checkNotNull(field.fetchSemanticsNode().config[SemanticsActions.SetText].action)
            mainClock.autoAdvance = false
            runOnUiThread { type(AnnotatedString("font k")) }
            field.performKeyInput { keyDown(Key.Enter) }
            assertEquals(10, chosen)
        }
    }

    /** Thousands of fonts: only the rows in view are there, the keys and letters go about all of them, and filters narrow them. */
    @Test
    fun aLongListOfChoicesDrawsOnlyWhatIsInView() {
        var chosen by mutableStateOf(1500)
        var even by mutableStateOf(false)
        val drawn = mutableSetOf<Int>()
        val fonts = List(2000) { at -> Option(at, "Font $at", picture = { SideEffect { drawn += at } }) }
        shown({
            SelectField(
                fonts, chosen, { chosen = it }, "Font", Modifier.width(150.dp),
                filters = { Chip("Even", even, { even = it }) }, passes = { !even || it % 2 == 0 },
            )
        }) {
            onNodeWithContentDescription("Font").performClick()
            waitForIdle()
            assertTrue(drawn.size < 60, "${drawn.size} rows drawn")
            onAllNodesWithText("Font 1500")[1].assertIsDisplayed()
            repeat(20) { onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionDown) } }
            waitForIdle()
            onNodeWithText("Font 1520").assertIsDisplayed()
            onNodeWithText("Even").performClick()
            waitForIdle()
            onNodeWithText("Font 1501").assertDoesNotExist()
            // The press left the keys with the search.
            onNode(hasSetTextAction()).assertIsFocused().performTextInput("199")
            waitForIdle()
            onNodeWithText("Font 1990").assertIsDisplayed()
            onNodeWithText("Font 1991").assertDoesNotExist()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals(0, chosen % 2)
            assertNotEquals(1500, chosen)
        }
    }

    @Test
    fun anAnchorIsMovedByTheArrows() {
        var at by mutableStateOf(Anchor.Centre)
        shown({ AnchorPicker(at, { at = it }, "Held by") }) {
            onNodeWithContentDescription("Bottom").performClick()
            waitForIdle()
            assertEquals(Anchor.Bottom, at)
        }
    }

    @Test
    fun aDialHoldsAtFifteenAndCountsOnPastATurn() {
        assertEquals(45.0, heldAt(43.2))
        assertEquals(40.0, heldAt(40.4))
        assertEquals(370.0, turnedTo(355.0, 10.0))
        assertEquals(-5.0, turnedTo(3.0, 355.0))
        assertEquals(90.0, pointedAt(Offset(0f, -10f), Zero.Right, clockwise = false))
        assertEquals(90.0, pointedAt(Offset(10f, 0f), Zero.Up, clockwise = true))
        var angle by mutableStateOf(0.0)
        shown({ Dial(angle, { angle = it }, "Angle") }) {
            onNodeWithContentDescription("Angle").performMouseInput { click(topCenter + Offset(0f, 2f)) }
            waitForIdle()
            assertEquals(90.0, angle)
        }
    }

    /** Three that share a row ask each how wide its number is: at rest it is still that of its text. */
    @Test
    fun aNumberAtRestIsAsWideAsItsText() = shown({
        Row(Modifier.width(IntrinsicSize.Max)) { NumberField(-1200.5, {}, "Width", unit = Measure.Centimetres) }
    }) {
        assertTrue(box().fetchSemanticsNode().size.width > 40, "its number has no room")
    }

    @Test
    fun aParametersNameIsPressedWithoutEnteringTheField() {
        val gone = mutableListOf<String>()
        shown({
            CompositionLocalProvider(LocalMaths provides Sums(names = { name, _ -> 96.0.takeIf { name == "seat" } }), LocalParameters provides Parameters(setOf("seat")) { gone += it }) {
                NumberField(48.0, {}, "Width", Modifier.width(230.dp), sum = "seat / 2", onSum = {})
            }
        }) {
            box().performKeyInput { keyDown(Key.CtrlLeft) }
            box().performMouseInput { click(Offset(8f, height / 2f)) }
            waitForIdle()
            assertEquals(listOf("seat"), gone)
        }
    }

    @Test
    fun aPictureStandsInAReferenceOnlyWhereItPoints() {
        var value by mutableStateOf<String?>("Steel")
        shown({ ReferenceField(value, {}, "Material", { Box(Modifier.testTag("ball")) }, Modifier.width(200.dp)) }) {
            onNodeWithTag("ball", useUnmergedTree = true).assertExists()
            value = null
            waitForIdle()
            onNodeWithTag("ball", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    /** Beside its field alone it would lie over the names of the panel's other values. */
    @Test
    fun aColoursPickerOpensClearOfThePanelItIsIn() {
        shown({
            Panel("Material", Modifier.padding(start = 500.dp).width(288.dp).testTag("panel")) {
                PropertyRow("Base colour") { ColourField(Paint.Solid(Color.Red), {}, "Base colour", Modifier.weight(1f)) }
            }
        }) {
            onNodeWithContentDescription("Base colour").performClick()
            waitForIdle()
            val field = onNodeWithContentDescription("Strength and light").getBoundsInRoot()
            assertEquals(onNodeWithTag("panel").getBoundsInRoot().left - 10.dp - 12.dp, field.right)
        }
    }

    /** A dialog opened from a panel is no part of it. */
    @Test
    fun aColoursPickerInADialogOpensBesideItsField() {
        shown({
            Panel("Material", Modifier.padding(start = 100.dp).width(288.dp)) {
                Popup { Box(Modifier.padding(start = 400.dp).width(288.dp).floating(Floating.Dialog)) { FloatingContent { ColourField(Paint.Solid(Color.Red), {}, "Base colour") } } }
            }
        }) {
            onNodeWithContentDescription("Base colour").performClick()
            waitForIdle()
            val field = onNodeWithContentDescription("Strength and light").getBoundsInRoot()
            assertEquals(onNodeWithContentDescription("Base colour").getBoundsInRoot().left - 10.dp - 12.dp, field.right)
        }
    }

    @Test
    fun tilesAreWalkedAcrossAndDown() {
        var shape by mutableStateOf("A")
        runComposeUiTest {
            setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { ChoiceTiles("ABCDE".map { Choice("$it", "Shape $it", enabled = it != 'C') }, shape, { shape = it }) } }
            onNodeWithText("Shape A").performClick()
            fun press(key: Key) = onNodeWithText("Shape A").performKeyInput { pressKey(key) }
            press(Key.DirectionDown)
            assertEquals("D", shape)
            press(Key.DirectionDown)
            assertEquals("D", shape)
            press(Key.DirectionUp)
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            assertEquals("D", shape)
        }
    }

    @Test
    fun aPointGoesBackAndTakesFieldsOfTheProgram() {
        val said = mutableListOf<String>()
        runComposeUiTest {
            setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { AxisField("Place", changed = "0, 0, 0", onBack = { said += "back" }) { axis, place -> NumberField(1.0, {}, "Place ${axis.name}", place, axis = axis.color()) } } }
            onNodeWithContentDescription("Place Y").assertExists()
            onNodeWithContentDescription("0, 0, 0", substring = true).performClick()
            assertEquals(listOf("back"), said)
        }
    }

    @Test
    fun aSteppedRangeFillsButDragsByItsStep() {
        var spacing by mutableStateOf(1.0)
        runComposeUiTest {
            setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { NumberField(spacing, { spacing = it }, "Spacing", Modifier.width(100.dp), step = 0.1, limits = Limits(0.0, 100.0, stepped = true)) } }
            onNodeWithContentDescription("Spacing").performMouseInput {
                moveTo(Offset(20f, 10f))
                press()
                repeat(43) { moveBy(Offset(1f, 0f)) }
                release()
            }
            waitForIdle()
            assertEquals(2.0, spacing)
        }
    }

    @Test
    fun aLongListOfFontsReadsOnlyWhatIsSeenOfIt() {
        val seen = mutableListOf<Int>()
        val fonts = List(200) { Option(it, "Font $it", end = DittoIcons.CloudDownload.takeIf { _ -> it == 1 }, endTip = "Fetched when chosen", onShown = { seen += it }) }
        shown({ SelectField(fonts, null, {}, "Font", Modifier.width(200.dp), placeholder = "Not set", warns = true) }) {
            assertEquals(emptyList<Int>(), seen)
            onNodeWithContentDescription("Font").performClick()
            waitForIdle()
            assertTrue(0 in seen && seen.size < 40, "$seen")
            onNodeWithContentDescription("Fetched when chosen").assertExists()
        }
    }
}
