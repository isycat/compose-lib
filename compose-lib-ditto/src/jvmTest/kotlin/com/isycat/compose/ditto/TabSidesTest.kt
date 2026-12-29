package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bar of a window that shows two documents side by side ([TabSides]). */
@OptIn(ExperimentalTestApi::class)
class TabSidesTest {
    private val said = mutableListOf<String>()
    private val places = SidePlaces()
    private val left = TabPlaces()
    private val right = TabPlaces()

    private fun set(of: List<String>, its: TabPlaces, other: TabPlaces) = TabSet(
        of.map { DocumentTab(it, it, DittoIcons.ViewInAr) { said += "close $it" } }, of.last(), { said += "front $it" },
        onMove = { key, to -> said += "$key to $to" }, onTear = { key, at -> said += "$key off, before ${other.indexAt(at.x)} there" },
        places = its, beside = other, onCarry = { key, at -> said += "$key ${if (at == null) "down" else "up"}" },
    )

    private fun shown(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1440, height = 700) {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(1440.dp, 700.dp).testTag("room")) {
                    TitleBar(
                        AnnotatedString("ditto"), menu = { emptyList() }, tabs = set(listOf("Alpha", "Beta"), left, right), onSearch = {},
                        sides = TabSides(set(listOf("Gamma"), right, left), places),
                    )
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.xOf(tab: String) = onNodeWithText(tab).getUnclippedBoundsInRoot().left

    @Test
    fun eachSidesTabsStartWhereItsDocumentDoes() {
        places.first = Rect(272f, 40f, 900f, 700f)
        places.second = Rect(901f, 40f, 1440f, 700f)
        shown {
            val inTab = xOf("Gamma") - 901.dp
            assertEquals(272.dp + inTab, xOf("Alpha"))
            onNodeWithText("ditto").assertIsDisplayed()
            places.second = Rect(1000f, 40f, 1440f, 700f)
            waitForIdle()
            assertEquals(1000.dp + inTab, xOf("Gamma"))
            // Neither goes over the other or the bar's own things, however narrow its side.
            places.first = Rect(0f, 40f, 10f, 700f)
            places.second = Rect(11f, 40f, 1440f, 700f)
            waitForIdle()
            assertTrue(xOf("Alpha") > onNodeWithText("ditto").getUnclippedBoundsInRoot().right)
            assertTrue(xOf("Gamma") - xOf("Alpha") >= 95.dp)
        }
    }

    @Test
    fun aTabDraggedOverTheOtherSidesJoinsThem() {
        places.first = Rect(272f, 40f, 900f, 700f)
        places.second = Rect(901f, 40f, 1440f, 700f)
        shown {
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(300f, 20f))
                press()
                moveTo(Offset(600f, 20f))
                moveTo(Offset(910f, 22f))
            }
            waitForIdle()
            assertEquals(0, right.coming)
            onNodeWithTag("room").performMouseInput { moveTo(Offset(1100f, 22f)) }
            waitForIdle()
            assertEquals(1, right.coming)
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals(null, right.coming)
            assertEquals(listOf("front Alpha", "Alpha up", "Alpha down", "Alpha off, before 1 there"), said.distinct(), "it comes forward as it is pressed")
        }
    }
}
