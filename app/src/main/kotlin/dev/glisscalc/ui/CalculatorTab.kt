package dev.glisscalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSegmentedTabs
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.glisscalc.calc.AngleUnit
import dev.glisscalc.calc.BitOp
import dev.glisscalc.calc.CalcHistoryEntry
import dev.glisscalc.calc.EvalResult
import dev.glisscalc.calc.MathEngine
import dev.glisscalc.calc.NumBase
import dev.glisscalc.calc.ProgrammerEngine
import dev.glisscalc.calc.WordSize
import java.math.BigDecimal
import java.math.BigInteger

private enum class CalcMode { Scientific, Programmer }

@Composable
internal fun CalculatorTab(
    backdropInput: HazeInput,
    expression: String,
    onExpressionChange: (String) -> Unit,
    angleUnit: AngleUnit,
    onCycleAngleUnit: () -> Unit,
    precision: Int,
    groupingEnabled: Boolean,
    hapticsEnabled: Boolean,
    memoryValue: BigDecimal,
    onMemoryValueChange: (BigDecimal) -> Unit,
    lastAnswer: BigDecimal,
    onLastAnswerChange: (BigDecimal) -> Unit,
    history: List<CalcHistoryEntry>,
    onRecordHistory: (String, String) -> Unit,
    onOpenHistory: () -> Unit,
    compact: Boolean,
    topPadding: Dp,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isDark = colours.background.luminance() < 0.5f
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var mode by remember { mutableStateOf(CalcMode.Scientific) }
    var sciOpen by remember { mutableStateOf(false) }
    var secondPage by remember { mutableStateOf(false) }
    var showFraction by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var justEvaluated by remember { mutableStateOf(false) }
    var copiedPulse by remember { mutableStateOf(false) }

    // Programmer state
    var progBase by remember { mutableStateOf(NumBase.Hex) }
    var progWordSize by remember { mutableStateOf(WordSize.DWord) }
    var progSigned by remember { mutableStateOf(true) }
    var progCurrent by remember { mutableStateOf(BigInteger.ZERO) }
    var progPending by remember { mutableStateOf<BigInteger?>(null) }
    var progOp by remember { mutableStateOf<BitOp?>(null) }
    var progFreshEntry by remember { mutableStateOf(true) }

    fun clickHaptic() {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun copyText(text: String, label: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        clickHaptic()
        copiedPulse = true
    }

    val liveEval = remember(expression, angleUnit, lastAnswer) {
        if (expression.isBlank()) null
        else MathEngine.evaluate(expression, angleUnit = angleUnit, ans = lastAnswer, autoCloseParens = true)
    }
    val liveDecimal = (liveEval as? EvalResult.Value)?.decimal
    val liveFraction = remember(liveDecimal) {
        liveDecimal?.let { MathEngine.toFraction(it) }
    }
    val liveFormatted = remember(liveDecimal, liveFraction, showFraction, precision, groupingEnabled) {
        when {
            liveDecimal == null -> ""
            showFraction && liveFraction != null -> liveFraction
            else -> MathEngine.formatNumber(liveDecimal, precision = precision, grouping = groupingEnabled)
        }
    }

    fun appendToken(token: String, replaceOnFresh: Boolean = false) {
        clickHaptic()
        errorMessage = null
        copiedPulse = false
        val base = if (justEvaluated && replaceOnFresh) "" else expression
        justEvaluated = false
        onExpressionChange(base + token)
    }

    fun appendOperator(op: String) {
        clickHaptic()
        errorMessage = null
        copiedPulse = false
        justEvaluated = false
        if (expression.isEmpty()) {
            if (op == "−") onExpressionChange("−")
            return
        }
        val last = expression.last()
        val updated = if (last in charArrayOf('+', '−', '×', '÷') && op != "−") {
            expression.dropLast(1) + op
        } else {
            expression + op
        }
        onExpressionChange(updated)
    }

    fun smartParen() {
        clickHaptic()
        errorMessage = null
        justEvaluated = false
        val open = expression.count { it == '(' }
        val close = expression.count { it == ')' }
        val last = expression.lastOrNull()
        val shouldClose = open > close && last != null && (last.isDigit() || last == ')' || last == 'π' || last == 'e' || last == 'φ' || last == '%' || last == '!')
        onExpressionChange(expression + if (shouldClose) ")" else "(")
    }

    fun evaluateCommit() {
        if (expression.isBlank()) return
        clickHaptic()
        when (val result = MathEngine.evaluate(expression, angleUnit = angleUnit, ans = lastAnswer, autoCloseParens = true)) {
            is EvalResult.Value -> {
                val formatted = MathEngine.formatNumber(result.decimal, precision = precision, grouping = groupingEnabled)
                onLastAnswerChange(result.decimal)
                onRecordHistory(expression, formatted)
                onExpressionChange(result.decimal.round(java.math.MathContext(if (precision <= 0) 12 else precision, java.math.RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString())
                errorMessage = null
                justEvaluated = true
                showFraction = false
            }
            is EvalResult.Error -> {
                errorMessage = result.message
                justEvaluated = false
            }
        }
    }

    fun backspace() {
        clickHaptic()
        errorMessage = null
        justEvaluated = false
        if (expression.isEmpty()) return
        val fnSuffix = listOf("asin(", "acos(", "atan(", "sinh(", "cosh(", "tanh(", "log2(", "cbrt(", "sin(", "cos(", "tan(", "log(", "Ans", "ln(", "√(")
            .firstOrNull { expression.endsWith(it) }
        onExpressionChange(if (fnSuffix != null) expression.dropLast(fnSuffix.length) else expression.dropLast(1))
    }

    fun clearAll() {
        clickHaptic()
        errorMessage = null
        justEvaluated = false
        showFraction = false
        copiedPulse = false
        onExpressionChange("")
    }

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(
                start = if (compact) 12.dp else 18.dp,
                end = if (compact) 12.dp else 18.dp,
                top = topPadding,
                bottom = if (compact) 84.dp else 94.dp,
            ),
    ) {
        // Top segmented bar + History pill
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassSegmentedTabs(
                input = backdropInput,
                labels = listOf("Scientific", "Programmer"),
                selectedIndex = if (mode == CalcMode.Scientific) 0 else 1,
                onSelect = { idx ->
                    clickHaptic()
                    mode = if (idx == 0) CalcMode.Scientific else CalcMode.Programmer
                },
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .height(44.dp)
                    .clip(GlassPill)
                    .background(colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.46f))
                    .border(
                        0.9.dp,
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.24f else 0.70f),
                                colours.outlineVariant.copy(alpha = 0.40f),
                            ),
                        ),
                        GlassPill,
                    )
                    .clickable(role = Role.Button, onClick = { clickHaptic(); onOpenHistory() })
                    .padding(horizontal = 13.dp)
                    .semantics { contentDescription = "History" },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Glyph(Symbol.Recents, null, colours.onBackground, size = 18.dp)
                    if (history.isNotEmpty()) {
                        Text(
                            history.size.toString(),
                            style = type.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colours.primary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "Calculator mode",
            modifier = Modifier.weight(1f),
        ) { currentMode ->
            if (currentMode == CalcMode.Scientific) {
                Column(Modifier.fillMaxSize()) {
                    // Display Glass Card
                    val panelBg = if (isFrosted) {
                        colours.surface.copy(alpha = if (isDark) 0.74f else 0.82f)
                    } else {
                        colours.surface.copy(alpha = if (isDark) 0.48f else 0.62f)
                    }
                    val rimBrush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.26f else 0.78f),
                            colours.primary.copy(alpha = if (isDark) 0.24f else 0.18f),
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.36f),
                        ),
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(28.dp))
                            .background(panelBg)
                            .border(1.dp, rimBrush, RoundedCornerShape(28.dp))
                            .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Top micro-pills row
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CalcBadgePill(angleUnit.shortLabel, highlighted = true) {
                                clickHaptic()
                                onCycleAngleUnit()
                            }
                            CalcBadgePill(if (sciOpen) "Sci ▴" else "Sci ▾", highlighted = sciOpen) {
                                clickHaptic()
                                sciOpen = !sciOpen
                            }
                            if (liveFraction != null) {
                                CalcBadgePill(if (showFraction) "DEC" else "FRAC", highlighted = showFraction) {
                                    clickHaptic()
                                    showFraction = !showFraction
                                }
                            }
                            if (memoryValue.compareTo(BigDecimal.ZERO) != 0) {
                                CalcBadgePill("M", highlighted = true) {
                                    appendToken(memoryValue.stripTrailingZeros().toPlainString(), replaceOnFresh = true)
                                }
                            }
                            if (expression.isNotEmpty() || liveFormatted.isNotEmpty()) {
                                CalcBadgePill(if (copiedPulse) "Copied" else "Copy", highlighted = false) {
                                    copyText(liveFormatted.ifEmpty { expression }, "Result")
                                }
                            }
                        }

                        // Expression + live preview + Backspace button
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val exprScroll = rememberScrollState(Int.MAX_VALUE)
                                Box(
                                    Modifier.weight(1f).horizontalScroll(exprScroll),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    val exprFontSize = when {
                                        compact && expression.length > 14 -> 22.sp
                                        compact -> 28.sp
                                        expression.length > 18 -> 26.sp
                                        expression.length > 12 -> 33.sp
                                        else -> 42.sp
                                    }
                                    Text(
                                        text = if (expression.isEmpty()) AnnotatedString("0") else highlightOperators(expression, colours.primary),
                                        style = type.displaySmall.copy(
                                            fontSize = exprFontSize,
                                            lineHeight = exprFontSize * 1.12f,
                                            fontWeight = FontWeight(480),
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = if (expression.isEmpty()) colours.onSurfaceVariant.copy(alpha = 0.45f) else colours.onBackground,
                                        maxLines = 1,
                                        textAlign = TextAlign.End,
                                    )
                                }
                                Box(
                                    Modifier
                                        .size(if (compact) 36.dp else 40.dp)
                                        .clip(CircleShape)
                                        .background(colours.onSurface.copy(alpha = 0.08f))
                                        .combinedClickable(
                                            onClick = { backspace() },
                                            onLongClick = { clearAll() },
                                        )
                                        .semantics { contentDescription = "Backspace" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Glyph(Symbol.Backspace, null, colours.onSurface.copy(alpha = 0.78f), size = 19.dp)
                                }
                            }
                            Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
                            val previewText = errorMessage ?: if (expression.isNotBlank() && !justEvaluated) liveFormatted else if (showFraction && liveFraction != null) liveFraction else ""
                            Text(
                                text = previewText,
                                style = type.headlineSmall.copy(
                                    fontSize = if (compact) 18.sp else 23.sp,
                                    fontWeight = FontWeight(460),
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (errorMessage != null) colours.error else colours.primary.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Collapsible Scientific Drawer
                    AnimatedVisibility(
                        visible = sciOpen,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val row1 = if (!secondPage) {
                                listOf(
                                    "2nd" to { secondPage = !secondPage; clickHaptic() },
                                    "sin" to { appendToken("sin(") },
                                    "cos" to { appendToken("cos(") },
                                    "tan" to { appendToken("tan(") },
                                    "ln" to { appendToken("ln(") },
                                    "log" to { appendToken("log(") },
                                )
                            } else {
                                listOf(
                                    "2nd" to { secondPage = !secondPage; clickHaptic() },
                                    "asin" to { appendToken("asin(") },
                                    "acos" to { appendToken("acos(") },
                                    "atan" to { appendToken("atan(") },
                                    "eˣ" to { appendToken("exp(") },
                                    "10ˣ" to { appendToken("10^") },
                                )
                            }
                            val row2 = if (!secondPage) {
                                listOf(
                                    "√" to { appendToken("√(") },
                                    "x²" to { appendToken("²") },
                                    "xʸ" to { appendToken("^") },
                                    "π" to { appendToken("π", replaceOnFresh = true) },
                                    "e" to { appendToken("e", replaceOnFresh = true) },
                                    "n!" to { appendToken("!") },
                                )
                            } else {
                                listOf(
                                    "∛" to { appendToken("∛(") },
                                    "x³" to { appendToken("³") },
                                    "Ans" to { appendToken("Ans", replaceOnFresh = true) },
                                    "MC" to { clickHaptic(); onMemoryValueChange(BigDecimal.ZERO) },
                                    "MR" to { appendToken(memoryValue.stripTrailingZeros().toPlainString(), replaceOnFresh = true) },
                                    "M+" to {
                                        clickHaptic()
                                        val addVal = liveDecimal ?: lastAnswer
                                        onMemoryValueChange(memoryValue.add(addVal))
                                    },
                                )
                            }
                            SciChipRow(row1, secondActive = secondPage)
                            SciChipRow(row2, secondActive = false)
                        }
                    }

                    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

                    // 4x5 Luminous Glass Keypad (zero per-key Haze passes)
                    val gap = if (compact) 7.dp else 10.dp
                    val keyHeight = when {
                        compact && sciOpen -> 44.dp
                        compact -> 50.dp
                        sciOpen -> 54.dp
                        else -> 64.dp
                    }
                    val keypadRows = listOf(
                        listOf(
                            CalcKeySpec(if (expression.isEmpty()) "AC" else "C", KeyTone.Utility) { clearAll() },
                            CalcKeySpec("( )", KeyTone.Utility) { smartParen() },
                            CalcKeySpec("%", KeyTone.Utility) { appendToken("%") },
                            CalcKeySpec("÷", KeyTone.Operator) { appendOperator("÷") },
                        ),
                        listOf(
                            CalcKeySpec("7", KeyTone.Digit) { appendToken("7", replaceOnFresh = true) },
                            CalcKeySpec("8", KeyTone.Digit) { appendToken("8", replaceOnFresh = true) },
                            CalcKeySpec("9", KeyTone.Digit) { appendToken("9", replaceOnFresh = true) },
                            CalcKeySpec("×", KeyTone.Operator) { appendOperator("×") },
                        ),
                        listOf(
                            CalcKeySpec("4", KeyTone.Digit) { appendToken("4", replaceOnFresh = true) },
                            CalcKeySpec("5", KeyTone.Digit) { appendToken("5", replaceOnFresh = true) },
                            CalcKeySpec("6", KeyTone.Digit) { appendToken("6", replaceOnFresh = true) },
                            CalcKeySpec("−", KeyTone.Operator) { appendOperator("−") },
                        ),
                        listOf(
                            CalcKeySpec("1", KeyTone.Digit) { appendToken("1", replaceOnFresh = true) },
                            CalcKeySpec("2", KeyTone.Digit) { appendToken("2", replaceOnFresh = true) },
                            CalcKeySpec("3", KeyTone.Digit) { appendToken("3", replaceOnFresh = true) },
                            CalcKeySpec("+", KeyTone.Operator) { appendOperator("+") },
                        ),
                        listOf(
                            CalcKeySpec("±", KeyTone.Utility) {
                                clickHaptic()
                                errorMessage = null
                                justEvaluated = false
                                val toggled = when {
                                    expression.isEmpty() -> "−"
                                    expression.startsWith("−") -> expression.substring(1)
                                    else -> "−$expression"
                                }
                                onExpressionChange(toggled)
                            },
                            CalcKeySpec("0", KeyTone.Digit) { appendToken("0", replaceOnFresh = true) },
                            CalcKeySpec(".", KeyTone.Digit) { appendToken(".", replaceOnFresh = true) },
                            CalcKeySpec("=", KeyTone.Primary) { evaluateCommit() },
                        ),
                    )
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        keypadRows.forEach { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                row.forEach { spec ->
                                    GlassCalcButton(
                                        label = spec.label,
                                        tone = spec.tone,
                                        isDark = isDark,
                                        isFrosted = isFrosted,
                                        compact = compact,
                                        modifier = Modifier.weight(1f).height(keyHeight),
                                        onClick = spec.onClick,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // PROGRAMMER MODE
                val panelBg = if (isFrosted) {
                    colours.surface.copy(alpha = if (isDark) 0.74f else 0.82f)
                } else {
                    colours.surface.copy(alpha = if (isDark) 0.50f else 0.64f)
                }
                val rimBrush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
                        colours.primary.copy(alpha = 0.20f),
                    ),
                )

                fun applyProgOp(nextOp: BitOp) {
                    clickHaptic()
                    val pending = progPending
                    val existing = progOp
                    val acc = if (pending != null && existing != null && !progFreshEntry) {
                        ProgrammerEngine.applyBinary(pending, progCurrent, existing, progWordSize, progSigned)
                    } else {
                        progCurrent
                    }
                    progCurrent = acc
                    progPending = acc
                    progOp = nextOp
                    progFreshEntry = true
                }

                fun commitProgEquals() {
                    clickHaptic()
                    val pending = progPending
                    val existing = progOp
                    if (pending != null && existing != null) {
                        progCurrent = ProgrammerEngine.applyBinary(pending, progCurrent, existing, progWordSize, progSigned)
                        progPending = null
                        progOp = null
                        progFreshEntry = true
                    }
                }

                fun appendHexDigit(d: Char) {
                    val v = d.digitToInt(16)
                    if (v >= progBase.radix) return
                    clickHaptic()
                    val baseVal = if (progFreshEntry) BigInteger.ZERO else progCurrent
                    progFreshEntry = false
                    progCurrent = ProgrammerEngine.mask(
                        baseVal.multiply(BigInteger.valueOf(progBase.radix.toLong())).add(BigInteger.valueOf(v.toLong())),
                        progWordSize,
                    )
                }

                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 4 Radix Cards
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(panelBg)
                            .border(1.dp, rimBrush, RoundedCornerShape(22.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NumBase.entries.forEach { base ->
                            val selected = base == progBase
                            val formatted = ProgrammerEngine.format(progCurrent, base, progWordSize, progSigned)
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colours.primary.copy(alpha = if (isDark) 0.20f else 0.14f) else Color.Transparent)
                                    .clickable {
                                        clickHaptic()
                                        progBase = base
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    base.label,
                                    style = type.labelMedium,
                                    color = if (selected) colours.primary else colours.onSurfaceVariant,
                                    modifier = Modifier.widthIn(min = 34.dp),
                                )
                                Text(
                                    formatted,
                                    style = type.bodyLarge.copy(
                                        fontSize = if (base == NumBase.Bin) 13.sp else 16.sp,
                                        fontWeight = FontWeight(if (selected) 640 else 460),
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (selected) colours.onBackground else colours.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Word width + Signed + Bitwise ops row
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CalcBadgePill(progWordSize.label, highlighted = true) {
                            clickHaptic()
                            val entries = WordSize.entries
                            progWordSize = entries[(entries.indexOf(progWordSize) + 1) % entries.size]
                            progCurrent = ProgrammerEngine.mask(progCurrent, progWordSize)
                        }
                        CalcBadgePill(if (progSigned) "Signed" else "Unsigned", highlighted = !progSigned) {
                            clickHaptic()
                            progSigned = !progSigned
                        }
                        listOf(
                            "AND" to { applyProgOp(BitOp.And) },
                            "OR" to { applyProgOp(BitOp.Or) },
                            "XOR" to { applyProgOp(BitOp.Xor) },
                            "NOT" to { clickHaptic(); progCurrent = ProgrammerEngine.bitwiseNot(progCurrent, progWordSize) },
                            "<<" to { applyProgOp(BitOp.Shl) },
                            ">>" to { applyProgOp(BitOp.Shr) },
                        ).forEach { (label, action) ->
                            CalcBadgePill(label, highlighted = progOp?.symbol == label) { action() }
                        }
                    }

                    // Programmer hex keypad
                    val gap = if (compact) 6.dp else 8.dp
                    val kh = if (compact) 42.dp else 50.dp
                    val progRows = listOf(
                        listOf("A", "B", "C", "AC"),
                        listOf("D", "E", "F", "⌫"),
                        listOf("7", "8", "9", "÷"),
                        listOf("4", "5", "6", "×"),
                        listOf("1", "2", "3", "−"),
                        listOf("±", "0", "+", "="),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        progRows.forEach { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                row.forEach { key ->
                                    val isHex = key.length == 1 && key[0] in 'A'..'F'
                                    val isDigit = key.length == 1 && key[0].isDigit()
                                    val enabled = when {
                                        isHex -> key[0].digitToInt(16) < progBase.radix
                                        isDigit -> key[0].digitToInt(16) < progBase.radix
                                        else -> true
                                    }
                                    val tone = when (key) {
                                        "=" -> KeyTone.Primary
                                        "+", "−", "×", "÷" -> KeyTone.Operator
                                        "AC", "⌫", "±" -> KeyTone.Utility
                                        else -> KeyTone.Digit
                                    }
                                    GlassCalcButton(
                                        label = key,
                                        tone = tone,
                                        isDark = isDark,
                                        isFrosted = isFrosted,
                                        compact = true,
                                        enabled = enabled,
                                        modifier = Modifier.weight(1f).height(kh),
                                        onClick = {
                                            when (key) {
                                                "AC" -> {
                                                    clickHaptic()
                                                    progCurrent = BigInteger.ZERO
                                                    progPending = null
                                                    progOp = null
                                                    progFreshEntry = true
                                                }
                                                "⌫" -> {
                                                    clickHaptic()
                                                    progCurrent = progCurrent.divide(BigInteger.valueOf(progBase.radix.toLong()))
                                                }
                                                "±" -> {
                                                    clickHaptic()
                                                    progCurrent = ProgrammerEngine.negate(progCurrent, progWordSize)
                                                }
                                                "+" -> applyProgOp(BitOp.Add)
                                                "−" -> applyProgOp(BitOp.Sub)
                                                "×" -> applyProgOp(BitOp.Mul)
                                                "÷" -> applyProgOp(BitOp.Div)
                                                "=" -> commitProgEquals()
                                                else -> appendHexDigit(key[0])
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class KeyTone { Digit, Utility, Operator, Primary }

private data class CalcKeySpec(val label: String, val tone: KeyTone, val onClick: () -> Unit)

@Composable
private fun GlassCalcButton(
    label: String,
    tone: KeyTone,
    isDark: Boolean,
    isFrosted: Boolean,
    compact: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "Calc key scale",
    )
    val glow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "Calc key glow",
    )
    val shape = RoundedCornerShape(22.dp)

    val bgBrush = when (tone) {
        KeyTone.Primary -> Brush.linearGradient(
            listOf(
                lerp(colours.primary, Color.White, 0.14f),
                colours.primary,
            ),
        )
        KeyTone.Operator -> Brush.linearGradient(
            listOf(
                colours.primary.copy(alpha = if (isDark) 0.30f else 0.22f),
                colours.primary.copy(alpha = if (isDark) 0.16f else 0.12f),
            ),
        )
        KeyTone.Utility -> Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = if (isFrosted) 0.19f else 0.15f), Color.White.copy(alpha = 0.08f))
            else listOf(Color.White.copy(alpha = 0.86f), colours.surface.copy(alpha = 0.68f)),
        )
        KeyTone.Digit -> Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = if (isFrosted) 0.14f else 0.11f), Color.White.copy(alpha = 0.05f))
            else listOf(Color.White.copy(alpha = 0.74f), Color.White.copy(alpha = 0.44f)),
        )
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) (if (tone == KeyTone.Primary) 0.50f else 0.26f) else 0.90f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.35f),
            colours.primary.copy(alpha = if (tone == KeyTone.Operator) 0.36f else 0.10f),
        ),
    )
    val fg = when {
        !enabled -> colours.onSurfaceVariant.copy(alpha = 0.28f)
        tone == KeyTone.Primary -> colours.onPrimary
        tone == KeyTone.Operator -> colours.primary
        tone == KeyTone.Utility -> if (isDark) colours.onBackground.copy(alpha = 0.92f) else colours.onBackground
        else -> colours.onBackground
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .drawBehind {
                if (tone == KeyTone.Primary) {
                    val spread = 3.dp.toPx()
                    drawRoundRect(
                        color = colours.primary.copy(alpha = if (isDark) 0.22f else 0.16f),
                        topLeft = Offset(-spread, -spread * 0.6f),
                        size = androidx.compose.ui.geometry.Size(size.width + spread * 2f, size.height + spread * 1.4f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(25.dp.toPx(), 25.dp.toPx()),
                    )
                }
            }
            .clip(shape)
            .background(bgBrush)
            .then(
                if (glow > 0.02f) Modifier.background(Color.White.copy(alpha = 0.18f * glow)) else Modifier,
            )
            .border(0.9.dp, rimBrush, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = when {
                    label.length >= 2 && compact -> 15.sp
                    label.length >= 2 -> 18.sp
                    tone == KeyTone.Operator || tone == KeyTone.Primary -> if (compact) 23.sp else 27.sp
                    compact -> 20.sp
                    else -> 24.sp
                },
                fontWeight = FontWeight(if (tone == KeyTone.Digit) 480 else 600),
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun SciChipRow(items: List<Pair<String, () -> Unit>>, secondActive: Boolean) {
    val colours = MaterialTheme.colorScheme
    val isDark = colours.background.luminance() < 0.5f
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEachIndexed { idx, (label, onClick) ->
            val highlight = idx == 0 && secondActive
            Box(
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (highlight) colours.primary.copy(alpha = if (isDark) 0.30f else 0.22f)
                        else colours.surface.copy(alpha = if (isDark) 0.54f else 0.72f),
                    )
                    .border(
                        0.8.dp,
                        if (highlight) colours.primary.copy(alpha = 0.70f)
                        else colours.outlineVariant.copy(alpha = 0.38f),
                        RoundedCornerShape(14.dp),
                    )
                    .clickable(role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = if (highlight) colours.primary else colours.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CalcBadgePill(label: String, highlighted: Boolean, onClick: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(GlassPill)
            .background(if (highlighted) colours.primary.copy(alpha = 0.18f) else colours.onSurface.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) colours.primary else colours.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun highlightOperators(expression: String, accent: Color): AnnotatedString = buildAnnotatedString {
    val ops = setOf('+', '−', '×', '÷', '^', '%', '!')
    for (c in expression) {
        if (c in ops) {
            pushStyle(SpanStyle(color = accent))
            append(c)
            pop()
        } else {
            append(c)
        }
    }
}

@Composable
internal fun HistoryOverlaySheet(
    history: List<CalcHistoryEntry>,
    onDismiss: () -> Unit,
    onLoadExpression: (String) -> Unit,
    onInsertResult: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isDark = colours.background.luminance() < 0.5f
    val sorted = remember(history) {
        history.sortedWith(compareByDescending<CalcHistoryEntry> { it.pinned }.thenByDescending { it.timestampMs })
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (isDark) 0.55f else 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colours.surface.copy(alpha = 0.96f))
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
                            colours.primary.copy(alpha = 0.24f),
                        ),
                    ),
                    RoundedCornerShape(28.dp),
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(18.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("History", style = type.headlineSmall, color = colours.onBackground, modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (history.isNotEmpty()) {
                        CalcBadgePill("Clear all", highlighted = false, onClick = onClearAll)
                    }
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(colours.onSurface.copy(alpha = 0.08f))
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(Symbol.Close, "Close history", colours.onBackground, size = 16.dp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (sorted.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No calculations yet", style = type.bodyMedium, color = colours.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().height(340.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sorted, key = { it.id }) { entry ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colours.onSurface.copy(alpha = 0.06f))
                                .clickable { onLoadExpression(entry.expression) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    entry.expression,
                                    style = type.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colours.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (entry.pinned) {
                                    Glyph(
                                        Symbol.Pin,
                                        "Pinned",
                                        colours.primary,
                                        size = 15.dp,
                                    )
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "= ${entry.result}",
                                    style = type.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colours.primary,
                                    modifier = Modifier.weight(1f).clickable { onInsertResult(entry.result.replace(",", "")) },
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CalcBadgePill(if (entry.pinned) "Pinned" else "Pin", highlighted = entry.pinned) {
                                        onTogglePin(entry.id)
                                    }
                                    CalcBadgePill("Delete", highlighted = false) {
                                        onDelete(entry.id)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
