package dev.glisscalc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.gliss.ui.Atmosphere
import dev.gliss.ui.BottomDockScrim
import dev.gliss.ui.DockTabItem
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPill
import dev.gliss.ui.LiquidDock
import dev.gliss.ui.SettingsLink
import dev.gliss.ui.SettingsSectionCard
import dev.gliss.ui.SettingsSwitchRow
import dev.gliss.ui.SettingsTabLayout
import dev.gliss.ui.Symbol
import dev.gliss.ui.TopScrollScrim
import dev.glisscalc.BuildConfig
import dev.glisscalc.calc.AngleUnit
import dev.glisscalc.calc.CalcHistoryEntry
import dev.glisscalc.calc.GraphFunction
import dev.glisscalc.calc.MathConstants
import dev.glisscalc.calc.UnitConverter
import java.math.BigDecimal

private val CalcDockTabs = listOf(
    DockTabItem("calc", "Calc", "Calculator", Symbol.Calculator),
    DockTabItem("convert", "Convert", "Converter", Symbol.Converter),
    DockTabItem("graph", "Graph", "Graph", Symbol.Graph),
    DockTabItem("settings", "Settings", "Settings", Symbol.Settings),
)

private val CalcSourceLinks = listOf(
    SettingsLink("Source Code", "https://worktree.ca/charged/glisscalc"),
    SettingsLink("Source Code (Mirror)", "https://github.com/chargedcs/glisscalc"),
)

