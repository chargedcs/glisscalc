package dev.glisscalc.calc

import java.math.BigDecimal
import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEngineTest {
    private fun evalVal(expr: String, unit: AngleUnit = AngleUnit.Deg, ans: BigDecimal = BigDecimal.ZERO, autoClose: Boolean = false): BigDecimal {
        val r = MathEngine.evaluate(expr, angleUnit = unit, ans = ans, autoCloseParens = autoClose)
        assertTrue("Expected value for '$expr' but got $r", r is EvalResult.Value)
        return (r as EvalResult.Value).decimal
    }

    @Test
    fun exactDecimalArithmetic() {
        assertEquals("0.3", MathEngine.formatNumber(evalVal("0.1 + 0.2")))
        assertEquals("14", MathEngine.formatNumber(evalVal("2 + 3 × 4")))
        assertEquals("20", MathEngine.formatNumber(evalVal("(2 + 3) × 4")))
        assertEquals("512", MathEngine.formatNumber(evalVal("2^3^2")))
    }

    @Test
    fun contextualPercentages() {
        assertEquals("230", MathEngine.formatNumber(evalVal("200 + 15%")))
        assertEquals("170", MathEngine.formatNumber(evalVal("200 - 15%")))
        assertEquals("30", MathEngine.formatNumber(evalVal("200 × 15%")))
        assertEquals("0.15", MathEngine.formatNumber(evalVal("15%")))
    }

    @Test
    fun implicitMultiplicationAndConstants() {
        assertEquals("27", MathEngine.formatNumber(evalVal("3(4+5)")))
        assertEquals("6", MathEngine.formatNumber(evalVal("(2)(3)")))
        val twoPi = evalVal("2π").toDouble()
        assertEquals(2.0 * Math.PI, twoPi, 1e-10)
        assertEquals("1", MathEngine.formatNumber(evalVal("2sin(30)")))
    }

    @Test
    fun trigonometryAcrossAngleUnits() {
        assertEquals("0.5", MathEngine.formatNumber(evalVal("sin(30)", AngleUnit.Deg)))
        assertEquals("0.5", MathEngine.formatNumber(evalVal("sin(π/6)", AngleUnit.Rad)))
        assertEquals("1", MathEngine.formatNumber(evalVal("sin(100)", AngleUnit.Grad)))
        assertEquals("30", MathEngine.formatNumber(evalVal("asin(0.5)", AngleUnit.Deg)))
        assertEquals("0.5", MathEngine.formatNumber(evalVal("sin(30", AngleUnit.Deg, autoClose = true)))
    }

    @Test
    fun logsRootsFactorialsAndCombinatorics() {
        assertEquals("4", MathEngine.formatNumber(evalVal("ln(e^4)")))
        assertEquals("3", MathEngine.formatNumber(evalVal("log(1000)")))
        assertEquals("8", MathEngine.formatNumber(evalVal("log2(256)")))
        assertEquals("12", MathEngine.formatNumber(evalVal("√(144)")))
        assertEquals("3", MathEngine.formatNumber(evalVal("∛(27)")))
        assertEquals("120", MathEngine.formatNumber(evalVal("5!")))
        assertEquals("10", MathEngine.formatNumber(evalVal("5 nCr 2")))
        assertEquals("20", MathEngine.formatNumber(evalVal("5 nPr 2")))
        assertEquals("42", MathEngine.formatNumber(evalVal("Ans + 2", ans = BigDecimal(40))))
    }

    @Test
    fun fractionsAndErrors() {
        assertEquals("3/8", MathEngine.toFraction(BigDecimal("0.375")))
        assertEquals("1/3", MathEngine.toFraction(BigDecimal("0.3333333333")))
        assertEquals("11/4", MathEngine.toFraction(BigDecimal("2.75")))
        assertNull(MathEngine.toFraction(BigDecimal("5")))
        assertTrue(MathEngine.evaluate("1/0") is EvalResult.Error)
        assertTrue(MathEngine.evaluate("√(-1)") is EvalResult.Error)
        assertTrue(MathEngine.evaluate("ln(0)") is EvalResult.Error)
    }

    @Test
    fun programmerEngineBasesAndBitwise() {
        val v = ProgrammerEngine.parse("FF", NumBase.Hex, WordSize.Byte)
        assertNotNull(v)
        assertEquals("255", ProgrammerEngine.format(v!!, NumBase.Dec, WordSize.Byte, signed = false))
        assertEquals("-1", ProgrammerEngine.format(v, NumBase.Dec, WordSize.Byte, signed = true))
        assertEquals("377", ProgrammerEngine.format(v, NumBase.Oct, WordSize.Byte))
        assertEquals("1111 1111", ProgrammerEngine.format(v, NumBase.Bin, WordSize.Byte))

        val andRes = ProgrammerEngine.applyBinary(BigInteger.valueOf(0xF0), BigInteger.valueOf(0x3C), BitOp.And, WordSize.Byte)
        assertEquals("0030", ProgrammerEngine.format(andRes, NumBase.Hex, WordSize.Byte).padStart(4, '0'))
        assertEquals("0011 0000", ProgrammerEngine.format(andRes, NumBase.Bin, WordSize.Byte))

        val shlRes = ProgrammerEngine.applyBinary(BigInteger.ONE, BigInteger.valueOf(4), BitOp.Shl, WordSize.Byte)
        assertEquals("16", ProgrammerEngine.format(shlRes, NumBase.Dec, WordSize.Byte, signed = false))

        val notRes = ProgrammerEngine.bitwiseNot(BigInteger.valueOf(0x0F), WordSize.Byte)
        assertEquals("F0", ProgrammerEngine.format(notRes, NumBase.Hex, WordSize.Byte))
    }
}
