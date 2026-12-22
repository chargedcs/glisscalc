package dev.glisscalc.calc

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

data class GraphFunction(
    val id: String,
    val expression: String,
    val colourIndex: Int,
    val visible: Boolean = true,
)

data class GraphViewport(
    val xMin: Double = -8.0,
    val xMax: Double = 8.0,
    val yMin: Double = -6.0,
    val yMax: Double = 6.0,
) {
    val xSpan: Double get() = (xMax - xMin).coerceAtLeast(1e-6)
    val ySpan: Double get() = (yMax - yMin).coerceAtLeast(1e-6)
}

data class GraphPoint(val x: Double, val y: Double, val isRoot: Boolean = false)

object GraphEngine {
    val presets: List<Pair<String, String>> = listOf(
        "sin(x)" to "Sine wave",
        "0.25*x^2 - 2" to "Parabola",
        "x^3 - 3*x" to "Cubic",
        "1/x" to "Reciprocal",
        "cos(2*x)" to "Double cosine",
        "ln(x)" to "Natural log",
    )

    fun sampleFunction(
        expression: String,
        xMin: Double,
        xMax: Double,
        ySpan: Double,
        samples: Int = 360,
        angleUnit: AngleUnit = AngleUnit.Rad,
    ): List<List<GraphPoint>> {
        if (expression.isBlank() || samples < 2 || xMax <= xMin) return emptyList()
        val segments = mutableListOf<List<GraphPoint>>()
        var current = mutableListOf<GraphPoint>()
        val step = (xMax - xMin) / (samples - 1)
        val jumpThreshold = ySpan.coerceAtLeast(1.0) * 6.0
        var prevY = Double.NaN

        for (i in 0 until samples) {
            val x = xMin + i * step
            val y = MathEngine.evaluateDouble(expression, x, angleUnit)
            if (!y.isFinite() || abs(y) > 1e6) {
                if (current.size >= 2) segments.add(current)
                current = mutableListOf()
                prevY = Double.NaN
                continue
            }
            if (prevY.isFinite() && abs(y - prevY) > jumpThreshold) {
                if (current.size >= 2) segments.add(current)
                current = mutableListOf()
            }
            current.add(GraphPoint(x, y))
            prevY = y
        }
        if (current.size >= 2) segments.add(current)
        return segments
    }

    fun findRoots(
        expression: String,
        xMin: Double,
        xMax: Double,
        angleUnit: AngleUnit = AngleUnit.Rad,
        steps: Int = 240,
    ): List<GraphPoint> {
        if (expression.isBlank() || xMax <= xMin) return emptyList()
        val roots = mutableListOf<GraphPoint>()
        val dx = (xMax - xMin) / steps
        val eps = dx * 0.6
        var prevX = xMin
        var prevY = MathEngine.evaluateDouble(expression, prevX, angleUnit)

        for (i in 1..steps) {
            val currX = xMin + i * dx
            val currY = MathEngine.evaluateDouble(expression, currX, angleUnit)
            if (prevY.isFinite() && currY.isFinite()) {
                when {
                    abs(currY) < 1e-9 -> addUniquePoint(roots, GraphPoint(cleanZero(currX), 0.0, isRoot = true), eps)
                    (prevY < 0.0 && currY > 0.0) || (prevY > 0.0 && currY < 0.0) -> {
                        var lo = prevX
                        var hi = currX
                        var fLo = prevY
                        for (iter in 0 until 24) {
                            val mid = 0.5 * (lo + hi)
                            val fMid = MathEngine.evaluateDouble(expression, mid, angleUnit)
                            if (!fMid.isFinite()) break
                            if (abs(fMid) < 1e-11) {
                                lo = mid
                                hi = mid
                                break
                            }
                            if ((fLo < 0.0 && fMid < 0.0) || (fLo > 0.0 && fMid > 0.0)) {
                                lo = mid
                                fLo = fMid
                            } else {
                                hi = mid
                            }
                        }
                        val rx = 0.5 * (lo + hi)
                        val ry = MathEngine.evaluateDouble(expression, rx, angleUnit)
                        if (ry.isFinite() && abs(ry) < 1e-2) {
                            addUniquePoint(roots, GraphPoint(cleanZero(rx), 0.0, isRoot = true), eps)
                        }
                    }
                }
            }
            prevX = currX
            prevY = currY
        }
        return roots.take(16)
    }

    fun findExtrema(
        expression: String,
        xMin: Double,
        xMax: Double,
        ySpan: Double,
        angleUnit: AngleUnit = AngleUnit.Rad,
        steps: Int = 240,
    ): List<GraphPoint> {
        if (expression.isBlank() || xMax <= xMin) return emptyList()
        val xs = DoubleArray(steps + 1)
        val ys = DoubleArray(steps + 1)
        val dx = (xMax - xMin) / steps
        for (i in 0..steps) {
            xs[i] = xMin + i * dx
            ys[i] = MathEngine.evaluateDouble(expression, xs[i], angleUnit)
        }
        val jump = ySpan.coerceAtLeast(1.0) * 4.0
        val out = mutableListOf<GraphPoint>()
        for (i in 1 until steps) {
            val y0 = ys[i - 1]
            val y1 = ys[i]
            val y2 = ys[i + 1]
            if (!y0.isFinite() || !y1.isFinite() || !y2.isFinite()) continue
            if (abs(y1 - y0) > jump || abs(y2 - y1) > jump) continue
            val isMax = y1 > y0 && y1 > y2
            val isMin = y1 < y0 && y1 < y2
            if (!isMax && !isMin) continue
            val denom = (y0 - 2.0 * y1 + y2)
            val rx = if (abs(denom) > 1e-12) {
                (xs[i] + 0.5 * dx * (y0 - y2) / denom).coerceIn(xs[i - 1], xs[i + 1])
            } else {
                xs[i]
            }
            val ry = MathEngine.evaluateDouble(expression, rx, angleUnit)
            if (ry.isFinite()) {
                addUniquePoint(out, GraphPoint(cleanZero(rx), cleanZero(ry), isRoot = false), dx * 1.2)
            }
        }
        return out.take(12)
    }

    fun niceStep(span: Double): Double {
        val raw = (span / 6.0).coerceAtLeast(1e-6)
        val mag = 10.0.pow(floor(log10(raw)))
        val norm = raw / mag
        val nice = when {
            norm < 1.5 -> 1.0
            norm < 3.5 -> 2.0
            norm < 7.5 -> 5.0
            else -> 10.0
        }
        return nice * mag
    }

    private fun cleanZero(v: Double): Double = if (abs(v) < 1e-9) 0.0 else v

    private fun addUniquePoint(list: MutableList<GraphPoint>, candidate: GraphPoint, eps: Double) {
        if (list.none { abs(it.x - candidate.x) < eps }) {
            list.add(candidate)
        }
    }
}