@Composable
internal fun CalcHome(
    demoMode: Boolean,
    wallpaperAccent: Boolean,
    onWallpaperAccentChange: (Boolean) -> Unit,
    glassAppearance: GlassAppearance,
    onGlassAppearanceChange: (GlassAppearance) -> Unit,
    angleUnit: AngleUnit,
    onAngleUnitChange: (AngleUnit) -> Unit,
    precision: Int,
    onPrecisionChange: (Int) -> Unit,
    groupingEnabled: Boolean,
    onGroupingEnabledChange: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsEnabledChange: (Boolean) -> Unit,
    keepScreenOnGraph: Boolean,
    onKeepScreenOnGraphChange: (Boolean) -> Unit,
    onKeepAwakeChanged: (Boolean) -> Unit,
    memoryValue: BigDecimal,
    onMemoryValueChange: (BigDecimal) -> Unit,
    lastAnswer: BigDecimal,
    onLastAnswerChange: (BigDecimal) -> Unit,
    history: List<CalcHistoryEntry>,
    onRecordHistory: (String, String) -> Unit,
    onTogglePinHistory: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearAllHistory: () -> Unit,
    graphFunctions: List<GraphFunction>,
    onGraphFunctionsChange: (List<GraphFunction>) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp < 360 || configuration.fontScale >= 1.35f
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val baseTop = topInset + 14.dp
    val isDark = colours.background.luminance() < 0.5f

    var selectedTab by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    val searchState = remember { TextFieldState() }
    val query = searchState.text.toString()
    var historyOpen by remember { mutableStateOf(false) }
    var expression by remember { mutableStateOf(if (demoMode) "sin(30) + cos(60) × 4" else "") }

    // Converter state hoisted so Search can jump straight to a unit
    var convCategoryId by remember { mutableStateOf("length") }
    var convFromId by remember { mutableStateOf("km") }
    var convToId by remember { mutableStateOf("mi") }

    val convertScroll = rememberLazyListState()
    val graphScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()

    LaunchedEffect(selectedTab, keepScreenOnGraph) {
        onKeepAwakeChanged(selectedTab == 2 && keepScreenOnGraph)
    }

    val scrimAlpha by remember {
        derivedStateOf {
            val state = when (selectedTab) {
                1 -> convertScroll
                2 -> graphScroll
                3 -> settingsScroll
                else -> return@derivedStateOf 0f
            }
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / 96f).coerceIn(0f, 1f)
        }
    }

    val backdropHaze = rememberHazeState()
    val backdropInput = remember(backdropHaze) {
        HazeInput.Sources(state = backdropHaze, retention = HazeSourceRetention.ClearWhenUnavailable)
    }

    BackHandler(enabled = historyOpen || searching || selectedTab != 0) {
        when {
            historyOpen -> historyOpen = false
            searching -> {
                searching = false
                searchState.clearText()
            }
            else -> selectedTab = 0
        }
    }

    val motion = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    Box(Modifier.fillMaxSize().background(colours.background)) {
        // Dedicated sibling Haze source so LiquidDock and GlassSegmentedTabs never capture themselves
        Atmosphere(Modifier.fillMaxSize().hazeSource(backdropHaze))

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState > initialState
                (fadeIn(tween(180, easing = motion)) + slideInHorizontally(tween(240, easing = motion)) { if (forward) it / 8 else -it / 8 })
                    .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { if (forward) -it / 10 else it / 10 })
            },
            label = "Glisscalc tab",
            modifier = Modifier.fillMaxSize(),
        ) { tab ->
            when (tab) {
                0 -> CalculatorTab(
                    backdropInput = backdropInput,
                    expression = expression,
                    onExpressionChange = { expression = it },
                    angleUnit = angleUnit,
                    onCycleAngleUnit = {
                        val all = AngleUnit.entries
                        onAngleUnitChange(all[(all.indexOf(angleUnit) + 1) % all.size])
                    },
                    precision = precision,
                    groupingEnabled = groupingEnabled,
                    hapticsEnabled = hapticsEnabled,
                    memoryValue = memoryValue,
                    onMemoryValueChange = onMemoryValueChange,
                    lastAnswer = lastAnswer,
                    onLastAnswerChange = onLastAnswerChange,
                    history = history,
                    onRecordHistory = onRecordHistory,
                    onOpenHistory = { historyOpen = true },
                    compact = compact,
                    topPadding = baseTop,
                )
                1 -> ConverterTab(
                    selectedCategoryId = convCategoryId,
                    onSelectCategoryId = { id ->
                        convCategoryId = id
                        if (id != "tip_split") {
                            val cat = UnitConverter.categoryById(id)
                            convFromId = cat.defaultFromId
                            convToId = cat.defaultToId
                        }
                    },
                    fromUnitId = convFromId,
                    onSelectFromUnitId = { convFromId = it },
                    toUnitId = convToId,
                    onSelectToUnitId = { convToId = it },
                    precision = precision,
                    groupingEnabled = groupingEnabled,
                    hapticsEnabled = hapticsEnabled,
                    compact = compact,
                    topPadding = baseTop,
                    onUseInCalc = { value ->
                        expression = value
                        selectedTab = 0
                    },
                    listState = convertScroll,
                )
                2 -> GraphTab(
                    functions = graphFunctions,
                    onFunctionsChange = onGraphFunctionsChange,
                    angleUnit = angleUnit,
                    hapticsEnabled = hapticsEnabled,
                    compact = compact,
                    topPadding = baseTop,
                    listState = graphScroll,
                )
                3 -> SettingsTabLayout(
                    appName = "Glisscalc",
                    versionName = BuildConfig.VERSION_NAME,
                    defaultThemeLabel = "Glisscalc green",
                    aboutDescription = "Part of Glissuite. Glisscalc’s original code is dedicated to the public domain under the Unlicense. Third-party notices are included in this app.",
                    sourceLinks = CalcSourceLinks,
                    wallpaperAccent = wallpaperAccent,
                    onWallpaperAccentChange = onWallpaperAccentChange,
                    glassAppearance = glassAppearance,
                    onGlassAppearanceChange = onGlassAppearanceChange,
                    onOpenLink = onOpenLink,
                    topPadding = baseTop,
                    showContactsSection = false,
                    listState = settingsScroll,
                    extraSections = {
                        item(key = "settings-calculator") {
                            SettingsSectionCard {
                                Text(
                                    "Calculator",
                                    Modifier.semantics { heading() },
                                    color = colours.onSurfaceVariant,
                                    style = type.labelMedium,
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("Angle unit", color = colours.onSurface, style = type.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AngleUnit.entries.forEach { u ->
                                        AnimatedSettingPill(label = u.label, selected = u == angleUnit) {
                                            onAngleUnitChange(u)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Significant digits", color = colours.onSurface, style = type.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "Auto", 6 to "6", 10 to "10", 15 to "15").forEach { (p, label) ->
                                        AnimatedSettingPill(label = label, selected = precision == p) {
                                            onPrecisionChange(p)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                SettingsSwitchRow("Thousands separator", groupingEnabled, onGroupingEnabledChange)
                                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                SettingsSwitchRow("Keypad haptics", hapticsEnabled, onHapticsEnabledChange)
                                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                SettingsSwitchRow("Keep screen on while graphing", keepScreenOnGraph, onKeepScreenOnGraphChange)
                                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(role = Role.Button, onClick = onClearAllHistory)
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Clear calculation history", style = type.bodyLarge, color = colours.onSurface)
                                    Text("${history.size} saved", style = type.labelMedium, color = colours.onSurfaceVariant)
                                }
                            }
                        }
                    },
                )
            }
        }

        // Universal Search Overlay (History, Constants, Units)
        AnimatedVisibility(
            visible = searching,
            enter = fadeIn(tween(170)) + slideInVertically(tween(220, easing = motion)) { it / 16 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(160)) { it / 18 },
        ) {
            SearchOverlay(
                query = query,
                history = history,
                topPadding = baseTop,
                isDark = isDark,
                onSelectHistory = { entry ->
                    expression = entry.expression
                    selectedTab = 0
                    searching = false
                    searchState.clearText()
                },
                onSelectConstant = { insert ->
                    expression += insert
                    selectedTab = 0
                    searching = false
                    searchState.clearText()
                },
                onSelectUnit = { catId, unitId ->
                    convCategoryId = catId
                    convFromId = unitId
                    val cat = UnitConverter.categoryById(catId)
                    convToId = cat.units.firstOrNull { it.id != unitId }?.id ?: cat.defaultToId
                    selectedTab = 1
                    searching = false
                    searchState.clearText()
                },
            )
        }

        TopScrollScrim(topInset = topInset, alpha = if (searching) 1f else scrimAlpha, modifier = Modifier.align(Alignment.TopCenter))
        // Extra opaque bottom fade in light mode so scrolled rows never bleed under the floating dock
        if (!isDark && selectedTab in 1..3 && !searching) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.28f to colours.background.copy(alpha = 0.88f),
                            0.48f to colours.background.copy(alpha = 0.99f),
                            1.0f to colours.background,
                        ),
                    ),
            )
        }
        BottomDockScrim(searching = searching, modifier = Modifier.align(Alignment.BottomCenter))

        LiquidDock(
            input = backdropInput,
            tabs = CalcDockTabs,
            selectedIndex = selectedTab,
            searching = searching,
            queryState = searchState,
            searchHint = "Search history, constants, units",
            searchPlaceholder = "Search history, constants, units",
            compact = compact,
            active = !historyOpen,
            onSelectIndex = { idx ->
                selectedTab = idx
                searching = false
            },
            onStartSearch = { searching = true },
            onCloseSearch = { searching = false },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )

        AnimatedVisibility(
            visible = historyOpen,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.95f, animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 400f)) { it / 12 },
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.96f, animationSpec = tween(130)) + slideOutVertically(tween(150)) { it / 14 },
        ) {
            HistoryOverlaySheet(
                history = history,
                onDismiss = { historyOpen = false },
                onLoadExpression = { expr ->
                    expression = expr
                    historyOpen = false
                },
                onInsertResult = { res ->
                    expression += res
                    historyOpen = false
                },
                onTogglePin = onTogglePinHistory,
                onDelete = onDeleteHistory,
                onClearAll = onClearAllHistory,
            )
        }
    }
}

