package dev.glisscalc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassMenu
import dev.gliss.ui.GlassPill
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.glisscalc.calc.AngleUnit
import dev.glisscalc.calc.GraphEngine
import dev.glisscalc.calc.GraphFunction
import dev.glisscalc.calc.GraphPoint
import dev.glisscalc.calc.GraphViewport
import dev.glisscalc.calc.MathEngine
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private fun curveColour(index: Int, isDark: Boolean): Color = when (index % 4) {
    0 -> if (isDark) Color(0xFF9BF2DD) else Color(0xFF006B55)
    1 -> if (isDark) Color(0xFF63C8FF) else Color(0xFF0062A3)
    2 -> if (isDark) Color(0xFFFFB86C) else Color(0xFFB35300)
    else -> if (isDark) Color(0xFFFF7A90) else Color(0xFFB3263E)
}

@Composable
internal fun GraphTab(
    functions: List<GraphFunction>,
    onFunctionsChange: (List<GraphFunction>) -> Unit,
    angleUnit: AngleUnit,
    hapticsEnabled: Boolean,
    compact: Boolean,
    topPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isDark = colours.background.luminance() < 0.5f
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val haptic = LocalHapticFeedback.current

    var graphAngleUnit by remember { mutableStateOf(AngleUnit.Rad) }
    var viewport by remember { mutableStateOf(GraphViewport()) }
    var traceMode by remember { mutableStateOf(false) }
    var tracePoint by remember { mutableStateOf<Pair<GraphPoint, Int>?>(null) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var presetsOpen by remember { mutableStateOf(false) }

    val safeActiveIndex = activeIndex.coerceIn(0, (functions.size - 1).coerceAtLeast(0))
    val panelBg = if (isFrosted) {
        colours.surface.copy(alpha = if (isDark) 0.72f else 0.80f)
    } else {
        colours.surface.copy(alpha = if (isDark) 0.52f else 0.66f)
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
            colours.primary.copy(alpha = if (isDark) 0.22f else 0.16f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.34f),
        ),
    )

    val activeFn = functions.getOrNull(safeActiveIndex)
    val sampledCurves = remember(functions, viewport, graphAngleUnit) {
        functions.filter { it.visible && it.expression.isNotBlank() }.map { fn ->
            fn to GraphEngine.sampleFunction(
                expression = fn.expression,
                xMin = viewport.xMin,
                xMax = viewport.xMax,
                ySpan = viewport.ySpan,
                samples = 340,
                angleUnit = graphAngleUnit,
            )
        }
    }
    val keyPoints = remember(activeFn, viewport, graphAngleUnit) {
        if (activeFn == null || !activeFn.visible || activeFn.expression.isBlank()) {
            emptyList()
        } else {
            val roots = GraphEngine.findRoots(activeFn.expression, viewport.xMin, viewport.xMax, graphAngleUnit)
            val extrema = GraphEngine.findExtrema(activeFn.expression, viewport.xMin, viewport.xMax, viewport.ySpan, graphAngleUnit)
            roots + extrema
        }
    }

    fun zoom(factor: Double) {
        val cx = 0.5 * (viewport.xMin + viewport.xMax)
        val cy = 0.5 * (viewport.yMin + viewport.yMax)
        val halfX = (0.5 * viewport.xSpan * factor).coerceIn(0.25, 500.0)
        val halfY = (0.5 * viewport.ySpan * factor).coerceIn(0.25, 500.0)
        viewport = GraphViewport(cx - halfX, cx + halfX, cy - halfY, cy + halfY)
    }

    fun fmtCoord(v: Double): String {
        val clean = if (abs(v) < 1e-6) 0.0 else v
        return String.format(Locale.CANADA, "%.2f", clean).trimEnd('0').trimEnd('.')
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topPadding, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "graph-header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Graph",
                    style = type.displaySmall,
                    color = colours.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Box(
                    Modifier.clip(GlassPill)
                        .background(panelBg)
                        .border(0.8.dp, rimBrush, GlassPill)
                        .clickable(role = Role.Button) {
                            graphAngleUnit = if (graphAngleUnit == AngleUnit.Rad) AngleUnit.Deg else AngleUnit.Rad
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(graphAngleUnit.shortLabel, style = type.labelMedium, color = colours.primary)
                }
            }
        }

        item(key = "graph-canvas") {
            val canvasHeight = if (compact) 232.dp else 312.dp
            val gridColour = colours.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.50f)
            val axisColour = colours.onSurface.copy(alpha = if (isDark) 0.62f else 0.58f)
            val tickTextColour = if (isDark) 0xFFA5B8CB.toInt() else 0xFF4C6379.toInt()
            val surfaceBg = if (isDark) Color(0xFF0A1B2C).copy(alpha = 0.86f) else Color(0xFFF7FBFE).copy(alpha = 0.90f)

            Box(
                Modifier.fillMaxWidth()
                    .height(canvasHeight)
                    .clip(RoundedCornerShape(28.dp))
                    .background(surfaceBg)
                    .border(1.1.dp, rimBrush, RoundedCornerShape(28.dp))
                    .pointerInput(traceMode, activeFn, viewport, graphAngleUnit) {
                        detectTapGestures { offset ->
                            val targetFn = activeFn ?: return@detectTapGestures
                            val x = viewport.xMin + (offset.x / size.width.coerceAtLeast(1)) * viewport.xSpan
                            val y = MathEngine.evaluateDouble(targetFn.expression, x, graphAngleUnit)
                            if (y.isFinite()) {
                                tracePoint = GraphPoint(x, y) to targetFn.colourIndex
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    .pointerInput(traceMode, activeFn, graphAngleUnit) {
                        detectTransformGestures { _, pan, zoomDelta, _ ->
                            if (!traceMode) {
                                val safeW = size.width.coerceAtLeast(1).toDouble()
                                val safeH = size.height.coerceAtLeast(1).toDouble()
                                val dx = -pan.x / safeW * viewport.xSpan
                                val dy = pan.y / safeH * viewport.ySpan
                                val scale = 1.0 / zoomDelta.coerceIn(0.6f, 1.6f)
                                val cx = 0.5 * (viewport.xMin + viewport.xMax) + dx
                                val cy = 0.5 * (viewport.yMin + viewport.yMax) + dy
                                val halfX = (0.5 * viewport.xSpan * scale).coerceIn(0.25, 500.0)
                                val halfY = (0.5 * viewport.ySpan * scale).coerceIn(0.25, 500.0)
                                viewport = GraphViewport(cx - halfX, cx + halfX, cy - halfY, cy + halfY)
                            } else {
                                val targetFn = activeFn ?: return@detectTransformGestures
                                val currX = tracePoint?.first?.x ?: 0.5 * (viewport.xMin + viewport.xMax)
                                val nextX = (currX + pan.x / size.width.coerceAtLeast(1) * viewport.xSpan)
                                    .coerceIn(viewport.xMin, viewport.xMax)
                                val nextY = MathEngine.evaluateDouble(targetFn.expression, nextX, graphAngleUnit)
                                if (nextY.isFinite()) {
                                    tracePoint = GraphPoint(nextX, nextY) to targetFn.colourIndex
                                }
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    fun toPxX(x: Double): Float = ((x - viewport.xMin) / viewport.xSpan * w).toFloat()
                    fun toPxY(y: Double): Float = ((viewport.yMax - y) / viewport.ySpan * h).toFloat()

                    val xStep = GraphEngine.niceStep(viewport.xSpan)
                    val yStep = GraphEngine.niceStep(viewport.ySpan)
                    val textPaint = android.graphics.Paint().apply {
                        color = tickTextColour
                        textSize = 10.sp.toPx()
                        isAntiAlias = true
                    }

                    // Vertical gridlines
                    var gx = kotlin.math.ceil(viewport.xMin / xStep) * xStep
                    while (gx <= viewport.xMax) {
                        val px = toPxX(gx)
                        drawLine(gridColour, Offset(px, 0f), Offset(px, h), strokeWidth = 1f)
                        if (abs(gx) > xStep * 0.1 && px in 22f..(w - 42f)) {
                            val labelY = toPxY(0.0).coerceIn(28f, h - 18f)
                            drawContext.canvas.nativeCanvas.drawText(fmtCoord(gx), px + 6f, labelY - 8f, textPaint)
                        }
                        gx += xStep
                    }

                    // Horizontal gridlines
                    var gy = kotlin.math.ceil(viewport.yMin / yStep) * yStep
                    while (gy <= viewport.yMax) {
                        val py = toPxY(gy)
                        drawLine(gridColour, Offset(0f, py), Offset(w, py), strokeWidth = 1f)
                        if (abs(gy) > yStep * 0.1 && py in 26f..(h - 22f)) {
                            val labelX = toPxX(0.0).coerceIn(16f, w - 48f)
                            drawContext.canvas.nativeCanvas.drawText(fmtCoord(gy), labelX + 8f, py - 6f, textPaint)
                        }
                        gy += yStep
                    }

                    // Main axes
                    if (viewport.yMin <= 0.0 && viewport.yMax >= 0.0) {
                        val y0 = toPxY(0.0)
                        drawLine(axisColour, Offset(0f, y0), Offset(w, y0), strokeWidth = 2.2f)
                    }
                    if (viewport.xMin <= 0.0 && viewport.xMax >= 0.0) {
                        val x0 = toPxX(0.0)
                        drawLine(axisColour, Offset(x0, 0f), Offset(x0, h), strokeWidth = 2.2f)
                    }

                    // Function curves with subtle outer halo
                    for ((fn, segments) in sampledCurves) {
                        val c = curveColour(fn.colourIndex, isDark)
                        for (seg in segments) {
                            val path = Path()
                            var started = false
                            for (pt in seg) {
                                val px = toPxX(pt.x)
                                val py = toPxY(pt.y).coerceIn(-h, h * 2f)
                                if (!started) {
                                    path.moveTo(px, py)
                                    started = true
                                } else {
                                    path.lineTo(px, py)
                                }
                            }
                            drawPath(path, c.copy(alpha = 0.22f), style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawPath(path, c, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }

                    // Roots & extrema markers for active function
                    if (activeFn != null) {
                        val c = curveColour(activeFn.colourIndex, isDark)
                        for (pt in keyPoints) {
                            if (pt.y !in viewport.yMin..viewport.yMax) continue
                            val px = toPxX(pt.x)
                            val py = toPxY(pt.y)
                            drawCircle(if (pt.isRoot) colours.onBackground else c, radius = 5.5f, center = Offset(px, py))
                            drawCircle(if (pt.isRoot) c else colours.background, radius = 3.2f, center = Offset(px, py))
                        }
                    }

                    // Active trace reticle
                    val tp = tracePoint
                    if (tp != null) {
                        val (pt, cIdx) = tp
                        val px = toPxX(pt.x)
                        val py = toPxY(pt.y)
                        val c = curveColour(cIdx, isDark)
                        if (px in 0f..w && py in 0f..h) {
                            drawLine(c.copy(alpha = 0.4f), Offset(px, 0f), Offset(px, h), strokeWidth = 1.5f)
                            drawCircle(c.copy(alpha = 0.30f), radius = 14f, center = Offset(px, py))
                            drawCircle(c, radius = 6.5f, center = Offset(px, py))
                            drawCircle(colours.background, radius = 2.8f, center = Offset(px, py))
                        }
                    }
                }

                // Coordinate pill readout
                val tp = tracePoint
                if (tp != null) {
                    val c = curveColour(tp.second, isDark)
                    Box(
                        Modifier.align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(GlassPill)
                            .background(colours.background.copy(alpha = 0.84f))
                            .border(0.9.dp, c.copy(alpha = 0.65f), GlassPill)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "(${fmtCoord(tp.first.x)}, ${fmtCoord(tp.first.y)})",
                            style = type.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colours.onBackground,
                        )
                    }
                }
            }
        }

        // Control pills
        item(key = "graph-controls") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GraphControlPill("Zoom +", panelBg, rimBrush) { zoom(0.72) }
                GraphControlPill("Zoom −", panelBg, rimBrush) { zoom(1.38) }
                GraphControlPill("Reset", panelBg, rimBrush) {
                    viewport = GraphViewport()
                    tracePoint = null
                }
                GraphControlPill(
                    label = if (traceMode) "Trace: On" else "Trace",
                    bg = if (traceMode) colours.primary.copy(alpha = 0.24f) else panelBg,
                    rim = if (traceMode) Brush.linearGradient(listOf(colours.primary, colours.primary)) else rimBrush,
                    textColour = if (traceMode) colours.primary else colours.onSurface,
                ) {
                    traceMode = !traceMode
                }
                Box {
                    GraphControlPill("Presets ▾", panelBg, rimBrush) { presetsOpen = true }
                    GlassMenu(expanded = presetsOpen, dismiss = { presetsOpen = false }) {
                        GraphEngine.presets.forEach { (expr, label) ->
                            DropdownMenuItem(
                                text = { Text("$label  ($expr)", style = type.bodyMedium) },
                                onClick = {
                                    presetsOpen = false
                                    if (functions.isNotEmpty()) {
                                        onFunctionsChange(
                                            functions.mapIndexed { idx, fn ->
                                                if (idx == safeActiveIndex) fn.copy(expression = expr, visible = true) else fn
                                            },
                                        )
                                    } else {
                                        onFunctionsChange(listOf(GraphFunction(UUID.randomUUID().toString(), expr, 0, true)))
                                    }
                                    tracePoint = null
                                },
                            )
                        }
                    }
                }
            }
        }

        // Quick expression tokens for the selected function
        if (activeFn != null) {
            item(key = "graph-tokens") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("x", "^2", "^", "sin(", "cos(", "tan(", "ln(", "√(", "π", "(", ")").forEach { tok ->
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(colours.onSurface.copy(alpha = 0.08f))
                                .clickable {
                                    onFunctionsChange(
                                        functions.mapIndexed { idx, fn ->
                                            if (idx == safeActiveIndex) fn.copy(expression = fn.expression + tok) else fn
                                        },
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(tok, style = type.labelMedium.copy(fontSize = 13.sp), color = colours.primary)
                        }
                    }
                }
            }
        }

        // Function list
        item(key = "graph-functions") {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                functions.forEachIndexed { idx, fn ->
                    val c = curveColour(fn.colourIndex, isDark)
                    val selected = idx == safeActiveIndex
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(panelBg)
                            .border(
                                width = if (selected) 1.2.dp else 0.8.dp,
                                color = if (selected) c.copy(alpha = 0.80f) else colours.outlineVariant.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(20.dp),
                            )
                            .clickable { activeIndex = idx }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Visibility swatch dot
                        Box(
                            Modifier.size(22.dp)
                                .clip(CircleShape)
                                .background(if (fn.visible) c else Color.Transparent)
                                .border(2.dp, c, CircleShape)
                                .clickable(role = Role.Checkbox) {
                                    onFunctionsChange(
                                        functions.mapIndexed { i, item ->
                                            if (i == idx) item.copy(visible = !item.visible) else item
                                        },
                                    )
                                },
                        )
                        Text(
                            "y${idx + 1} =",
                            style = type.labelMedium.copy(fontSize = 13.sp),
                            color = c,
                        )
                        BasicTextField(
                            value = fn.expression,
                            onValueChange = { next ->
                                activeIndex = idx
                                onFunctionsChange(
                                    functions.mapIndexed { i, item ->
                                        if (i == idx) item.copy(expression = next) else item
                                    },
                                )
                            },
                            singleLine = true,
                            cursorBrush = SolidColor(c),
                            textStyle = type.bodyLarge.copy(
                                color = colours.onBackground,
                                fontWeight = FontWeight(520),
                            ),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box {
                                    if (fn.expression.isEmpty()) {
                                        Text("e.g. sin(x)", style = type.bodyMedium, color = colours.onSurfaceVariant.copy(alpha = 0.55f))
                                    }
                                    inner()
                                }
                            },
                        )
                        if (functions.size > 1) {
                            Box(
                                Modifier.size(30.dp)
                                    .clip(CircleShape)
                                    .background(colours.onSurface.copy(alpha = 0.08f))
                                    .clickable(role = Role.Button) {
                                        onFunctionsChange(functions.filterIndexed { i, _ -> i != idx })
                                        if (activeIndex >= functions.lastIndex) activeIndex = (functions.size - 2).coerceAtLeast(0)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Glyph(Symbol.Close, "Remove function", colours.onSurfaceVariant, size = 14.dp)
                            }
                        }
                    }
                }

                if (functions.size < 4) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colours.onSurface.copy(alpha = 0.06f))
                            .border(0.8.dp, colours.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button) {
                                val nextIdx = functions.size
                                val nextId = UUID.randomUUID().toString()
                                val defaultExpr = when (nextIdx) {
                                    1 -> "0.25*x^2 - 2"
                                    2 -> "cos(x)"
                                    else -> "0.5*x"
                                }
                                onFunctionsChange(functions + GraphFunction(nextId, defaultExpr, nextIdx, true))
                                activeIndex = nextIdx
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Glyph(Symbol.Plus, null, colours.primary, size = 16.dp)
                        Text("Add function", style = type.labelMedium.copy(fontSize = 13.sp), color = colours.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphControlPill(
    label: String,
    bg: Color,
    rim: Brush,
    textColour: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Box(
        Modifier.clip(GlassPill)
            .background(bg)
            .border(0.8.dp, rim, GlassPill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = textColour, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
