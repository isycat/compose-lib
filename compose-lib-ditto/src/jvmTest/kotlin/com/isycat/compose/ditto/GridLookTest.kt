package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The grid's strengths by its one opacity, and the setting for it. */
@OptIn(ExperimentalTestApi::class)
class GridLookTest {
    @Test
    fun nothingShowsAtNoneAndEveryLineIsSolidAtAll() {
        for (of in listOf(GridLook::strong, GridLook::thin, GridLook::axis)) {
            assertEquals(0f, of(0f))
            assertEquals(1f, of(1f))
            for (at in 1..100) assertTrue(of(at / 100f) > of((at - 1) / 100f), "$at% is stronger than ${at - 1}%")
        }
    }

    @Test
    fun theDefaultIsFainterThanTheGridWasAndItsAxesStandOut() {
        val at = GridLook.OPACITY
        assertTrue(GridLook.thin(at) < 0.16f && GridLook.strong(at) < 0.32f && GridLook.axis(at) < 0.7f)
        assertTrue(GridLook.thin(at) < GridLook.strong(at) && GridLook.strong(at) < GridLook.axis(at))
    }

    @Test
    fun theSettingIsDraggedToNoneAndGoesBackToTheDefault() = runComposeUiTest {
        var opacity by mutableStateOf(GridLook.OPACITY)
        fun setting() = gridOpacitySetting(opacity, { opacity = it })
        assertNull(setting().default)
        setContent {
            DittoTheme {
                Box(Modifier.requiredSize(1000.dp, 700.dp)) {
                    SettingsPageBody(SettingsPage("View", "View", DittoIcons.Tune, listOf(SettingsSection("", listOf(setting())))))
                }
            }
        }
        onNodeWithText("Grid opacity").assertIsDisplayed()
        onNodeWithContentDescription("Grid opacity").performMouseInput {
            moveTo(center)
            press()
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(-10f, 0f)) }
            release()
        }
        waitForIdle()
        assertEquals(0f, opacity)
        assertNotNull(setting().default).let { assertEquals("20%", it) }
        setting().onDefault()
        assertEquals(GridLook.OPACITY, opacity)
    }
}
