package dev.glisscalc

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import dev.gliss.ui.AppearancePreferences
import dev.gliss.ui.GlissTheme
import dev.glisscalc.calc.CalcHistoryEntry
import dev.glisscalc.calc.CalcHistoryStore
import dev.glisscalc.calc.CalcPreferences
import dev.glisscalc.calc.GraphFunction
import dev.glisscalc.ui.CalcHome
import java.math.BigDecimal
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appearancePrefs = AppearancePreferences(this)
        val calcPrefs = CalcPreferences(this)
        val historyStore = CalcHistoryStore(this)
        val demoMode = BuildConfig.DEMO_ALLOWED && intent?.getBooleanExtra("demo", false) == true

        setContent {
            var wallpaperAccent by remember { mutableStateOf(appearancePrefs.isWallpaperAccentEnabled()) }
            var glassAppearance by remember { mutableStateOf(appearancePrefs.glassAppearance()) }
            var angleUnit by remember { mutableStateOf(calcPrefs.angleUnit()) }
            var precision by remember { mutableIntStateOf(calcPrefs.precision()) }
            var groupingEnabled by remember { mutableStateOf(calcPrefs.groupingEnabled()) }
            var hapticsEnabled by remember { mutableStateOf(calcPrefs.hapticsEnabled()) }
            var keepScreenOnGraph by remember { mutableStateOf(calcPrefs.keepScreenOnGraph()) }
            var memoryValue by remember { mutableStateOf(if (demoMode) BigDecimal.ZERO else calcPrefs.memoryValue()) }
            var lastAnswer by remember { mutableStateOf(if (demoMode) BigDecimal("280.24") else calcPrefs.lastAnswer()) }
            var history by remember {
                mutableStateOf(
                    if (demoMode) CalcHistoryStore.demoEntries() else historyStore.load(),
                )
            }
            var graphFunctions by remember {
                mutableStateOf(
                    listOf(
                        GraphFunction("g1", "sin(x)", colourIndex = 0, visible = true),
                        GraphFunction("g2", "0.25*x^2 - 2", colourIndex = 1, visible = true),
                    ),
                )
            }
            var keepAwakeNow by remember { mutableStateOf(false) }

            val view = LocalView.current
            DisposableEffect(keepAwakeNow) {
                view.keepScreenOn = keepAwakeNow
                if (keepAwakeNow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    view.keepScreenOn = false
                }
            }

            GlissTheme(wallpaperAccent = wallpaperAccent, glassAppearance = glassAppearance) {
                CalcHome(
                    demoMode = demoMode,
                    wallpaperAccent = wallpaperAccent,
                    onWallpaperAccentChange = { enabled ->
                        wallpaperAccent = enabled
                        if (!demoMode) appearancePrefs.setWallpaperAccentEnabled(enabled)
                    },
                    glassAppearance = glassAppearance,
                    onGlassAppearanceChange = { style ->
                        glassAppearance = style
                        if (!demoMode) appearancePrefs.setGlassAppearance(style)
                    },
                    angleUnit = angleUnit,
                    onAngleUnitChange = { unit ->
                        angleUnit = unit
                        if (!demoMode) calcPrefs.setAngleUnit(unit)
                    },
                    precision = precision,
                    onPrecisionChange = { p ->
                        precision = p
                        if (!demoMode) calcPrefs.setPrecision(p)
                    },
                    groupingEnabled = groupingEnabled,
                    onGroupingEnabledChange = { enabled ->
                        groupingEnabled = enabled
                        if (!demoMode) calcPrefs.setGroupingEnabled(enabled)
                    },
                    hapticsEnabled = hapticsEnabled,
                    onHapticsEnabledChange = { enabled ->
                        hapticsEnabled = enabled
                        if (!demoMode) calcPrefs.setHapticsEnabled(enabled)
                    },
                    keepScreenOnGraph = keepScreenOnGraph,
                    onKeepScreenOnGraphChange = { enabled ->
                        keepScreenOnGraph = enabled
                        if (!demoMode) calcPrefs.setKeepScreenOnGraph(enabled)
                    },
                    onKeepAwakeChanged = { keepAwakeNow = it },
                    memoryValue = memoryValue,
                    onMemoryValueChange = { value ->
                        memoryValue = value
                        if (!demoMode) calcPrefs.setMemoryValue(value)
                    },
                    lastAnswer = lastAnswer,
                    onLastAnswerChange = { value ->
                        lastAnswer = value
                        if (!demoMode) calcPrefs.setLastAnswer(value)
                    },
                    history = history,
                    onRecordHistory = { expr, result ->
                        val entry = CalcHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            expression = expr,
                            result = result,
                            timestampMs = System.currentTimeMillis(),
                            pinned = false,
                        )
                        val updated = listOf(entry) + history.filterNot { it.expression == expr && it.result == result && !it.pinned }
                        history = updated.take(200)
                        if (!demoMode) historyStore.save(history)
                    },
                    onTogglePinHistory = { id ->
                        history = history.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
                        if (!demoMode) historyStore.save(history)
                    },
                    onDeleteHistory = { id ->
                        history = history.filterNot { it.id == id }
                        if (!demoMode) historyStore.save(history)
                    },
                    onClearHistory = {
                        history = history.filter { it.pinned }
                        if (!demoMode) historyStore.save(history)
                    },
                    onClearAllHistory = {
                        history = emptyList()
                        if (!demoMode) historyStore.save(history)
                    },
                    graphFunctions = graphFunctions,
                    onGraphFunctionsChange = { graphFunctions = it },
                    onOpenLink = { url -> openExternalUrl(url) },
                )
            }
        }
    }

    private fun openExternalUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            // Ignore when no browser is installed.
        }
    }
}