@Composable
private fun AnimatedSettingPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "Setting pill scale",
    )
    val bg by animateColorAsState(
        if (selected) colours.primary else colours.onSurface.copy(alpha = 0.08f),
        tween(180),
        label = "Setting pill bg",
    )
    val fg by animateColorAsState(
        if (selected) colours.onPrimary else colours.onSurface,
        tween(180),
        label = "Setting pill fg",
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
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
private fun SearchOverlay(
    query: String,
    history: List<CalcHistoryEntry>,
    topPadding: androidx.compose.ui.unit.Dp,
    isDark: Boolean,
    onSelectHistory: (CalcHistoryEntry) -> Unit,
    onSelectConstant: (String) -> Unit,
    onSelectUnit: (String, String) -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val q = query.trim().lowercase()

    val matchedHistory = remember(history, q) {
        if (q.isEmpty()) history.take(4)
        else history.filter { it.expression.lowercase().contains(q) || it.result.lowercase().contains(q) }.take(8)
    }
    val matchedConstants = remember(q) {
        if (q.isEmpty()) MathConstants.all.take(5)
        else MathConstants.all.filter {
            it.name.lowercase().contains(q) || it.symbol.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }
    val matchedUnits = remember(q) {
        if (q.isEmpty()) emptyList() else UnitConverter.searchUnits(q)
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(colours.background.copy(alpha = if (isDark) 0.94f else 0.96f))
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topPadding, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "search-title") {
            Text(
                "Search",
                style = type.displaySmall,
                color = colours.onBackground,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp).semantics { heading() },
            )
        }
        if (matchedHistory.isNotEmpty()) {
            item(key = "search-history-hdr") {
                Text("History", style = type.labelMedium, color = colours.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
            }
            items(matchedHistory, key = { "h-${it.id}" }) { entry ->
                SearchRowCard(
                    title = entry.expression,
                    subtitle = "= ${entry.result}",
                    accent = colours.primary,
                    modifier = Modifier.animateItem(),
                    onClick = { onSelectHistory(entry) },
                )
            }
        }
        if (matchedConstants.isNotEmpty()) {
            item(key = "search-const-hdr") {
                Text("Constants", style = type.labelMedium, color = colours.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
            }
            items(matchedConstants, key = { "c-${it.symbol}" }) { c ->
                SearchRowCard(
                    title = "${c.symbol}  ${c.name}",
                    subtitle = "${c.valueText} · ${c.description}",
                    accent = colours.primary,
                    modifier = Modifier.animateItem(),
                    onClick = { onSelectConstant(c.insertText) },
                )
            }
        }
        if (matchedUnits.isNotEmpty()) {
            item(key = "search-units-hdr") {
                Text("Units", style = type.labelMedium, color = colours.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
            }
            items(matchedUnits, key = { "u-${it.category.id}-${it.unit.id}" }) { m ->
                SearchRowCard(
                    title = "${m.unit.name} (${m.unit.symbol})",
                    subtitle = m.category.name,
                    accent = colours.primary,
                    modifier = Modifier.animateItem(),
                    onClick = { onSelectUnit(m.category.id, m.unit.id) },
                )
            }
        }
        if (matchedHistory.isEmpty() && matchedConstants.isEmpty() && matchedUnits.isEmpty()) {
            item(key = "search-empty") {
                Text(
                    "No matches for “$query”",
                    style = type.bodyMedium,
                    color = colours.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchRowCard(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.975f else 1f,
        spring(dampingRatio = 0.74f, stiffness = 460f),
        label = "Search row scale",
    )
    Column(
        modifier.fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(colours.surface.copy(alpha = 0.56f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(title, style = type.bodyLarge, color = colours.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = type.labelMedium.copy(fontFeatureSettings = "tnum"), color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
