package dev.glisscalc.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitAndGraphTest {
    @Test
    fun temperatureRoundTrips() {
        val temp = UnitConverter.categoryById("temperature")
        val c = temp.units.first { it.id == "c" }
        val f = temp.units.first { it.id == "f" }
        val k = temp.units.first { it.id == "k" }

        assertEquals(32.0, UnitConverter.convert(0.0, c, f), 1e-9)
        assertEquals(212.0, UnitConverter.convert(100.0, c, f), 1e-9)
        assertEquals(273.15, UnitConverter.convert(0.0, c, k), 1e-9)
        assertEquals(-40.0, UnitConverter.convert(-40.0, c, f), 1e-9)
        assertEquals(100.0, UnitConverter.convert(UnitConverter.convert(100.0, c, f), f, c), 1e-9)
    }

    @Test
    fun lengthDataAndMassConversions() {
        val length = UnitConverter.categoryById("length")
        val km = length.units.first { it.id == "km" }
        val m = length.units.first { it.id == "m" }
        val mi = length.units.first { it.id == "mi" }
        assertEquals(1000.0, UnitConverter.convert(1.0, km, m), 1e-9)
        assertEquals(1.0, UnitConverter.convert(1.609344, km, mi), 1e-9)

        val data = UnitConverter.categoryById("data")
        val kib = data.units.first { it.id == "kib" }
        val b = data.units.first { it.id == "B" }
        assertEquals(1024.0, UnitConverter.convert(1.0, kib, b), 1e-9)

        val tip = UnitConverter.calculateTipSplit(bill = 100.0, tipPercent = 20.0, people = 4)
        assertEquals(20.0, tip.tipAmount, 1e-9)
        assertEquals(120.0, tip.totalAmount, 1e-9)
        assertEquals(30.0, tip.perPersonTotal, 1e-9)
        assertEquals(5.0, tip.perPersonTip, 1e-9)
    }

    @Test
    fun graphSamplingSplitsAsymptote() {
        val segments = GraphEngine.sampleFunction(
            expression = "1/x",
            xMin = -5.0,
            xMax = 5.0,
            ySpan = 10.0,
            samples = 400,
            angleUnit = AngleUnit.Rad,
        )
        assertTrue("Expected reciprocal curve to split at x=0 into at least 2 segments, got ${segments.size}", segments.size >= 2)
    }

    @Test
    fun graphRootsAndExtrema() {
        val roots = GraphEngine.findRoots("x^2 - 4", -5.0, 5.0, AngleUnit.Rad)
        assertEquals(2, roots.size)
        assertEquals(-2.0, roots[0].x, 1e-4)
        assertEquals(2.0, roots[1].x, 1e-4)

        val extrema = GraphEngine.findExtrema("x^2 - 4", -5.0, 5.0, 20.0, AngleUnit.Rad)
        assertEquals(1, extrema.size)
        assertEquals(0.0, extrema[0].x, 1e-2)
        assertEquals(-4.0, extrema[0].y, 1e-2)
    }
}
