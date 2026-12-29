package com.isycat.compose.ditto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NumberStepTest {
    @Test
    fun theStepIsTheFinestRoundOneThatStandsFarEnoughApart() {
        assertEquals(10.0, numberStep(perUnit = 4f, least = 28f), 1e-9)
        assertEquals(5.0, numberStep(perUnit = 5.6f, least = 28f), 1e-9)
        assertEquals(2.0, numberStep(perUnit = 20f, least = 28f), 1e-9)
        assertEquals(1.0, numberStep(perUnit = 28f, least = 28f), 1e-9)
        assertEquals(0.05, numberStep(perUnit = 600f, least = 28f), 1e-9)
    }

    @Test
    fun atAnyZoomLinesStandAtLeastThatFarApartAndNeverMuchMore() {
        var perUnit = 0.001f
        while (perUnit < 100_000f) {
            val apart = numberStep(perUnit, 28f) * perUnit
            assertTrue(apart >= 28 * (1 - 1e-5) && apart <= 28 * 2.5 * (1 + 1e-5), "$apart px at $perUnit px to a unit")
            perUnit *= 1.07f
        }
    }
}
