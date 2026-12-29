package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lists a program keeps the keys of ([SuggestionList], [MenuChoices]), and a menu in a popup of its own ([MenuContent]). */
@OptIn(ExperimentalTestApi::class)
class OffersTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(900.dp, 700.dp)) { content() } } }
        test()
    }

    private val said = mutableListOf<String>()

    /** How many rows are made, in sight or not. */
    private fun ComposeUiTest.rows() = onAllNodes(hasText("offer", substring = true)).fetchSemanticsNodes().size

    @Test
    fun onlyTheRowsInSightAreMadeAndTheLitOneIsWhole() {
        var lit by mutableIntStateOf(0)
        val offers = List(5000) { Suggestion("offer$it.", "Int") }
        shown({ SuggestionList(offers, lit, {}, most = 12) }) {
            assertTrue(rows() <= 14, "${rows()} rows made")
            for (at in listOf(11, 40, 4999, 2500, 0)) {
                lit = at
                onNodeWithText("offer$at.").assertIsDisplayed()
                assertEquals(32.dp, with(density) { onNodeWithText("offer$at.").fetchSemanticsNode().boundsInRoot.height.toDp() }, "offer $at whole")
            }
        }
    }

    @Test
    fun aScreenReaderHearsHowManyThereAreAndScrollsToOneOutOfSight() {
        shown({ SuggestionList(List(100) { Suggestion("offer$it.") }, 0, {}) }) {
            val list = onNode(hasScrollToIndexAction())
            assertEquals(100, list.fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount)
            list.performScrollToIndex(60)
            onNodeWithText("offer60.").assertIsDisplayed()
        }
    }

    @Test
    fun newOffersShowFromTheirFirst() {
        var offers by mutableStateOf(List(100) { Suggestion("offer$it.") })
        var lit by mutableIntStateOf(80)
        shown({ SuggestionList(offers, lit, {}) }) {
            onNodeWithText("offer80.").assertIsDisplayed()
            mainClock.autoAdvance = false
            offers = List(100) { Suggestion("offer new$it.") }
            lit = 0
            mainClock.advanceTimeByFrame()
            onNodeWithText("offer new0.").assertIsDisplayed()
        }
    }

    /** What a letter costs, counted: each time composed, measured and laid out as a line of text. */
    @Test
    fun aLetterTypedComposesAndLaysOutNothingAgain() {
        fun named(names: List<String>) = names.map { Suggestion(it, "of $it", mark = "f") }
        val names = List(100) { "onClick${('a' + it % 26)}$it" }
        var offers by mutableStateOf(named(names))
        var typed by mutableStateOf("")
        var lit by mutableIntStateOf(0)
        var composed = 0
        var measured = 0
        lateinit var lines: Lines
        val counting = Modifier.composed { composed++; this }.layout { content, room ->
            measured++
            content.measure(room).let { layout(it.width, it.height) { it.place(0, 0) } }
        }
        shown({
            lines = LocalLines.current!!
            SuggestionList(offers, lit, {}, counting, width = 460.dp, most = 12, typed = typed, code = true, foot = "$lit of 100")
        }) {
            fun cost(what: String, laidOut: Int, change: () -> Unit) {
                waitForIdle()
                val before = lines.laidOut
                composed = 0
                measured = 0
                change()
                waitForIdle()
                assertEquals("composed 0, measured 0", "composed $composed, measured $measured", what)
                assertTrue(lines.laidOut - before <= laidOut, "$what: ${lines.laidOut - before} lines laid out, $laidOut at most")
            }
            // The font's letters are looked at once, as wide each.
            cost("the first letter", 1 + 5) { typed = "o" }
            for (letters in listOf("on", "onC", "onCl")) cost("the letters $letters", 1) { typed = letters }
            cost("a letter taken back", 0) { typed = "onC" }
            // One in ten goes: those that come into sight are laid out, the others were.
            cost("a letter that leaves fewer", 1 + 3 * 2) {
                offers = named(names.filterIndexed { at, _ -> at % 10 != 3 })
                typed = "onCli"
            }
            // The first arrow after a letter keeps the rows as they are drawn; from the next on only those that change are.
            cost("another lit", 1) { lit = 1 }
            for (to in listOf(2, 3, 20, 21)) {
                val before = lines.askedFor
                cost("the arrow to $to", if (to == 20) 1 + 12 * 2 else 1 + 2) { lit = to }
                // The row left, the one come to and the one scrolled into sight, of five lines at most, and the foot, of six.
                if (to != 20) assertTrue(lines.askedFor - before <= 3 * 5 + 6, "the arrow to $to: ${lines.askedFor - before} lines drawn")
            }
        }
    }

    /** Rows are used again for the next offers, so one may lie under a pointer already down. */
    @Test
    fun aPressBegunOnAnOfferTakesNoOther() {
        var offers by mutableStateOf(listOf(Suggestion("one"), Suggestion("two")))
        shown({ SuggestionList(offers, 0, { said += offers[it].text }) }) {
            onNodeWithText("two").performMouseInput { press() }
            offers = listOf(Suggestion("one"), Suggestion("three"))
            waitForIdle()
            onNodeWithText("three").performMouseInput { release() }
            assertEquals(emptyList(), said)
            onNodeWithText("three").performMouseInput { click() }
            assertEquals(listOf("three"), said)
        }
    }

    /** The offer under a finger goes with it as the list is scrolled, and is not what the finger came for. */
    @Test
    fun aFingerScrollsTheListAndTakesNothing() {
        shown({ Box(Modifier.testTag("list")) { SuggestionList(List(100) { Suggestion("offer$it.") }, 0, { said += "$it" }, most = 8) } }) {
            onNodeWithTag("list").performTouchInput {
                // Low in its row, which it is then still on when the list begins to go with it.
                down(center + Offset(0f, 28f))
                repeat(10) { moveBy(Offset(0f, -10f)) }
                advanceEventTime(300)
                up()
            }
            waitForIdle()
            assertEquals(emptyList(), said)
            onNodeWithText("offer0.").assertDoesNotExist()
            onNodeWithTag("list").performTouchInput { click(center) }
            assertEquals(1, said.size)
        }
    }

    /** Whatever its corners are said in, a kept shadow is the one Compose blurs whole. */
    @Test
    fun aKeptShadowIsAsItIsBlurredWhole() {
        for (shape in listOf(RoundedCornerShape(12.dp), CircleShape, RoundedCornerShape(20), RectangleShape)) {
            fun picture(kept: Boolean): ImageBitmap {
                val image = ImageBitmap(400, 400)
                val shadow = Shadow(radius = 16.dp, color = Color.Black.copy(alpha = 0.5f), offset = DpOffset(0.dp, 4.dp))
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(400f, 400f)) {
                    inset(50f) { if (kept) Shadows().draw(this, shape, shadow) else with(DropShadowPainter(shape, shadow)) { draw(size) } }
                }
                return image
            }
            val (a, b) = picture(true).toPixelMap() to picture(false).toPixelMap()
            val most = (0..<400).maxOf { y -> (0..<400).maxOf { x -> abs(a[x, y].alpha - b[x, y].alpha) } }
            assertTrue(most < 0.012f, "$shape differs by $most")
        }
    }

    @Test
    fun aPressTakesAnOfferAndLeavesTheKeyboard() {
        var focused = false
        shown({
            val keys = remember { FocusRequester() }
            LaunchedEffect(Unit) { keys.requestFocus() }
            Column {
                Box(Modifier.size(10.dp).focusRequester(keys).onFocusChanged { focused = it.isFocused }.focusable())
                SuggestionList(listOf(Suggestion("one"), Suggestion("two")), 0, { said += "$it" })
                MenuChoices(listOf(MenuHeading("Expressions"), MenuItem("a") { said += "a" }, MenuItem("b") { said += "b" }), 0, onLit = { said += "lit $it" })
            }
        }) {
            onNodeWithText("two").performMouseInput { click() }
            onNodeWithText("b").performMouseInput {
                moveTo(center)
                moveBy(Offset(2f, 0f))
                click()
            }
            assertEquals("1", said.first())
            assertEquals("b", said.last())
            assertTrue("lit 1" in said, "$said")
            assertTrue(focused, "the keyboard stays where it was")
        }
    }

    @Test
    fun theKeysGoIntoASubmenuAndOutAgain() {
        val entries = listOf(MenuItem("Cut") { said += "Cut" }, MenuItem("Case", submenu = { listOf(MenuItem("Upper") { said += "Upper" }, MenuItem("Lower") { said += "Lower" }) }))
        shown({ MenuContent(entries, { said += "closed" }) }) {
            val menu = onNode(isRoot() and androidx.compose.ui.test.hasAnyDescendant(hasText("Cut")))
            fun press(keys: List<Key>) = keys.forEach {
                menu.performKeyInput { pressKey(it) }
                waitForIdle()
            }
            press(listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight))
            onNodeWithText("Upper").assertIsDisplayed()
            press(listOf(Key.DirectionLeft))
            onNodeWithText("Upper").assertDoesNotExist()
            assertEquals(emptyList(), said, "Left leaves the submenu alone")
            press(listOf(Key.DirectionRight, Key.DirectionDown, Key.Enter))
            assertEquals(listOf("closed", "Lower"), said)
        }
    }

    /** A tick that takes a row away, or brings it back, moves no row above it, so the pointer is still on the tick. */
    @Test
    fun aRowThatGoesFromTheEyesMenuMovesNoneAboveIt() {
        var height by mutableStateOf(true)
        shown({
            Box(Modifier.fillMaxSize().padding(16.dp), Alignment.BottomEnd) {
                ViewEye {
                    listOf(MenuItem("Grid"), MenuItem("Height", checked = height) { height = !height }) +
                        listOfNotNull(MenuSetting("Depth") { Box(Modifier.size(80.dp, 28.dp)) }.takeIf { height }) + listOf(MenuItem("Reset view"))
                }
            }
        }) {
            fun top(row: String) = onNodeWithText(row).fetchSemanticsNode().boundsInWindow.top
            onNodeWithContentDescription("View").performClick()
            waitForIdle()
            val first = listOf("Grid", "Height").map(::top)
            val last = top("Reset view")
            for (shown in listOf(false, true, false)) {
                onNodeWithText("Height").performClick()
                waitForIdle()
                assertEquals(shown, height)
                assertEquals(first, listOf("Grid", "Height").map(::top))
                assertEquals(shown, top("Reset view") == last)
            }
        }
    }

    /** The names of a menu's settings are read whole, and their fields begin on one line. */
    @Test
    fun theLongestNameOfAMenusSettingsMakesTheirColumn() {
        shown({
            MenuContent(listOf("Wireframe overlay", "Depth").map { MenuSetting(it) { Box(Modifier.fillMaxWidth().height(28.dp).testTag("of $it")) } }, {})
        }) {
            val (long, short) = listOf("Wireframe overlay", "Depth").map { onNodeWithTag("of $it").fetchSemanticsNode().boundsInRoot }
            assertEquals(long.left, short.left)
            assertTrue(onNodeWithText("Wireframe overlay").fetchSemanticsNode().boundsInRoot.right <= long.left)
            assertTrue(long.left > 12f + 96f, "${long.left}")
        }
    }

    /** The looks of a view are tried one after another, so choosing one leaves the eye's menu open; what is done once closes it. */
    @Test
    fun aTickOfTheEyeLeavesItsMenuOpen() {
        var shading by mutableStateOf("Studio")
        var grid by mutableStateOf(false)
        shown({
            // Read outside the list, as a program does that hands its state down.
            val on = grid
            ViewEye {
                listOf(
                    MenuItem("Shading", submenu = { listOf("Studio", "Clay").map { MenuItem(it, checked = it == shading) { shading = it } } }),
                    MenuItem("Grid", checked = on) { grid = !grid },
                    MenuItem("Reset view") { said += "reset" },
                )
            }
        }) {
            onNodeWithContentDescription("View").performClick()
            onNodeWithText("Shading").performClick()
            for (look in listOf("Clay", "Studio", "Studio")) {
                onNodeWithText(look).performClick()
                waitForIdle()
                assertEquals(look, shading)
                onNodeWithText(look).assertIsDisplayed()
            }
            for (shown in listOf(true, false, true)) {
                onNodeWithText("Grid").performClick()
                waitForIdle()
                assertEquals(shown, grid)
                onNodeWithText("Grid").assertIsDisplayed()
            }
            onNodeWithText("Reset view").performClick()
            waitForIdle()
            assertEquals(listOf("reset"), said)
            onNodeWithText("Grid").assertDoesNotExist()
        }
    }

    /** But the one whose submenu is open. The next arrow lights the row it was on, and Enter before that runs nothing. */
    @Test
    fun noRowOfAMenuStaysLitOnceThePointerHasLeft() {
        val entries = listOf(MenuItem("Cut") { said += "Cut" }, MenuItem("Copy") { said += "Copy" }, MenuItem("Case", submenu = { listOf(MenuItem("Upper"), MenuItem("Lower")) }))
        shown({ ContextMenu({ entries }) { Box(Modifier.size(900.dp, 700.dp).testTag("under")) } }) {
            val under = onNodeWithTag("under")
            under.performMouseInput { click(Offset(20f, 20f), MouseButton.Secondary) }
            waitForIdle()
            fun lit(name: String) = onNodeWithText(name).captureToImage().toPixelMap().let { it[6, it.height / 2].blue > 0.16f }
            fun point(name: String) {
                onNodeWithText(name).performMouseInput {
                    moveTo(center - Offset(4f, 0f))
                    moveTo(center)
                }
                waitForIdle()
            }
            fun leave() {
                under.performMouseInput { moveTo(Offset(700f, 600f)) }
                waitForIdle()
            }
            fun press(key: Key) {
                onNode(isRoot() and androidx.compose.ui.test.hasAnyDescendant(hasText("Cut"))).performKeyInput { pressKey(key) }
                waitForIdle()
            }
            point("Copy")
            assertTrue(lit("Copy"), "lit under the pointer")
            leave()
            assertTrue(!lit("Copy"))
            press(Key.Enter)
            assertEquals(emptyList(), said)
            press(Key.DirectionDown)
            assertTrue(lit("Copy"), "an arrow lights the row it was on")
            leave()
            press(Key.DirectionUp)
            assertTrue(lit("Cut") && !lit("Copy"), "and the next goes on from there")

            point("Case")
            mainClock.advanceTimeBy(400)
            point("Lower")
            assertTrue(lit("Case") && lit("Lower"), "the way into the submenu stays lit")
            leave()
            assertTrue(lit("Case"), "open")
            assertTrue(!lit("Lower"))
            press(Key.DirectionUp)
            assertTrue(lit("Copy"), "the keys go on from the open row")
        }
    }

    /** A row's letter goes into its submenu, whose rows have letters too. */
    @Test
    fun aMenusLettersGoIntoItsSubmenus() {
        val entries = listOf(MenuItem("Upper") { said += "outer" }, MenuItem("Case", submenu = { listOf(MenuItem("Upper") { said += "Upper" }, MenuItem("Lower") { said += "Lower" }) }))
        shown({ MenuContent(entries, { said += "closed" }, letters = { texts -> texts.map { it.first() } }) }) {
            val menu = onNode(isRoot() and androidx.compose.ui.test.hasAnyDescendant(hasText("Case")))
            menu.performKeyInput { pressKey(Key.C) }
            onNodeWithText("Lower").assertIsDisplayed()
            menu.performKeyInput { pressKey(Key.U) }
            waitForIdle()
            assertEquals(listOf("closed", "Upper"), said)
        }
    }

    @Test
    fun aLongListOfChoicesKeepsTheLitOneInSight() {
        var lit by mutableIntStateOf(0)
        val entries = List(60) { MenuItem("choice $it.") }
        shown({ MenuChoices(entries, lit) }) {
            for (at in listOf(59, 30, 0)) {
                lit = at
                waitForIdle()
                onNodeWithText("choice $at.").assertIsDisplayed()
            }
            onNodeWithText("choice 0.").performClick()
        }
    }
}
