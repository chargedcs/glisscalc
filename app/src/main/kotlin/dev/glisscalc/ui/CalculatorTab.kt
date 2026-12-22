package dev.glisscalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import java.math.MathContext
import java.math.RoundingMode
import kotlinx.coroutines.delay

private enum class CalcMode { Scientific, Programmer }

private val OP_CHARS = setOf('+', '−', '×', '÷', '^', '%', '!')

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
    var previousExpression by remember { mutableStateOf<String?>(null) }
    var evalPulse by remember { mutableIntStateOf(0) }
    var copiedPulse by remember { mutableIntStateOf(0) }

    // Programmer state
    var progBase by remember { mutableStateOf(NumBase.Hex) }
    var progWordSize by remember { mutableStateOf(WordSize.DWord) }
    var progSigned by remember { mutableStateOf(true) }
    var progCurrent by remember { mutableStateOf(BigInteger.ZERO) }
    var progPending by remember { mutableStateOf<BigInteger?>(null) }
    var progOp by remember { mutableStateOf<BitOp?>(null) }
    var progFreshEntry by remember { mutableStateOf(true) }

    // Shimmer pulse decays smoothly when = commits a result
    val resultFlash = remember { Animatable(0f) }
    LaunchedEffect(evalPulse) {
        if (evalPulse > 0) {
            resultFlash.snapTo(1f)
            resultFlash.animateTo(0f, tween(420))
        }
    }

    // Auto-dismiss transient Copied toast pill
    var showCopied by remember { mutableStateOf(false) }
    LaunchedEffect(copiedPulse) {
        if (copiedPulse > 0) {
            showCopied = true
            delay(1400L)
            showCopied = false
        }
    }

    fun clickHaptic() {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun copyText(text: String, label: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        clickHaptic()
        copiedPulse++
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
        val base = if (justEvaluated && replaceOnFresh) {
            previousExpression = null
            ""
        } else {
            expression
        }
        justEvaluated = false
        onExpressionChange(base + token)
    }

    fun appendOperator(op: String) {
        clickHaptic()
        errorMessage = null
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
                previousExpression = expression
                onLastAnswerChange(result.decimal)
                onRecordHistory(expression, formatted)
                val sigFigs = if (precision <= 0) 12 else precision
                onExpressionChange(result.decimal.round(MathContext(sigFigs, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString())
                errorMessage = null
                justEvaluated = true
                showFraction = false
                evalPulse++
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
        previousExpression = null
        onExpressionChange("")
    }

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(
                start = if (compact) 14.dp else 20.dp,
                end = if (compact) 14.dp else 20.dp,
                top = topPadding,
                bottom = if (compact) 84.dp else 94.dp,
            ),
    ) {
        // Calm single top bar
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
            val histInteraction = remember { MutableInteractionSource() }
            val histPressed by histInteraction.collectIsPressedAsState()
            val histScale by animateFloatAsState(
                if (histPressed) 0.90f else 1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "History scale",
            )
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = histScale
                        scaleY = histScale
                    }
                    .clip(CircleShape)
                    .background(colours.surface.copy(alpha = if (isFrosted) 0.64f else 0.34f))
                    .clickable(
                        interactionSource = histInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { clickHaptic(); onOpenHistory() },
                    )
                    .semantics { contentDescription = "History" },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(Symbol.Recents, null, colours.onBackground, size = 19.dp)
                if (history.isNotEmpty()) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colours.primary),
                    )
                }
            }
        }

        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 28 })
                    .togetherWith(fadeOut(tween(140)))
            },
            label = "Calculator mode",
            modifier = Modifier.weight(1f),
        ) { currentMode ->
            if (currentMode == CalcMode.Scientific) {
                Column(Modifier.fillMaxSize()) {
                    // Frameless, serene floating display stage directly over the atmosphere
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp, vertical = if (compact) 6.dp else 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Whisper-quiet contextual strip
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MinimalGhostPill(highlighted = false, onClick = { clickHaptic(); onCycleAngleUnit() }) {
                                    AnimatedContent(
                                        targetState = angleUnit.shortLabel,
                                        transitionSpec = {
                                            (fadeIn(tween(150)) + slideInVertically(tween(160)) { it / 2 })
                                                .togetherWith(fadeOut(tween(110)) + slideOutVertically(tween(130)) { -it / 2 })
                                        },
                                        label = "Angle unit flip",
                                    ) { label ->
                                        Text(label, style = type.labelMedium, color = colours.primary)
                                    }
                                }
                                MinimalGhostPill(highlighted = sciOpen, onClick = { clickHaptic(); sciOpen = !sciOpen }) {
                                    Text(
                                        if (sciOpen) "Sci ▴" else "Sci ▾",
                                        style = type.labelMedium,
                                        color = if (sciOpen) colours.primary else colours.onSurfaceVariant,
                                    )
                                }
                                AnimatedVisibility(
                                    visible = memoryValue.compareTo(BigDecimal.ZERO) != 0,
                                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                                    exit = fadeOut() + scaleOut(targetScale = 0.8f),
                                ) {
                                    MinimalGhostPill(
                                        highlighted = true,
                                        onClick = { appendToken(memoryValue.stripTrailingZeros().toPlainString(), replaceOnFresh = true) },
                                    ) {
                                        Text("M", style = type.labelMedium, color = colours.primary)
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AnimatedVisibility(
                                    visible = liveFraction != null,
                                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                                    exit = fadeOut() + scaleOut(targetScale = 0.85f),
                                ) {
                                    MinimalGhostPill(highlighted = showFraction, onClick = { clickHaptic(); showFraction = !showFraction }) {
                                        AnimatedContent(
                                            targetState = if (showFraction) "DEC" else "FRAC",
                                            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                                            label = "Frac dec flip",
                                        ) { lbl ->
                                            Text(lbl, style = type.labelMedium, color = if (showFraction) colours.primary else colours.onSurfaceVariant)
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = showCopied,
                                    enter = fadeIn(tween(160)) + slideInVertically { -it / 2 } + scaleIn(initialScale = 0.9f),
                                    exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
                                ) {
                                    Box(
                                        Modifier.clip(GlassPill)
                                            .background(colours.primary.copy(alpha = 0.18f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("Copied", style = type.labelMedium, color = colours.primary)
                                    }
                                }
                            }
                        }

                        // Hero readout area anchored cleanly above the keypad
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                        ) {
                            // Previous committed expression floats upward serenely
                            AnimatedVisibility(
                                visible = previousExpression != null,
                                enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 },
                                exit = fadeOut(tween(140)),
                            ) {
                                Text(
                                    text = previousExpression.orEmpty(),
                                    style = type.bodyMedium.copy(
                                        fontSize = if (compact) 14.sp else 16.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = colours.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(bottom = 4.dp, end = 4.dp),
                                )
                            }

                            val targetFontSize = when {
                                compact && expression.length > 14 -> 26f
                                compact -> 34f
                                expression.length > 18 -> 28f
                                expression.length > 12 -> 38f
                                expression.length > 8 -> 48f
                                else -> 56f
                            }
                            val animatedSizeSp by animateFloatAsState(
                                targetValue = targetFontSize,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                label = "Expression size",
                            )
                            val exprColour = lerp(colours.onBackground, colours.primary, resultFlash.value * 0.65f)

                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                            ) {
                                val exprScroll = rememberScrollState(Int.MAX_VALUE)
                                LaunchedEffect(expression.length) {
                                    exprScroll.animateScrollTo(exprScroll.maxValue, tween(160))
                                }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            enabled = expression.isNotEmpty() || liveFormatted.isNotEmpty(),
                                            onClick = { copyText(liveFormatted.ifEmpty { expression }, "Result") },
                                        )
                                        .horizontalScroll(exprScroll)
                                        .padding(vertical = 2.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    if (justEvaluated) {
                                        AnimatedContent(
                                            targetState = evalPulse to (if (showFraction && liveFraction != null) liveFraction else expression),
                                            transitionSpec = {
                                                (fadeIn(tween(240)) +
                                                    scaleIn(initialScale = 0.86f, animationSpec = spring(dampingRatio = 0.70f, stiffness = 420f)) +
                                                    slideInVertically(spring(dampingRatio = 0.74f, stiffness = 420f)) { it / 3 })
                                                    .togetherWith(fadeOut(tween(110)))
                                            },
                                            label = "Equals reveal",
                                        ) { (_, text) ->
                                            Text(
                                                text = text,
                                                style = type.displaySmall.copy(
                                                    fontSize = animatedSizeSp.sp,
                                                    lineHeight = (animatedSizeSp * 1.08f).sp,
                                                    fontWeight = FontWeight(500),
                                                    fontFeatureSettings = "tnum",
                                                    letterSpacing = (-1.2).sp,
                                                ),
                                                color = exprColour,
                                                maxLines = 1,
                                            )
                                        }
                                    } else {
                                        AnimatedExpressionTokens(
                                            expression = expression,
                                            fontSize = animatedSizeSp.sp,
                                            textColour = exprColour,
                                            accentColour = colours.primary,
                                            placeholderColour = colours.onSurfaceVariant.copy(alpha = 0.34f),
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = expression.isNotEmpty(),
                                    enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.75f),
                                    exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.75f),
                                ) {
                                    val bsInteraction = remember { MutableInteractionSource() }
                                    val bsPressed by bsInteraction.collectIsPressedAsState()
                                    val bsScale by animateFloatAsState(
                                        if (bsPressed) 0.84f else 1f,
                                        spring(dampingRatio = 0.68f, stiffness = 500f),
                                        label = "Backspace scale",
                                    )
                                    Box(
                                        Modifier
                                            .padding(start = 6.dp)
                                            .size(if (compact) 36.dp else 40.dp)
                                            .graphicsLayer {
                                                scaleX = bsScale
                                                scaleY = bsScale
                                            }
                                            .clip(CircleShape)
                                            .combinedClickable(
                                                interactionSource = bsInteraction,
                                                indication = null,
                                                onClick = { backspace() },
                                                onLongClick = { clearAll() },
                                            )
                                            .semantics { contentDescription = "Backspace" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Glyph(Symbol.Backspace, null, colours.onSurface.copy(alpha = 0.62f), size = 20.dp)
                                    }
                                }
                            }

                            Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
                            val previewText = errorMessage
                                ?: if (expression.isNotBlank() && !justEvaluated) liveFormatted
                                else if (showFraction && liveFraction != null) liveFraction
                                else ""
                            AnimatedContent(
                                targetState = previewText,
                                transitionSpec = {
                                    (fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 2 })
                                        .togetherWith(fadeOut(tween(100)) + slideOutVertically(tween(120)) { -it / 3 })
                                },
                                label = "Live preview",
                                modifier = Modifier.fillMaxWidth(),
                            ) { text ->
                                Text(
                                    text = text,
                                    style = type.headlineSmall.copy(
                                        fontSize = if (compact) 18.sp else 24.sp,
                                        fontWeight = FontWeight(450),
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (errorMessage != null) colours.error else colours.primary.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth().padding(end = if (expression.isNotEmpty()) 4.dp else 0.dp),
                                )
                            }
                        }
                    }

                    // Collapsible Scientific Drawer with animated 2nd page flip
                    AnimatedVisibility(
                        visible = sciOpen,
                        enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = 420f)) + fadeIn(tween(180)),
                        exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 480f)) + fadeOut(tween(120)),
                    ) {
                        AnimatedContent(
                            targetState = secondPage,
                            transitionSpec = {
                                (fadeIn(tween(160)) + slideInVertically(tween(180)) { if (targetState) it / 2 else -it / 2 })
                                    .togetherWith(fadeOut(tween(110)))
                            },
                            label = "Sci drawer page",
                        ) { isSecond ->
                            Column(
                                Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                val row1 = if (!isSecond) {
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
                                val row2 = if (!isSecond) {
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
                                SciChipRow(row1, secondActive = isSecond)
                                SciChipRow(row2, secondActive = false)
                            }
                        }
                    }

                    Spacer(Modifier.height(if (compact) 8.dp else 14.dp))

                    // Sculpted, airy 4x5 glass keypad with smooth animated height
                    val gap = if (compact) 8.dp else 11.dp
                    val targetKeyHeight = when {
                        compact && sciOpen -> 44.dp
                        compact -> 52.dp
                        sciOpen -> 55.dp
                        else -> 66.dp
                    }
                    val keyHeight by animateDpAsState(
                        targetValue = targetKeyHeight,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                        label = "Keypad height",
                    )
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
                // FRAMELESS, ANIMATED PROGRAMMER MODE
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Open frameless radix stack with smooth active highlight & animated digits
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NumBase.entries.forEach { base ->
                            val selected = base == progBase
                            val formatted = ProgrammerEngine.format(progCurrent, base, progWordSize, progSigned)
                            val rowBg by animateColorAsState(
                                targetValue = if (selected) colours.primary.copy(alpha = if (isDark) 0.16f else 0.12f) else Color.Transparent,
                                animationSpec = tween(180),
                                label = "Radix bg",
                            )
                            val labelCol by animateColorAsState(
                                targetValue = if (selected) colours.primary else colours.onSurfaceVariant,
                                animationSpec = tween(180),
                                label = "Radix label",
                            )
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        clickHaptic()
                                        progBase = base
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    base.label,
                                    style = type.labelMedium,
                                    color = labelCol,
                                    modifier = Modifier.widthIn(min = 34.dp),
                                )
                                AnimatedContent(
                                    targetState = formatted,
                                    transitionSpec = {
                                        (fadeIn(tween(150)) + slideInVertically(tween(160)) { it / 3 })
                                            .togetherWith(fadeOut(tween(90)))
                                    },
                                    label = "Radix value",
                                    modifier = Modifier.weight(1f),
                                ) { value ->
                                    Text(
                                        value,
                                        style = type.bodyLarge.copy(
                                            fontSize = if (base == NumBase.Bin) 13.sp else 17.sp,
                                            fontWeight = FontWeight(if (selected) 620 else 440),
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = if (selected) colours.onBackground else colours.onSurface.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Minimal borderless bitwise strip with true alpha right-edge fade
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Black,
                                        0.86f to Color.Black,
                                        1f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .horizontalScroll(rememberScrollState())
                            .padding(end = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MinimalGhostPill(highlighted = true, onClick = {
                            clickHaptic()
                            val entries = WordSize.entries
                            progWordSize = entries[(entries.indexOf(progWordSize) + 1) % entries.size]
                            progCurrent = ProgrammerEngine.mask(progCurrent, progWordSize)
                        }) {
                            AnimatedContent(
                                targetState = progWordSize.label,
                                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                                label = "Word size",
                            ) { lbl ->
                                Text(lbl, style = type.labelMedium, color = colours.primary)
                            }
                        }
                        MinimalGhostPill(highlighted = !progSigned, onClick = {
                            clickHaptic()
                            progSigned = !progSigned
                        }) {
                            AnimatedContent(
                                targetState = if (progSigned) "Signed" else "Unsigned",
                                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                                label = "Signed mode",
                            ) { lbl ->
                                Text(lbl, style = type.labelMedium, color = if (!progSigned) colours.primary else colours.onSurfaceVariant)
                            }
                        }
                        listOf(
                            "AND" to { applyProgOp(BitOp.And) },
                            "OR" to { applyProgOp(BitOp.Or) },
                            "XOR" to { applyProgOp(BitOp.Xor) },
                            "NOT" to { clickHaptic(); progCurrent = ProgrammerEngine.bitwiseNot(progCurrent, progWordSize) },
                            "<<" to { applyProgOp(BitOp.Shl) },
                            ">>" to { applyProgOp(BitOp.Shr) },
                        ).forEach { (label, action) ->
                            val activeOp = progOp?.symbol == label
                            MinimalGhostPill(highlighted = activeOp, onClick = action) {
                                Text(label, style = type.labelMedium, color = if (activeOp) colours.primary else colours.onSurface)
                            }
                        }
                    }

                    // Airy Programmer hex keypad (= anchored bottom-right matching Scientific mode)
                    val gap = if (compact) 7.dp else 9.dp
                    val kh = if (compact) 44.dp else 52.dp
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
                                    val isHexOrDigit = key.length == 1 && (key[0] in 'A'..'F' || key[0].isDigit())
                                    val enabled = if (isHexOrDigit) key[0].digitToInt(16) < progBase.radix else true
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

@Composable
private fun AnimatedExpressionTokens(
    expression: String,
    fontSize: TextUnit,
    textColour: Color,
    accentColour: Color,
    placeholderColour: Color,
) {
    val style = MaterialTheme.typography.displaySmall.copy(
        fontSize = fontSize,
        lineHeight = fontSize * 1.08f,
        fontWeight = FontWeight(460),
        fontFeatureSettings = "tnum",
        letterSpacing = (-1.0).sp,
    )
    if (expression.isEmpty()) {
        Text("0", style = style, color = placeholderColour, maxLines = 1)
    } else {
        Row(verticalAlignment = Alignment.Bottom) {
            expression.forEachIndexed { idx, ch ->
                key(idx, ch) {
                    val progress = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 560f),
                        )
                    }
                    Text(
                        text = ch.toString(),
                        style = style,
                        color = if (ch in OP_CHARS) accentColour else textColour,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val p = progress.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * 16.dp.toPx()
                            scaleX = 0.80f + 0.20f * p
                            scaleY = 0.80f + 0.20f * p
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalGhostPill(
    highlighted: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "Ghost pill scale",
    )
    val bg by animateColorAsState(
        targetValue = if (highlighted) colours.primary.copy(alpha = 0.16f) else colours.onSurface.copy(alpha = 0.06f),
        animationSpec = tween(180),
        label = "Ghost pill bg",
    )
    Box(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(GlassPill)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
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
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "Calc key scale",
    )
    val glow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "Calc key glow",
    )
    val enabledAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = tween(180),
        label = "Key enabled alpha",
    )
    val shape = RoundedCornerShape(26.dp)

    val bgBrush = when (tone) {
        KeyTone.Primary -> Brush.linearGradient(
            listOf(
                lerp(colours.primary, Color.White, 0.14f),
                colours.primary,
            ),
        )
        KeyTone.Operator -> Brush.linearGradient(
            listOf(
                colours.primary.copy(alpha = if (isDark) 0.24f else 0.18f),
                colours.primary.copy(alpha = if (isDark) 0.12f else 0.09f),
            ),
        )
        KeyTone.Utility -> Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = if (isFrosted) 0.15f else 0.12f), Color.White.copy(alpha = 0.06f))
            else listOf(Color.White.copy(alpha = 0.80f), colours.surface.copy(alpha = 0.56f)),
        )
        KeyTone.Digit -> Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = if (isFrosted) 0.10f else 0.08f), Color.White.copy(alpha = 0.03f))
            else listOf(Color.White.copy(alpha = 0.66f), Color.White.copy(alpha = 0.36f)),
        )
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) (if (tone == KeyTone.Primary) 0.42f else 0.18f) else 0.78f),
            Color.White.copy(alpha = if (isDark) 0.05f else 0.22f),
            colours.primary.copy(alpha = if (tone == KeyTone.Operator) 0.28f else 0.06f),
        ),
    )
    val fg = when {
        !enabled -> colours.onSurfaceVariant.copy(alpha = 0.42f)
        tone == KeyTone.Primary -> colours.onPrimary
        tone == KeyTone.Operator -> colours.primary
        else -> colours.onBackground
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = enabledAlpha
            }
            .drawBehind {
                if (tone == KeyTone.Primary) {
                    val spread = 3.dp.toPx()
                    drawRoundRect(
                        color = colours.primary.copy(alpha = if (isDark) 0.20f else 0.14f),
                        topLeft = Offset(-spread, -spread * 0.5f),
                        size = Size(size.width + spread * 2f, size.height + spread * 1.2f),
                        cornerRadius = CornerRadius(29.dp.toPx(), 29.dp.toPx()),
                    )
                }
            }
            .clip(shape)
            .background(bgBrush)
            .then(
                if (glow > 0.02f) Modifier.background(Color.White.copy(alpha = 0.20f * glow)) else Modifier,
            )
            .border(0.65.dp, rimBrush, shape)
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
                    tone == KeyTone.Operator || tone == KeyTone.Primary -> if (compact) 23.sp else 28.sp
                    compact -> 20.sp
                    else -> 25.sp
                },
                fontWeight = FontWeight(if (tone == KeyTone.Digit) 440 else 580),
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
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                if (pressed) 0.90f else 1f,
                spring(dampingRatio = 0.72f, stiffness = 480f),
                label = "Sci chip scale",
            )
            val bg by animateColorAsState(
                if (highlight) colours.primary.copy(alpha = if (isDark) 0.28f else 0.20f)
                else colours.onSurface.copy(alpha = if (isDark) 0.08f else 0.06f),
                animationSpec = tween(160),
                label = "Sci chip bg",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(35.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(GlassPill)
                    .background(bg)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    ),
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
            .background(Color.Black.copy(alpha = if (isDark) 0.52f else 0.28f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(colours.surface.copy(alpha = 0.96f))
                .border(
                    0.8.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.22f else 0.72f),
                            colours.primary.copy(alpha = 0.20f),
                        ),
                    ),
                    RoundedCornerShape(30.dp),
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("History", style = type.headlineSmall, color = colours.onBackground, modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (history.isNotEmpty()) {
                        MinimalGhostPill(highlighted = false, onClick = onClearAll) {
                            Text("Clear all", style = type.labelMedium, color = colours.onSurfaceVariant)
                        }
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(sorted, key = { it.id }) { entry ->
                        val pinColour by animateColorAsState(
                            if (entry.pinned) colours.primary else colours.onSurfaceVariant,
                            tween(160),
                            label = "Pin colour",
                        )
                        Column(
                            Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onLoadExpression(entry.expression) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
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
                                    Glyph(Symbol.Pin, "Pinned", pinColour, size = 14.dp)
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(top = 3.dp),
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
                                    MinimalGhostPill(highlighted = entry.pinned, onClick = { onTogglePin(entry.id) }) {
                                        Text(if (entry.pinned) "Pinned" else "Pin", style = type.labelMedium, color = pinColour)
                                    }
                                    MinimalGhostPill(highlighted = false, onClick = { onDelete(entry.id) }) {
                                        Text("Delete", style = type.labelMedium, color = colours.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}
