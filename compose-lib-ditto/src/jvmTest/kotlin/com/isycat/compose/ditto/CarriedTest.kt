package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CarriedTest {
    @Test
    fun theWordsStandAtTheRightUntilTheWindowEnds() = runComposeUiTest {
        var at by mutableStateOf(Offset(100f, 100f))
        var width = 0
        setContent {
            DittoTheme {
                Box(Modifier.fillMaxSize().onGloballyPositioned { width = it.size.width }) {
                    CarriedAtPointer(at, { Box(Modifier.size(200.dp, 36.dp).onGloballyPositioned { words = it.boundsInWindow() }) }) {
                        Box(Modifier.size(96.dp, 64.dp).onGloballyPositioned { stack = it.boundsInWindow() })
                    }
                }
            }
        }
        waitForIdle()
        val dp = density.density
        assertEquals(Offset(100 + 4 * dp, 100 + 42 * dp), stack.topLeft)
        assertEquals(stack.right + 22 * dp, words.left)
        assertEquals(stack.center.y, words.center.y)
        at = Offset(width - 150f * dp, 100f)
        waitForIdle()
        assertEquals(stack.left - 14 * dp, words.right)
    }

    @Test
    fun aPictureIsAsLargeAsAskedAndOtherwise96By64() = runComposeUiTest {
        setContent {
            DittoTheme {
                Column {
                    CarriedStack(1, Modifier.onGloballyPositioned { words = it.boundsInWindow() }, picture = ColorPainter(Color.Red))
                    CarriedStack(1, Modifier.onGloballyPositioned { stack = it.boundsInWindow() }, picture = ColorPainter(Color.Red), pictureSize = DpSize(66.dp, 93.dp))
                }
            }
        }
        waitForIdle()
        val dp = density.density
        assertEquals(Size(96 * dp, 64 * dp), words.size)
        assertEquals(Size(66 * dp, 93 * dp), stack.size)
    }

    private var words = Rect.Zero
    private var stack = Rect.Zero
}
