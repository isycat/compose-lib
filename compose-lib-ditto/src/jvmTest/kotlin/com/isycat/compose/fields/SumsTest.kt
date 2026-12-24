package com.isycat.compose.fields

import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SumsTest {
    private val sums = Sums { name, _ -> mapOf("width" to 48.0)[name] }

    private fun mm(text: String) = value(text, Measure.Millimetres)

    private fun value(text: String, unit: Measure? = null): Double =
        when (val worked = sums.work(text, unit)) {
            is Worked.Value -> worked.value
            is Worked.Wrong -> error("$text: ${worked.why}")
        }

    private fun wrong(text: String, unit: Measure? = Measure.Millimetres) = assertIs<Worked.Wrong>(sums.work(text, unit), text)

    private fun assertNear(expected: Double, actual: Double) = assertEquals(expected, actual, 1e-9)

    @Test
    fun worksOutSums() {
        assertNear(24.0, value("20 + 4"))
        assertNear(14.0, value("2+3*4"))
        assertNear(20.0, value("(2+3)×4"))
        assertNear(-2.0, value("4 − 6"))
        assertNear(2.5, value("5 ÷ 2"))
        assertNear(-9.0, value("-3^2"))
        assertNear(512.0, value("2^3^2"))
        assertNear(1.5, value("1,5"))
        assertNear(0.5, value(".5"))
        assertNear(0.001, value("1e-3"))
        assertNear(2 * PI, value("2*pi"))
        assertNear(2 * PI, value("2*π"))
    }

    @Test
    fun readsEveryUnitOfItsKind() {
        assertNear(25.4, mm("1in"))
        assertNear(27.4, mm("1in + 2"))
        assertNear(10.0, mm("1 cm"))
        assertNear(180.0, value("pi rad".replace("pi ", "3.141592653589793 "), Measure.Degrees))
        assertNear(90.0, value("90°", Measure.Degrees))
        assertNear(50.0, value("50%", Measure.Percent))
        assertNear(1.5, value("1500 ms", Measure.Seconds))
        assertNear(12.0, mm("50% * 24"))
        assertNear(2.0, value("2×", Measure.Times))
        assertNear(6.0, value("2 × 3", Measure.Times))
    }

    @Test
    fun functions() {
        assertNear(4.0, value("sqrt(16)"))
        assertNear(5.0, mm("sqrt(3mm*3mm + 4mm*4mm)"))
        assertNear(5.0, mm("10 * sin(30°)"))
        assertNear(30.0, value("asin(0.5)", Measure.Degrees))
        assertNear(3.0, value("max(1, 2, 3)"))
        assertNear(1.0, value("min(1,2)"))
        assertNear(2.5, value("min(2,5; 7)"))
        assertNear(25.4, mm("max(1in, 2)"))
        assertNear(3.0, value("round(2.6)"))
        assertNear(3.0, value("abs(-3)"))
    }

    @Test
    fun namesAndWhatIsKept() {
        assertNear(24.0, mm("width / 2"))
        assertTrue(assertIs<Worked.Value>(sums.work("-24 mm", Measure.Millimetres)).plain)
        assertTrue(!assertIs<Worked.Value>(sums.work("20 + 4", Measure.Millimetres)).plain)
    }

    @Test
    fun saysWhatIsWrong() {
        assertTrue(wrong("20 +").unfinished)
        assertEquals("Something is missing after +", wrong("20 +").why)
        assertTrue(wrong("(2 + 3").unfinished)
        assertEquals("A bracket is open", wrong("(2 + 3").why)
        assertEquals("This divides by nought", wrong("4 / 0").why)
        assertEquals("° measures something else", wrong("30°").why)
        assertEquals("heigth is not known here", wrong("heigth * 2").why)
        assertTrue(!wrong("heigth * 2").unfinished)
        assertTrue(wrong("wid").unfinished)
        assertTrue(!wrong("2 3").unfinished)
        assertTrue(!wrong("2mm * 3mm").unfinished)
        assertTrue(!wrong("5mm", null).unfinished)
        assertTrue(wrong("").unfinished)
    }

    @Test
    fun writesTheFewestDigits() {
        assertEquals("24", writtenNumber(24.0))
        assertEquals("0.2", writtenNumber(0.1 + 0.1))
        assertEquals("12.4", writtenNumber(12.4000001))
        assertEquals("0", writtenNumber(-0.00001))
        assertEquals("-8", writtenNumber(-8.0))
        assertEquals("3", writtenNumber(2.6, 0))
        assertEquals("0.0625", writtenNumber(0.0625))
        assertEquals("1000000", writtenNumber(1e6))
    }
}
