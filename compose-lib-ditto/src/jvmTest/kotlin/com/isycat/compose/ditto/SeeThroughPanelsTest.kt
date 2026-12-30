package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Preferences' "See-through panels": off, nothing of the view shows through a panel, and what lies on it is filled as on the window. */
@OptIn(ExperimentalTestApi::class)
class SeeThroughPanelsTest {
    private var seeThrough by mutableStateOf(true)
    private var onPanel = Color.Unspecified
    private var onDialog = Color.Unspecified

    private fun work(scheme: Scheme = Scheme.Dark, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(scheme, reduceMotion = true, seeThroughPanels = seeThrough) {
                BehindPopups {
                    Box(Modifier.size(300.dp).testTag("room").background(Color.Red)) {
                        Box(Modifier.padding(50.dp).size(200.dp).floating(Floating.Panel)) { FloatingContent { onPanel = Ditto.raised } }
                        DialogContent { onDialog = Ditto.raised }
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.ground(): Color {
        waitForIdle()
        return onNodeWithTag("room").captureToImage().toPixelMap()[150, 150]
    }

    @Test
    fun offThePanelIsSolidAndItsFillsAreThoseOfSolidGround() = work {
        val through = ground()
        assertNotEquals(DarkColors.surfaceLow, through)
        assertEquals(0x1F / 255f * 7 / 12, onPanel.alpha, 0.005f)
        seeThrough = false
        assertEquals(DarkColors.surfaceLow, ground())
        assertEquals(DarkColors.raised, onPanel)
    }

    @Test
    fun aDialogThatBlursKeepsItsFills() = work {
        ground()
        val before = onDialog
        assertEquals(0x1F / 255f * 7 / 12, before.alpha, 0.005f)
        seeThrough = false
        ground()
        assertEquals(before, onDialog)
    }

    @Test
    fun inContrastItIsSolidEitherWay() = work(Scheme.Contrast) {
        assertEquals(ContrastColors.glass, ground())
        seeThrough = false
        assertEquals(ContrastColors.glass, ground())
    }
}
