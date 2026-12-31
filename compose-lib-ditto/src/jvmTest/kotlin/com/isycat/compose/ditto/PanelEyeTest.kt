package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

/** The eye in a panel's heading, and the menu of the panel's view settings that it opens. */
@OptIn(ExperimentalTestApi::class)
class PanelEyeTest {
    private var grouped by mutableStateOf(false)
    private var folded by mutableStateOf(false)
    private var done = 0

    private val entries = { listOf(MenuItem("Group by type", checked = grouped) { grouped = !grouped }, MenuItem("Once") { done++ }) }

    private fun shown(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 400.dp)) {
                    Panel("Sheets", Modifier.width(288.dp).testTag("panel"), folded = folded, onFold = { folded = it }, actions = {
                        IconButton(DittoIcons.Add, "Add", {}, Modifier.testTag("plus"))
                        PanelEye(Modifier.testTag("eye"), entries)
                    }) { Text("Main") }
                }
            }
        }
        waitForIdle()
        test()
    }

    @Test
    fun itStandsBetweenThePlusAndTheArrow() = shown {
        val eye = onNodeWithTag("eye").getBoundsInRoot()
        assertEquals(onNodeWithTag("plus").getBoundsInRoot().right + 2.dp, eye.left)
        // The arrow's 32, the 2 between them and the 4 at the end.
        assertEquals(onNodeWithTag("panel").getBoundsInRoot().right - 38.dp, eye.right)
    }

    @Test
    fun aTickLeavesTheMenuOpenAndFoldsNothing() = shown {
        onNodeWithContentDescription("View").performClick()
        waitForIdle()
        onNodeWithContentDescription("View").assertIsSelected()
        for (on in listOf(true, false)) {
            onNodeWithText("Group by type").performClick()
            waitForIdle()
            assertEquals(on, grouped)
        }
        onNodeWithText("Once").performClick()
        waitForIdle()
        assertEquals(1, done)
        onNodeWithText("Once").assertDoesNotExist()
        onNodeWithContentDescription("View").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        assertEquals(false, folded)
    }

    @Test
    fun aFoldedPanelHasNone() = shown {
        folded = true
        waitForIdle()
        onNodeWithTag("eye").assertDoesNotExist()
    }

    /** Pressed by a real pointer, in every scheme, and left as a picture where -Pditto.pictures says. */
    @Test
    fun itsMenuDraws() {
        val into = System.getProperty("ditto.pictures")?.let(::File)
        for (scheme in Scheme.entries) {
            grouped = true
            val scene = ImageComposeScene(680, 400, Density(2f)) {
                DittoTheme(scheme, touch = false, reduceMotion = true) {
                    Box(Modifier.padding(20.dp)) {
                        Panel("Sheets", Modifier.width(288.dp), onFold = {}, actions = {
                            IconButton(DittoIcons.Add, "Add", {})
                            PanelEye { listOf(MenuItem("Group by type", checked = grouped) { grouped = !grouped }) }
                        }) { Text("Main", Modifier.padding(12.dp)) }
                    }
                }
            }
            try {
                scene.render(0)
                // The middle of the eye: 38 and half of 32 before the panel's right edge.
                val eye = Offset((20 + 288 - 54) * 2f, (20 + 18) * 2f)
                scene.sendPointerEvent(PointerEventType.Move, eye)
                scene.sendPointerEvent(PointerEventType.Press, eye)
                scene.sendPointerEvent(PointerEventType.Release, eye)
                val image = (1..12).map { scene.render(it * 100_000_000L) }.last()
                into?.apply { mkdirs() }?.resolve("PanelEye-${scheme.name}.png")?.writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
            } finally {
                scene.close()
            }
        }
    }
}
