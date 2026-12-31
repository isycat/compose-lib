package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A mode with its own menu, the menus that float over a view, what stays of an open sub-section, and a field that knows its names. */
@OptIn(ExperimentalTestApi::class)
class ApprovedPartsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(700.dp, 600.dp)) { content() } } }
        waitForIdle()
        test()
    }

    private var on by mutableStateOf("Schematic")
    private var width by mutableStateOf(600.dp)
    private var bone by mutableStateOf("hand")

    private fun ComposeUiTest.press(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    @Test
    fun aModeOpensItsMenuOnlyOnceItIsOn() = shown({
        ModeSelector(listOf(Mode("Schematic", "Schematic"), Mode("Board", "Board") { listOf(MenuItem("Rev B"), MenuItem("Slim")) }), on, { on = it })
    }) {
        val narrow = onNodeWithText("Board").fetchSemanticsNode().boundsInRoot.width
        press("Board")
        assertEquals("Board", on)
        onNodeWithText("Rev B").assertDoesNotExist()
        val bar = onNodeWithText("Board").fetchSemanticsNode().boundsInRoot
        assertTrue(bar.width > narrow, "no arrow came")
        press("Board")
        val menu = onNodeWithText("Rev B").fetchSemanticsNode().boundsInWindow
        assertTrue(menu.top > bar.bottom && menu.left >= bar.left, "$menu is not under $bar")
        press("Slim")
        onNodeWithText("Rev B").assertDoesNotExist()
        press("Schematic")
        assertEquals("Schematic", on)
        assertEquals(narrow, onNodeWithText("Board").fetchSemanticsNode().boundsInRoot.width)
    }

    @Test
    fun downOpensTheMenuOfAMode() = shown({ ModeSelector(listOf(Mode("Board", "Board") { listOf(MenuItem("Rev B")) }), "Board", {}) }) {
        onNodeWithText("Board").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithText("Board").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        onNodeWithText("Rev B").assertExists()
    }

    private val menus = listOf("Add" to DittoIcons.Add, "Tracks" to DittoIcons.Edit, "Arrange" to DittoIcons.Tune, "Check" to DittoIcons.Search)

    private fun ComposeUiTest.at(wide: Dp): Pair<Float, List<String>> {
        width = wide
        waitForIdle()
        val names = menus.map { it.first }
        val words = names.filter { onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() }
        val icons = names.filter { onAllNodes(hasContentDescription(it)).fetchSemanticsNodes().isNotEmpty() }
        val more = onAllNodes(hasContentDescription("More")).fetchSemanticsNodes().map { "More" }
        val bar = onNodeWithTag("bar").fetchSemanticsNode().boundsInRoot
        assertTrue(bar.width <= wide.value + 0.5f, "$bar is wider than $wide")
        return bar.width to words.map { "word $it" } + icons + more
    }

    /** All of the names go at once and no menu is lost; only then do whole menus go into More, the last ones first. */
    @Test
    fun theMenusLoseTheirNamesBeforeAnyIsPutAway() {
        val ran = mutableListOf<String>()
        shown({
            Box(Modifier.width(width)) {
                FloatingMenus(menus.map { (name, icon) -> FloatingMenu(name, icon) { listOf(MenuItem("$name it") { ran += name }) } }, Modifier.testTag("bar"))
            }
        }) {
            val (full, all) = at(600.dp)
            assertEquals(menus.map { "word ${it.first}" }, all)
            assertEquals(all, at(full.dp).second)
            val (icons, bare) = at((full - 1).dp)
            assertEquals(menus.map { it.first }, bare)
            assertEquals(bare, at(icons.dp).second)
            // 4 at each side, 34 for an icon with its arrow and 2 between them, as in the mock of the narrow window.
            assertEquals(4 * 34f + 3 * 2 + 8, icons, 0.5f)
            assertEquals(34f + 2 + 26 + 8, at(70.dp).first, 0.5f)
            assertEquals(listOf("Add", "More"), at(70.dp).second)
            assertEquals(listOf("Add", "Tracks", "Arrange", "More"), at((icons - 1).dp).second)
            onNodeWithContentDescription("Tracks").performClick()
            waitForIdle()
            press("Tracks it")
            onNodeWithContentDescription("More").performClick()
            waitForIdle()
            press("Check")
            press("Check it")
            assertEquals(listOf("Tracks", "Check"), ran)
            assertEquals(listOf("More"), at(40.dp).second)
        }
    }

    @Test
    fun whatASubSectionHoldsStaysWhileItIsOpen() = shown({ SubSection("Walk", DittoIcons.Tune, true, {}, summary = "962 poses") { Text("inside") } }) {
        onNodeWithText("inside").assertExists()
        onNodeWithText("962 poses", useUnmergedTree = true).assertExists()
    }

    private val bones = FieldNames(
        listOf(Option("", "All of it")) + List(20) { Option("bone$it", "bone$it") } + Option("hand", "hand").apply { within = "arm" }, "Search bones", unknown = { "$it is none of the bones" },
    )

    private fun ComposeUiTest.arrow() = onNodeWithContentDescription("Choose from the list: Bone")

    @Test
    fun theArrowOpensAllNamesAndAChoiceIsKept() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = bones) }) {
        arrow().performClick()
        waitForIdle()
        onNodeWithText("bone19").assertExists()
        onNode(hasSetTextAction() and isFocused()).performTextInput("bone7")
        waitForIdle()
        press("bone7", 1)
        assertEquals("bone7", bone)
        arrow().performClick()
        waitForIdle()
        press("All of it")
        assertEquals("", bone)
    }

    private fun ComposeUiTest.press(text: String, last: Int) {
        val found = onAllNodes(hasText(text))
        found[found.fetchSemanticsNodes().size - last].performClick()
        waitForIdle()
    }

    /** What is typed is kept though it is none of them, and the sign waits until the typing is over. */
    @Test
    fun anUnknownNameStaysAndIsMarked() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = bones) }) {
        val sign = "tail is none of the bones"
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performTextReplacement("tail")
        waitForIdle()
        onNodeWithContentDescription(sign).assertDoesNotExist()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("tail", bone)
        onNodeWithContentDescription(sign).assertExists()
        bone = ""
        waitForIdle()
        onNodeWithContentDescription(sign).assertDoesNotExist()
    }

    @Test
    fun aNewNameIsNotMarkedWhereItIsAsGood() = shown({ Field("tail", {}, "Bone", names = FieldNames(bones.options, fresh = true)) }) {
        onNodeWithContentDescription("“tail” isn’t in the list").assertDoesNotExist()
        arrow().assertExists()
    }

    @Test
    fun typingStillOffersAndDownOpensAllWhereNothingIsOffered() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = bones) }) {
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        onNodeWithText("All of it").assertExists()
        // The search of the list, which lies in a window over the field's.
        val search = onAllNodes(hasSetTextAction() and isFocused())
        search[search.fetchSemanticsNodes().size - 1].performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("All of it").assertDoesNotExist()
        onNode(hasSetTextAction()).assertIsFocused()
        onNode(hasSetTextAction()).performTextReplacement("bone1")
        waitForIdle()
        onNodeWithText("bone12").assertExists()
        onNodeWithText("All of it").assertDoesNotExist()
    }

    private val channels = FieldNames(listOf("Roughness", "Metallic", "Height").map { Option(it, it) }, fresh = true)

    private fun ComposeUiTest.channel() = onNode(hasSetTextAction())

    /** A short list has no search: the caret stays in the field, and any name can be typed over the open list. */
    @Test
    fun theCaretStaysInTheFieldWhileAShortListIsOpen() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = channels) }) {
        arrow().performClick()
        waitForIdle()
        onNodeWithText("Metallic").assertExists()
        channel().assertIsFocused()
        channel().performTextReplacement("Wetness")
        waitForIdle()
        onNodeWithText("Metallic").assertDoesNotExist()
        channel().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Wetness", bone)
    }

    @Test
    fun theKeysMoveInAShortListAndChooseFromIt() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = channels) }) {
        channel().performClick()
        fun key(key: Key) {
            channel().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.Enter)
        assertEquals("Metallic", bone)
        onNodeWithText("Height").assertDoesNotExist()
        channel().assertIsFocused()
        key(Key.DirectionDown)
        onNodeWithText("Height").assertExists()
        key(Key.Escape)
        onNodeWithText("Height").assertDoesNotExist()
        channel().assertIsFocused()
        assertEquals("Metallic", bone)
    }

    @Test
    fun aShortListIsChosenFromByThePointerAndClosedByItsArrow() = shown({ Field(bone, { bone = it }, "Bone", Modifier.width(200.dp), names = channels) }) {
        arrow().performClick()
        waitForIdle()
        press("Height")
        assertEquals("Height", bone)
        onNodeWithText("Metallic").assertDoesNotExist()
        channel().assertIsFocused()
        arrow().performClick()
        waitForIdle()
        onNodeWithText("Metallic").assertExists()
        arrow().performClick()
        waitForIdle()
        onNodeWithText("Metallic").assertDoesNotExist()
    }

    /** What is gone is no choice of the list's, and its name stays until another is chosen. */
    @Test
    fun whatIsGoneKeepsItsNameAndIsMarked() {
        var chosen by mutableStateOf("oak")
        shown({ SelectField(listOf(Option("ash", "Ash"), Option("elm", "Elm")), chosen, { chosen = it }, "Material", Modifier.width(200.dp).testTag("field"), gone = Option("oak", "Oak", why = "Oak was deleted")) }) {
            fun line() = onNodeWithTag("field").captureToImage().toPixelMap().let { it[it.width / 2, 0] }
            assertEquals(Scheme.Dark.colors.warning, line())
            onNodeWithContentDescription("Oak was deleted", useUnmergedTree = true).assertExists()
            onNodeWithText("Oak", useUnmergedTree = true).performClick()
            waitForIdle()
            assertEquals(Scheme.Dark.colors.primary, line(), "the ring of the open field")
            assertEquals(1, onAllNodes(hasText("Oak"), useUnmergedTree = true).fetchSemanticsNodes().size)
            press("Elm")
            assertEquals("elm", chosen)
            assertTrue(line() != Scheme.Dark.colors.warning, "still amber")
            onNodeWithContentDescription("Oak was deleted", useUnmergedTree = true).assertDoesNotExist()
            onNodeWithText("Oak", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    /** The name and the arrow in the grey of the modes that are off, but under the pointer. */
    @Test
    fun menusOverAViewRestInTheGreyOfTheModes() = shown({ FloatingMenus(listOf(FloatingMenu("Add", DittoIcons.Add) { listOf(MenuItem("Cube")) }), Modifier.testTag("bar")) }) {
        fun brightest() = onNodeWithTag("bar").captureToImage().toPixelMap().let { map -> (0 until map.width).maxOf { x -> (0 until map.height).maxOf { y -> map[x, y].luminance() } } }
        val grey = Scheme.Dark.colors.onSurfaceVariant.luminance()
        val bright = Scheme.Dark.colors.onSurface.luminance()
        assertTrue(brightest() < (grey + bright) / 2, "at rest ${brightest()}, grey is $grey")
        onNodeWithText("Add").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(brightest() > (grey + bright) / 2, "pointed at ${brightest()}, bright is $bright")
        onNodeWithText("Add").performMouseInput { exit() }
        waitForIdle()
        assertTrue(brightest() < (grey + bright) / 2, "left ${brightest()}")
    }

    /** The list a field opens stands under it or over it and never on it, and one wider than the field ends where that ends if it must. */
    @Test
    fun theListNeverLiesOnItsField() {
        val names = List(20) { Option("bone$it", "bone$it").apply { beside = "in root, pelvis, spine and neck" } }
        for ((top, left) in listOf(40 to 0, 700 to 0, 380 to 0, 380 to 824)) for (typed in listOf(true, false)) runComposeUiTest {
            setContent {
                DittoTheme(reduceMotion = true) {
                    Box(Modifier.size(1024.dp, 768.dp)) {
                        Box(Modifier.offset(left.dp, top.dp).width(200.dp).testTag("field")) {
                            if (typed) Field("bone3", {}, "Bone", names = FieldNames(names)) else SelectField(names, "bone3", {}, "Bone")
                        }
                    }
                }
            }
            if (typed) arrow().performClick() else onNodeWithTag("field").performClick()
            waitForIdle()
            val field = onNodeWithTag("field").getUnclippedBoundsInRoot()
            val search = onAllNodes(hasSetTextAction() and isFocused()).let { it[it.fetchSemanticsNodes().size - 1] }.getUnclippedBoundsInRoot()
            val rows = onAllNodes(hasText("bone", substring = true)).fetchSemanticsNodes()
            val said = "field at $left, $top, typed $typed: search $search, field $field"
            val under = search.top >= field.bottom
            assertTrue(under || search.bottom <= field.top, said)
            if (left > 0) assertTrue(search.right <= field.right && search.left < field.left, said)
            else assertEquals(field.left.value + 34, search.left.value, 2f, said)
            assertTrue(rows.isNotEmpty(), said)
        }
    }
}
