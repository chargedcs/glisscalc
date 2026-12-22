package dev.glisscalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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

    fun copyValue(text: String, label: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copiedBanner = "Copied $text"
    }

    val panelBg = if (isFrosted) {
        colours.surface.copy(alpha = if (isDark) 0.72f else 0.80f)
    } else {
        colours.surface.copy(alpha = if (isDark) 0.52f else 0.66f)
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
            colours.primary.copy(alpha = if (isDark) 0.20f else 0.16f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.34f),
        ),
    )

    val chipItems = remember {
        UnitConverter.categories.map { it.id to it.name } + (TIP_SPLIT_ID to "Tip & Split")
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topPadding, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "convert-header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Convert",
                    style = type.displaySmall,
                    color = colours.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                if (copiedBanner != null) {
                    Box(
                        Modifier.clip(GlassPill)
                            .background(colours.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(copiedBanner!!, style = type.labelMedium, color = colours.primary, maxLines = 1)
                    }
                }
            }
        }

        item(key = "convert-categories") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(chipItems, key = { it.first }) { (id, label) ->
                    val selected = id == selectedCategoryId
                    Box(
                        Modifier
                            .clip(GlassPill)
                            .background(
                                if (selected) colours.primary.copy(alpha = if (isDark) 0.24f else 0.18f)
                                else panelBg,
                            )
                            .border(
                                width = if (selected) 1.1.dp else 0.8.dp,
                                color = if (selected) colours.primary.copy(alpha = 0.65f)
                                else colours.outlineVariant.copy(alpha = 0.48f),
                                shape = GlassPill,
                            )
                            .clickable(role = Role.Tab) {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                copiedBanner = null
                                onSelectCategoryId(id)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            label,
                            style = type.labelMedium.copy(fontSize = 13.sp),
                            color = if (selected) colours.primary else colours.onSurface,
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

            item(key = "tip-bill") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(panelBg)
                        .border(1.dp, rimBrush, RoundedCornerShape(26.dp))
                        .padding(18.dp),
                ) {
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
                            fontSize = if (compact) 30.sp else 36.sp,
                            color = colours.onBackground,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$ ", style = type.headlineSmall, color = colours.primary)
                                Box(Modifier.weight(1f)) {
                                    if (inputText.isEmpty()) {
                                        Text("0.00", style = type.displaySmall.copy(fontSize = if (compact) 30.sp else 36.sp), color = colours.onSurfaceVariant.copy(alpha = 0.45f))
                                    }
                                    inner()
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Tip percentage", style = type.labelMedium, color = colours.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(10.0, 15.0, 18.0, 20.0, 25.0).forEach { pct ->
                            val selected = tipPercent == pct
                            Box(
                                Modifier.clip(GlassPill)
                                    .background(if (selected) colours.primary else colours.onSurface.copy(alpha = 0.08f))
                                    .clickable {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tipPercent = pct
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    "${pct.toInt()}%",
                                    style = type.labelMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                                    color = if (selected) colours.onPrimary else colours.onSurface,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Split between", style = type.bodyLarge, color = colours.onSurface)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(colours.onSurface.copy(alpha = 0.10f))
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
                            Text(
                                "$people",
                                style = type.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                color = colours.onBackground,
                                modifier = Modifier.semantics { contentDescription = "$people people" },
                            )
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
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
                }
            }

            item(key = "tip-summary") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colours.primary.copy(alpha = if (isDark) 0.22f else 0.16f),
                                    panelBg,
                                ),
                            ),
                        )
                        .border(1.dp, rimBrush, RoundedCornerShape(26.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Per person", style = type.labelMedium, color = colours.primary)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "$${fmtMoney(split.perPersonTotal)}",
                            style = type.displaySmall.copy(
                                fontSize = if (compact) 32.sp else 40.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colours.onBackground,
                        )
                        MiniGlassAction(label = "Copy") { copyValue(fmtMoney(split.perPersonTotal), "Per person") }
                    }
                    HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.45f))
                    SummaryRow("Tip per person", "$${fmtMoney(split.perPersonTip)}")
                    SummaryRow("Total tip (${tipPercent.toInt()}%)", "$${fmtMoney(split.tipAmount)}")
                    SummaryRow("Grand total", "$${fmtMoney(split.totalAmount)}", emphasize = true)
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

            item(key = "unit-cards") {
                Box(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // FROM card
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(panelBg)
                                .border(1.dp, rimBrush, RoundedCornerShape(26.dp))
                                .padding(18.dp),
                        ) {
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
                                    fontSize = if (compact) 30.sp else 36.sp,
                                    fontWeight = FontWeight(520),
                                    color = colours.onBackground,
                                    fontFeatureSettings = "tnum",
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    Box {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                "0",
                                                style = type.displaySmall.copy(fontSize = if (compact) 30.sp else 36.sp),
                                                color = colours.onSurfaceVariant.copy(alpha = 0.45f),
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }

                        // TO card
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            colours.primary.copy(alpha = if (isDark) 0.14f else 0.10f),
                                            panelBg,
                                        ),
                                    ),
                                )
                                .border(1.dp, rimBrush, RoundedCornerShape(26.dp))
                                .padding(18.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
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
                            Spacer(Modifier.height(10.dp))
                            Text(
                                formattedOut,
                                style = type.displaySmall.copy(
                                    fontSize = if (compact) 28.sp else 34.sp,
                                    fontWeight = FontWeight(560),
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colours.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniGlassAction(label = "Copy") {
                                    copyValue(formattedOut, "${toUnit.name} value")
                                }
                                MiniGlassAction(label = "Use in Calc") {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUseInCalc(formattedOut.replace(",", ""))
                                }
                            }
                        }
                    }

                    // Floating swap orb between cards
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-18).dp, y = (-6).dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colours.primary)
                            .border(2.dp, colours.background, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val prevFrom = fromUnit.id
                                    onSelectFromUnitId(toUnit.id)
                                    onSelectToUnitId(prevFrom)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(Symbol.Swap, "Swap units", colours.onPrimary, size = 20.dp)
                    }
                }
            }

            item(key = "all-units-card") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(0.9.dp, rimBrush, RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(
                        "All ${category.name.lowercase(Locale.CANADA)} units",
                        style = type.labelMedium,
                        color = colours.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
                    )
                    allConversions.forEachIndexed { idx, (unit, value) ->
                        val fmt = MathEngine.formatDouble(value, precision = precision, grouping = groupingEnabled)
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    copyValue("$fmt ${unit.symbol}", unit.name)
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(unit.name, style = type.bodyMedium, color = colours.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(unit.symbol, style = type.labelMedium, color = colours.onSurfaceVariant)
                            }
                            Text(
                                fmt,
                                style = type.bodyLarge.copy(
                                    fontWeight = FontWeight(if (unit.id == toUnit.id) 640 else 480),
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (unit.id == toUnit.id) colours.primary else colours.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (idx < allConversions.lastIndex) {
                            HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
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
            .background(colours.onSurface.copy(alpha = 0.09f))
            .clickable(role = Role.DropdownList, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "${unit.name} (${unit.symbol})",
            style = type.labelMedium.copy(fontSize = 13.sp),
            color = colours.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text("▾", style = type.labelMedium, color = colours.primary)
    }
}

@Composable
private fun MiniGlassAction(label: String, onClick: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Box(
        Modifier.clip(GlassPill)
            .background(colours.onSurface.copy(alpha = 0.09f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, style = type.labelMedium, color = colours.primary, maxLines = 1)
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
        Text(
            value,
            style = if (emphasize) type.titleMedium.copy(fontFeatureSettings = "tnum") else type.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = if (emphasize) colours.primary else colours.onSurface,
        )
    }
}
