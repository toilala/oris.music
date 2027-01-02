package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.CustomPresets
import com.orismusic.client.settings.CustomSettings
import com.orismusic.client.settings.CustomValues
import com.orismusic.client.settings.SurfaceStyle
import com.orismusic.client.ui.components.GlassNavBar
import com.orismusic.client.ui.components.SettingsPageHeader
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisIcons
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The customization, in one place: the style the app wears, and every value behind it.
 *
 * Nothing here is stored as it is touched. The screen keeps a draft of the look and draws it, so
 * the bar at the top is the real bar over the page's own colour with the values as they are being
 * changed; the app itself only takes them when Apply is pressed, and Undo puts the last look back.
 * Leaving with changes still in the draft asks first. The ranges and the defaults are the ones
 * southstar21-patches' glass look uses, so a value means here what it means there.
 */
@Composable
fun CustomizationScreen(onBack: () -> Unit) {
    val applied = CustomSettings.values
    var draft by remember { mutableStateOf(applied) }
    var stageTab by remember { mutableIntStateOf(0) }
    var naming by remember { mutableStateOf(false) }
    var askingToLeave by remember { mutableStateOf(false) }
    // The comparison: the look the app wears on the left of the line, the draft on the right.
    var comparing by remember { mutableStateOf(false) }
    var split by remember { mutableFloatStateOf(0.5f) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val changed = draft != applied
    val v = draft
    val edit: ((CustomValues) -> CustomValues) -> Unit = { update -> draft = update(draft) }
    val tabs = listOf("Home", "Search", "Library")
    val marks = listOf(OrisIcons.Home, OrisIcons.Search, Icons.Rounded.LibraryMusic)

    val applyLook: () -> Unit = {
        val before = applied
        CustomSettings.set { draft }
        scope.launch {
            val answer = snackbar.showSnackbar(
                message = "Applied",
                actionLabel = "Undo",
                withDismissAction = false,
                duration = SnackbarDuration.Short,
            )
            if (answer == SnackbarResult.ActionPerformed) {
                CustomSettings.set { before }
                draft = before
            }
        }
        Unit
    }
    val discardLook: () -> Unit = {
        draft = applied
        comparing = false
    }
    // Nothing to compare once the draft is the app's own look.
    LaunchedEffect(changed) { if (!changed) comparing = false }

    // Leaving with an unapplied draft asks which way to leave, the way their garage does.
    BackHandler(enabled = changed) { askingToLeave = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SettingsPageHeader("Customization", onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (changed) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(onClick = discardLook, modifier = Modifier.weight(1f)) {
                            Text("Discard")
                        }
                        Button(onClick = applyLook, modifier = Modifier.weight(1f)) {
                            Text("Apply")
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The live stage. The real bar over the page's own colour, with the page's own glass
            // behind it, so the blur and the rim are the ones the app will draw, from the draft.
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(132.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .pointerInput(comparing) {
                        if (!comparing) return@pointerInput
                        // A drag anywhere on the stage moves the line; a tap still reaches the bar.
                        detectHorizontalDragGestures { change, _ ->
                            split = (change.position.x / size.width.toFloat()).coerceIn(0.03f, 0.97f)
                        }
                    },
            ) {
                val full = maxWidth
                if (comparing) {
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxHeight().width(full * split)
                            .clipToBounds(),
                    ) {
                        Box(Modifier.align(Alignment.BottomStart).width(full)) {
                            GlassNavBar(
                                count = tabs.size, selected = stageTab, label = { tabs[it] },
                                icon = { marks[it] }, onSelect = { stageTab = it },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                values = applied,
                            )
                        }
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).fillMaxHeight().width(full * (1f - split))
                            .clipToBounds(),
                    ) {
                        Box(Modifier.align(Alignment.BottomEnd).width(full)) {
                            GlassNavBar(
                                count = tabs.size, selected = stageTab, label = { tabs[it] },
                                icon = { marks[it] }, onSelect = { stageTab = it },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                values = draft,
                            )
                        }
                    }
                    Box(
                        Modifier.align(Alignment.CenterStart).offset(x = full * split - 1.dp)
                            .width(2.dp).fillMaxHeight()
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)),
                    )
                    Text(
                        "Before", modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Now", modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    GlassNavBar(
                        count = tabs.size,
                        selected = stageTab,
                        label = { tabs[it] },
                        icon = { marks[it] },
                        onSelect = { stageTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 4.dp),
                        values = draft,
                    )
                }
            }
            Text(
                if (changed) {
                    "This is the real bar, drawn with the values below. The app takes them when you press Apply."
                } else {
                    "This is the real bar, drawn by the app's own code with the values below. Tap it to try the selection."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (changed) {
                Surface(
                    onClick = { comparing = !comparing },
                    color = if (comparing) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        if (comparing) "Hide the comparison" else "Compare with the look the app wears",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            SettingsGroup("Presets") {
                // The built-ins are the styles themselves, then whatever was kept. Picking one
                // fills the draft with that whole look rather than patching the current one.
                val names = listOf("Plain", "Liquid Glass") + CustomPresets.saved.map { it.name }
                ChoiceRow(
                    "Look", names, currentPresetName(v),
                    { it }, icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.secondary,
                ) { picked ->
                    when (picked) {
                        "Plain" -> edit { it.copy(style = SurfaceStyle.Plain) }
                        "Liquid Glass" -> edit { it.copy(style = SurfaceStyle.LiquidGlass) }
                        else -> CustomPresets.saved.firstOrNull { it.name == picked }
                            ?.let { preset -> draft = preset.values }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                        .pressClickable({ naming = true }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.Add, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Save this look", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Keeps every value on this screen under a name of its own.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Save", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }

            SettingsGroup("Style") {
                ChoiceRow(
                    "Surface style", SurfaceStyle.offered, v.style, { it.label },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary,
                    detail = "What every bar, sheet and pill is made of.",
                ) { style -> edit { it.copy(style = style) } }
                ToggleRow(
                    "Lightweight glass",
                    "One blur and painted shading, without the full refraction. The calmer of the two.",
                    v.lightweight, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.secondary,
                ) { on -> edit { it.copy(lightweight = on) } }
            }

            SettingsGroup("Expressive") {
                // Material 3 Expressive's own surface: the toolbar and the shape behind the open tab.
                // These do nothing to the other styles, and the screen says so by being a group.
                ChoiceRow(
                    "Fill", listOf(0, 1, 2, 3), v.expressiveFill,
                    { listOf("Auto", "Soft", "Tinted", "Vivid")[it] },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.primary,
                    detail = "How much colour the bar itself carries.",
                ) { fill -> edit { it.copy(expressiveFill = fill) } }
                ChoiceRow(
                    "Shape", listOf(0, 1, 2, 3, 4, 5, 6), v.expressiveShape,
                    { listOf("Mix", "Cookie", "Flower", "Clover", "Sun", "Square", "Circle")[it] },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary,
                    detail = "The shape behind the open tab.",
                ) { shape -> edit { it.copy(expressiveShape = shape) } }
                ToggleRow(
                    "Spin", "The shape turns as it travels between the tabs.",
                    v.expressiveSpin, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.secondary,
                ) { on -> edit { it.copy(expressiveSpin = on) } }
                SliderRow("Roundness", v.expressiveCorners, CustomValues.RANGES.getValue("expressiveCorners"), "%") { n ->
                    edit { it.copy(expressiveCorners = n) }
                }
                SliderRow("Bar size", v.expressiveSize, CustomValues.RANGES.getValue("expressiveSize"), "%") { n ->
                    edit { it.copy(expressiveSize = n) }
                }
                SliderRow("Spacing", v.expressiveSpread, CustomValues.RANGES.getValue("expressiveSpread"), "%") { n ->
                    edit { it.copy(expressiveSpread = n) }
                }
                SliderRow("Icon size", v.expressiveIcons, CustomValues.RANGES.getValue("expressiveIcons"), "%") { n ->
                    edit { it.copy(expressiveIcons = n) }
                }
                SliderRow("Height above the edge", v.expressiveGap, CustomValues.RANGES.getValue("expressiveGap"), "dp") { n ->
                    edit { it.copy(expressiveGap = n) }
                }
                SliderRow("Shadow", v.expressiveShadow, CustomValues.RANGES.getValue("expressiveShadow"), "%") { n ->
                    edit { it.copy(expressiveShadow = n) }
                }
                SliderRow("Bounce", v.expressiveBounce, CustomValues.RANGES.getValue("expressiveBounce"), "%") { n ->
                    edit { it.copy(expressiveBounce = n) }
                }
                SliderRow("Speed", v.expressiveSpeed, CustomValues.RANGES.getValue("expressiveSpeed"), "%") { n ->
                    edit { it.copy(expressiveSpeed = n) }
                }
                SliderRow("Light", v.expressiveGlow, CustomValues.RANGES.getValue("expressiveGlow"), "%") { n ->
                    edit { it.copy(expressiveGlow = n) }
                }
            }

            SettingsGroup("Glass") {
                SliderRow("Blur", v.blurDp, CustomValues.RANGES.getValue("blurDp"), "dp") { n ->
                    edit { it.copy(blurDp = n) }
                }
                SliderRow("Tint strength", v.tintStrength, CustomValues.RANGES.getValue("tintStrength"), "%") { n ->
                    edit { it.copy(tintStrength = n) }
                }
                SliderRow("Refraction", v.refraction, CustomValues.RANGES.getValue("refraction"), "%") { n ->
                    edit { it.copy(refraction = n) }
                }
                SliderRow("Clear edges", v.clearEdges, CustomValues.RANGES.getValue("clearEdges"), "%") { n ->
                    edit { it.copy(clearEdges = n) }
                }
                SliderRow("Shadow", v.shadow, CustomValues.RANGES.getValue("shadow"), "%") { n ->
                    edit { it.copy(shadow = n) }
                }
                ToggleRow(
                    "Blur along the bottom",
                    "The page fades into the bar instead of stopping under it.",
                    v.bottomBlur, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.tertiary,
                ) { on -> edit { it.copy(bottomBlur = on) } }
            }

            SettingsGroup("Shape") {
                SliderRow("Height", v.barHeightDp, CustomValues.RANGES.getValue("barHeightDp"), "dp") { n ->
                    edit { it.copy(barHeightDp = n) }
                }
                SliderRow("Space at the sides", v.sideMarginDp, CustomValues.RANGES.getValue("sideMarginDp"), "dp") { n ->
                    edit { it.copy(sideMarginDp = n) }
                }
                SliderRow("Space below", v.bottomGapDp, CustomValues.RANGES.getValue("bottomGapDp"), "dp") { n ->
                    edit { it.copy(bottomGapDp = n) }
                }
                SliderRow("Roundness", v.roundness, CustomValues.RANGES.getValue("roundness"), "%") { n ->
                    edit { it.copy(roundness = n) }
                }
                SliderRow("Space at the ends", v.tabInsetDp, CustomValues.RANGES.getValue("tabInsetDp"), "dp") { n ->
                    edit { it.copy(tabInsetDp = n) }
                }
            }

            SettingsGroup("Selected tab") {
                ToggleRow(
                    "Liquid drop",
                    "The mark melts from one tab to the next, leaving a piece of itself behind.",
                    v.liquidDrop, icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary,
                ) { on -> edit { it.copy(liquidDrop = on) } }
                SliderRow("Shade", v.selectionShade, CustomValues.RANGES.getValue("selectionShade"), "%") { n ->
                    edit { it.copy(selectionShade = n) }
                }
                SliderRow("Extra width", v.selectionWidthDp, CustomValues.RANGES.getValue("selectionWidthDp"), "dp") { n ->
                    edit { it.copy(selectionWidthDp = n) }
                }
                SliderRow("Space above and below", v.selectionInsetDp, CustomValues.RANGES.getValue("selectionInsetDp"), "dp") { n ->
                    edit { it.copy(selectionInsetDp = n) }
                }
                SliderRow("Size while pressed", v.dropSize, CustomValues.RANGES.getValue("dropSize"), "%") { n ->
                    edit { it.copy(dropSize = n) }
                }
            }

            SettingsGroup("Mini player") {
                SliderRow("Song bar height", v.songHeightDp, CustomValues.RANGES.getValue("songHeightDp"), "dp") { n ->
                    edit { it.copy(songHeightDp = n) }
                }
                SliderRow("Song bar tint", v.songTint, CustomValues.RANGES.getValue("songTint"), "%") { n ->
                    edit { it.copy(songTint = n) }
                }
                ChoiceRow(
                    "Progress ring", listOf(0, 1, 2), v.progressRing,
                    { listOf("Red", "White", "Off")[it] },
                    icon = Icons.Rounded.PlayCircle, tint = MaterialTheme.colorScheme.secondary,
                ) { ring -> edit { it.copy(progressRing = ring) } }
            }

            SettingsGroup("Light and edges") {
                SliderRow("Shadow", v.shadow, CustomValues.RANGES.getValue("shadow"), "%") { n ->
                    edit { it.copy(shadow = n) }
                }
                SliderRow("Edge colours", v.edgeColors, CustomValues.RANGES.getValue("edgeColors"), "%") { n ->
                    edit { it.copy(edgeColors = n) }
                }
                SliderRow("Edge glow", v.edgeGlow, CustomValues.RANGES.getValue("edgeGlow"), "%") { n ->
                    edit { it.copy(edgeGlow = n) }
                }
            }

            SettingsGroup("Feedback") {
                ToggleRow(
                    "Vibrate on a new tab",
                    "A short tick as the mark lands.",
                    v.haptics, icon = Icons.Rounded.Vibration, tint = MaterialTheme.colorScheme.secondary,
                ) { on -> edit { it.copy(haptics = on) } }
            }

            SettingsGroup("Reset") {
                Row(
                    Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                        .pressClickable({ draft = CustomValues() }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.Refresh, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Reset customization", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Puts every value back to the one it shipped with, in the draft.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Reset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        if (naming) {
            var name by remember { mutableStateOf("") }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { naming = false },
                title = { Text("Save this look") },
                text = {
                    androidx.compose.material3.OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        singleLine = true, label = { Text("Name") },
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        CustomPresets.save(name, draft)
                        naming = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { naming = false }) { Text("Cancel") }
                },
            )
        }

        if (askingToLeave) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { askingToLeave = false },
                title = { Text("Apply your changes?") },
                text = { Text("The look below is not the one the app is wearing yet.") },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        askingToLeave = false
                        applyLook()
                        onBack()
                    }) { Text("Apply") }
                },
                dismissButton = {
                    Row {
                        androidx.compose.material3.TextButton(onClick = {
                            askingToLeave = false
                            discardLook()
                            onBack()
                        }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
                        androidx.compose.material3.TextButton(onClick = { askingToLeave = false }) {
                            Text("Keep editing")
                        }
                    }
                },
            )
        }
    }
}

/** The name of the look that matches these values exactly, when one does. */
private fun currentPresetName(v: CustomValues): String {
    if (v == CustomValues().copy(style = SurfaceStyle.Plain)) return "Plain"
    if (v == CustomValues()) return "Liquid Glass"
    return CustomPresets.saved.firstOrNull { it.values == v }?.name ?: "Custom"
}

/** One value, its range and its unit, with the number beside it so a setting reads as a value. */
@Composable
private fun SliderRow(title: String, value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                "$value$unit",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            // No steps: a track of tick marks reads as a ruler, and these are values, not a scale.
            steps = 0,
        )
    }
}
