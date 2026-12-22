package dev.glisscalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import dev.glisscalc.calc.MathEngine
import dev.glisscalc.calc.UnitConverter
import dev.glisscalc.calc.UnitDef
import java.util.Locale
import kotlinx.coroutines.delay

private const val TIP_SPLIT_ID = "tip_split"

@Composable
internal fun ConverterTab(
    selectedCategoryId: String,
    onSelectCategoryId: (String) -> Unit,
    fromUnitId: String,
    onSelectFromUnitId: (String) -> Unit,
    toUnitId: String,
    onSelectToUnitId: (String) -> Unit,
    precision: Int,
    groupingEnabled: Boolean,
    hapticsEnabled: Boolean,
    compact: Boolean,
    topPadding: Dp,
    onUseInCalc: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isDark = colours.background.luminance() < 0.5f
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var inputText by remember(selectedCategoryId) {
        mutableStateOf(
            when (selectedCategoryId) {
                "temperature" -> "22"
                TIP_SPLIT_ID -> "84.50"
                else -> "10"
            },
        )
    }
    var tipPercent by remember { mutableDoubleStateOf(18.0) }
    var people by remember { mutableIntStateOf(2) }
    var fromMenuOpen by remember { mutableStateOf(false) }
    var toMenuOpen by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf<String?>(null) }
    var swapAngleTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapAngleTarget,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "Swap rotation",
    )

    LaunchedEffect(copiedBanner) {
        if (copiedBanner != null) {
            delay(1500L)
            copiedBanner = null
        }
    }

    fun copyValue(text: String, label: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copiedBanner = "Copied $text"
    }

    val panelBg = if (isFrosted) {
        colours.surface.copy(alpha = if (isDark) 0.68f else 0.78f)
    } else {
        colours.surface.copy(alpha = if (isDark) 0.44f else 0.58f)
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.20f else 0.72f),
            colours.primary.copy(alpha = if (isDark) 0.16f else 0.12f),
            Color.White.copy(alpha = if (isDark) 0.05f else 0.28f),
        ),
    )

    val chipItems = remember {
        UnitConverter.categories.map { it.id to it.name } + (TIP_SPLIT_ID to "Tip & Split")
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topPadding, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "convert-header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Convert",
                    style = type.displaySmall,
                    color = colours.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                AnimatedVisibility(
                    visible = copiedBanner != null,
                    enter = fadeIn(tween(160)) + slideInVertically { -it / 2 } + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
                ) {
                    Box(
                        Modifier.clip(GlassPill)
                            .background(colours.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(copiedBanner.orEmpty(), style = type.labelMedium, color = colours.primary, maxLines = 1)
                    }
                }
            }
        }

        // Borderless airy category strip with true alpha right-edge fade
        item(key = "convert-categories") {
            LazyRow(
                modifier = Modifier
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
                    },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 2.dp, end = 36.dp),
            ) {
                items(chipItems, key = { it.first }) { (id, label) ->
                    val selected = id == selectedCategoryId
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        if (pressed) 0.92f else 1f,
                        spring(dampingRatio = 0.72f, stiffness = 480f),
                        label = "Cat chip scale",
                    )
                    val bg by animateColorAsState(
                        if (selected) colours.primary.copy(alpha = if (isDark) 0.22f else 0.16f)
                        else colours.onSurface.copy(alpha = if (isDark) 0.06f else 0.05f),
                        tween(180),
                        label = "Cat chip bg",
                    )
                    val fg by animateColorAsState(
                        if (selected) colours.primary else colours.onSurface.copy(alpha = 0.76f),
                        tween(180),
                        label = "Cat chip fg",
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
                                role = Role.Tab,
                            ) {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                copiedBanner = null
                                onSelectCategoryId(id)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            label,
                            style = type.labelMedium.copy(fontSize = 13.sp),
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (selectedCategoryId == TIP_SPLIT_ID) {
            val bill = inputText.replace(",", "").toDoubleOrNull() ?: 0.0
            val split = UnitConverter.calculateTipSplit(bill, tipPercent, people)
            fun fmtMoney(v: Double): String = String.format(Locale.CANADA, "%.2f", v)

            item(key = "tip-surface") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(panelBg)
                        .border(0.75.dp, rimBrush, RoundedCornerShape(28.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column {
                        Text("Bill amount", style = type.labelMedium, color = colours.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        BasicTextField(
                            value = inputText,
                            onValueChange = { next ->
                                if (next.length <= 16 && next.all { it.isDigit() || it == '.' }) {
                                    inputText = next
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            cursorBrush = SolidColor(colours.primary),
                            textStyle = type.displaySmall.copy(
                                fontSize = if (compact) 32.sp else 40.sp,
                                color = colours.onBackground,
                                fontFeatureSettings = "tnum",
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$ ", style = type.headlineSmall, color = colours.primary)
                                    Box(Modifier.weight(1f)) {
                                        if (inputText.isEmpty()) {
                                            Text("0.00", style = type.displaySmall.copy(fontSize = if (compact) 32.sp else 40.sp), color = colours.onSurfaceVariant.copy(alpha = 0.40f))
                                        }
                                        inner()
                                    }
                                }
                            },
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        listOf(10.0, 15.0, 18.0, 20.0, 25.0).forEach { pct ->
                            val selected = tipPercent == pct
                            val bg by animateColorAsState(
                                if (selected) colours.primary else colours.onSurface.copy(alpha = 0.07f),
                                tween(180),
                                label = "Tip bg",
                            )
                            val fg by animateColorAsState(
                                if (selected) colours.onPrimary else colours.onSurface,
                                tween(180),
                                label = "Tip fg",
                            )
                            Box(
                                Modifier.clip(GlassPill)
                                    .background(bg)
                                    .clickable {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tipPercent = pct
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    "${pct.toInt()}%",
                                    style = type.labelMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                                    color = fg,
                                )
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Split between", style = type.bodyLarge, color = colours.onSurface)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape)
                                    .background(colours.onSurface.copy(alpha = 0.09f))
                                    .clickable(role = Role.Button) {
                                        if (people > 1) {
                                            people--
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("−", style = type.headlineSmall, color = colours.onSurface)
                            }
                            AnimatedContent(
                                targetState = people,
                                transitionSpec = {
                                    val dir = if (targetState > initialState) 1 else -1
                                    (fadeIn(tween(150)) + slideInVertically(tween(170)) { dir * it / 2 })
                                        .togetherWith(fadeOut(tween(110)) + slideOutVertically(tween(130)) { -dir * it / 2 })
                                },
                                label = "People count",
                            ) { count ->
                                Text(
                                    "$count",
                                    style = type.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colours.onBackground,
                                    modifier = Modifier.semantics { contentDescription = "$count people" },
                                )
                            }
                            Box(
                                Modifier.size(36.dp).clip(CircleShape)
                                    .background(colours.primary.copy(alpha = 0.18f))
                                    .clickable(role = Role.Button) {
                                        if (people < 50) {
                                            people++
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+", style = type.headlineSmall, color = colours.primary)
                            }
                        }
                    }

                    HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Per person", style = type.labelMedium, color = colours.primary)
                        AnimatedContent(
                            targetState = fmtMoney(split.perPersonTotal),
                            transitionSpec = {
                                (fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 3 })
                                    .togetherWith(fadeOut(tween(100)))
                            },
                            label = "Per person readout",
                        ) { amount ->
                            Text(
                                "$$amount",
                                style = type.displaySmall.copy(
                                    fontSize = if (compact) 34.sp else 44.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colours.onBackground,
                                modifier = Modifier.clickable { copyValue(amount, "Per person") },
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        SummaryRow("Tip per person", "$${fmtMoney(split.perPersonTip)}")
                        SummaryRow("Total tip (${tipPercent.toInt()}%)", "$${fmtMoney(split.tipAmount)}")
                        SummaryRow("Grand total", "$${fmtMoney(split.totalAmount)}", emphasize = true)
                    }
                }
            }
        } else {
            val category = UnitConverter.categoryById(selectedCategoryId)
            val fromUnit = category.units.firstOrNull { it.id == fromUnitId }
                ?: category.units.firstOrNull { it.id == category.defaultFromId }
                ?: category.units.first()
            val toUnit = category.units.firstOrNull { it.id == toUnitId }
                ?: category.units.firstOrNull { it.id == category.defaultToId }
                ?: category.units.last()

            val parsedValue = inputText.replace(",", "").toDoubleOrNull() ?: 0.0
            val converted = UnitConverter.convert(parsedValue, fromUnit, toUnit)
            val formattedOut = MathEngine.formatDouble(converted, precision = precision, grouping = groupingEnabled)
            val allConversions = UnitConverter.convertAll(parsedValue, fromUnit, category)

            // Unified minimal dual-pane conversion surface
            item(key = "unit-card") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(panelBg)
                        .border(0.75.dp, rimBrush, RoundedCornerShape(28.dp))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    // FROM pane
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("From", style = type.labelMedium, color = colours.onSurfaceVariant)
                        Box {
                            UnitDropdownPill(fromUnit) { fromMenuOpen = true }
                            GlassMenu(expanded = fromMenuOpen, dismiss = { fromMenuOpen = false }) {
                                category.units.forEach { u ->
                                    DropdownMenuItem(
                                        text = { Text("${u.name} (${u.symbol})", style = type.bodyMedium) },
                                        onClick = {
                                            onSelectFromUnitId(u.id)
                                            fromMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    BasicTextField(
                        value = inputText,
                        onValueChange = { next ->
                            if (next.length <= 20 && next.all { it.isDigit() || it == '.' || it == '-' }) {
                                inputText = next
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        cursorBrush = SolidColor(colours.primary),
                        textStyle = type.displaySmall.copy(
                            fontSize = if (compact) 32.sp else 40.sp,
                            fontWeight = FontWeight(480),
                            color = colours.onBackground,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box {
                                if (inputText.isEmpty()) {
                                    Text(
                                        "0",
                                        style = type.displaySmall.copy(fontSize = if (compact) 32.sp else 40.sp),
                                        color = colours.onSurfaceVariant.copy(alpha = 0.36f),
                                    )
                                }
                                inner()
                            }
                        },
                    )

                    // Calm hairline seam with rotating Swap orb
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.35f))
                        val swapInteraction = remember { MutableInteractionSource() }
                        val swapPressed by swapInteraction.collectIsPressedAsState()
                        val swapScale by animateFloatAsState(
                            if (swapPressed) 0.86f else 1f,
                            spring(dampingRatio = 0.68f, stiffness = 460f),
                            label = "Swap scale",
                        )
                        Box(
                            Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    scaleX = swapScale
                                    scaleY = swapScale
                                    rotationZ = swapRotation
                                }
                                .clip(CircleShape)
                                .background(colours.primary)
                                .clickable(
                                    interactionSource = swapInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        swapAngleTarget += 180f
                                        val prevFrom = fromUnit.id
                                        onSelectFromUnitId(toUnit.id)
                                        onSelectToUnitId(prevFrom)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Glyph(Symbol.Swap, "Swap units", colours.onPrimary, size = 18.dp)
                        }
                    }

                    // TO pane — Calc → lives cleanly on header row so converted readout spans full width
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("To", style = type.labelMedium, color = colours.primary)
                            Box {
                                UnitDropdownPill(toUnit) { toMenuOpen = true }
                                GlassMenu(expanded = toMenuOpen, dismiss = { toMenuOpen = false }) {
                                    category.units.forEach { u ->
                                        DropdownMenuItem(
                                            text = { Text("${u.name} (${u.symbol})", style = type.bodyMedium) },
                                            onClick = {
                                                onSelectToUnitId(u.id)
                                                toMenuOpen = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier.clip(GlassPill)
                                .background(colours.onSurface.copy(alpha = 0.07f))
                                .clickable(role = Role.Button) {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUseInCalc(formattedOut.replace(",", ""))
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text("Calc →", style = type.labelMedium, color = colours.primary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = formattedOut,
                        transitionSpec = {
                            (fadeIn(tween(170)) + slideInVertically(tween(190)) { it / 3 })
                                .togetherWith(fadeOut(tween(100)))
                        },
                        label = "Converted value",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { copyValue(formattedOut, "${toUnit.name} value") },
                    ) { value ->
                        Text(
                            value,
                            style = type.displaySmall.copy(
                                fontSize = when {
                                    compact && value.length > 12 -> 24.sp
                                    compact -> 30.sp
                                    value.length > 14 -> 28.sp
                                    value.length > 10 -> 34.sp
                                    else -> 38.sp
                                },
                                fontWeight = FontWeight(520),
                                fontFeatureSettings = "tnum",
                            ),
                            color = colours.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Frameless airy All units list directly over the atmosphere
            item(key = "all-units-header") {
                Text(
                    "All ${category.name.lowercase(Locale.CANADA)} units",
                    style = type.labelMedium,
                    color = colours.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp).semantics { heading() },
                )
            }
            items(allConversions, key = { "${category.id}-${it.first.id}" }) { (unit, value) ->
                val fmt = MathEngine.formatDouble(value, precision = precision, grouping = groupingEnabled)
                val rowInteraction = remember { MutableInteractionSource() }
                val rowPressed by rowInteraction.collectIsPressedAsState()
                val rowScale by animateFloatAsState(
                    if (rowPressed) 0.975f else 1f,
                    spring(dampingRatio = 0.74f, stiffness = 460f),
                    label = "Unit row scale",
                )
                Column(Modifier.animateItem()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .graphicsLayer {
                                scaleX = rowScale
                                scaleY = rowScale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(interactionSource = rowInteraction, indication = null) {
                                copyValue("$fmt ${unit.symbol}", unit.name)
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(unit.name, style = type.bodyMedium, color = colours.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(unit.symbol, style = type.labelMedium, color = colours.onSurfaceVariant)
                        }
                        AnimatedContent(
                            targetState = fmt,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(90)) },
                            label = "Unit row value",
                        ) { text ->
                            Text(
                                text,
                                style = type.bodyLarge.copy(
                                    fontWeight = FontWeight(if (unit.id == toUnit.id) 620 else 440),
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (unit.id == toUnit.id) colours.primary else colours.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.24f), modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun UnitDropdownPill(unit: UnitDef, onClick: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(
        Modifier.clip(GlassPill)
            .background(colours.onSurface.copy(alpha = 0.07f))
            .clickable(role = Role.DropdownList, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AnimatedContent(
            targetState = "${unit.name} (${unit.symbol})",
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
            label = "Unit label",
        ) { lbl ->
            Text(
                lbl,
                style = type.labelMedium.copy(fontSize = 13.sp),
                color = colours.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("▾", style = type.labelMedium, color = colours.primary)
    }
}

@Composable
private fun SummaryRow(label: String, value: String, emphasize: Boolean = false) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = if (emphasize) type.bodyLarge.copy(fontWeight = FontWeight(600)) else type.bodyMedium,
            color = if (emphasize) colours.onBackground else colours.onSurfaceVariant,
        )
        AnimatedContent(
            targetState = value,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(90)) },
            label = "Summary value",
        ) { v ->
            Text(
                v,
                style = if (emphasize) type.titleMedium.copy(fontFeatureSettings = "tnum") else type.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = if (emphasize) colours.primary else colours.onSurface,
            )
        }
    }
}
