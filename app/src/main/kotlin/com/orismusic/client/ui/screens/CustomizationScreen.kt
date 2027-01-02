package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.CustomSettings
import com.orismusic.client.settings.CustomValues
import com.orismusic.client.settings.SurfaceStyle
import com.orismusic.client.ui.components.GlassNavBar
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.SettingsPageHeader
import com.orismusic.client.ui.theme.OrisIcons
import kotlin.math.roundToInt

/**
 * The customization, in one place: the style the app wears, and every value behind it.
 *
 * The bar at the top is the real bar, drawn by the app's own code with the settings as they are,
 * over the page's own colour - so a change here shows itself immediately rather than after a
 * restart, and what is previewed is what the app draws. The ranges and the defaults are the ones
 * southstar21-patches' glass look uses, so a value means here what it means there.
 */
@Composable
fun CustomizationScreen(onBack: () -> Unit) {
    val v = CustomSettings.values
    var stageTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Home", "Search", "Library")
    val marks = listOf(OrisIcons.Home, OrisIcons.Search, Icons.Rounded.LibraryMusic)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SettingsPageHeader("Customization", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The live stage. The real bar over the page's own colour, with the page's own glass
            // behind it, so the blur and the rim are the ones the app will draw.
            Box(
                Modifier.fillMaxWidth().height(132.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.BottomCenter,
            ) {
                GlassNavBar(
                    count = tabs.size,
                    selected = stageTab,
                    label = { tabs[it] },
                    icon = { marks[it] },
                    onSelect = { stageTab = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
            }
            Text(
                "This is the real bar, drawn by the app's own code with the values below. Tap it to try the selection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SettingsGroup("Style") {
                ChoiceRow(
                    "Surface style", SurfaceStyle.offered, v.style, { it.label },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary,
                    detail = "What every bar, sheet and pill is made of.",
                ) { style -> CustomSettings.set { it.copy(style = style) } }
                ToggleRow(
                    "Lightweight glass",
                    "One blur and painted shading, without the full refraction. The calmer of the two.",
                    v.lightweight, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.secondary,
                ) { on -> CustomSettings.set { it.copy(lightweight = on) } }
            }

            SettingsGroup("Glass") {
                SliderRow("Blur", v.blurDp, CustomValues.RANGES.getValue("blurDp"), "dp") { n ->
                    CustomSettings.set { it.copy(blurDp = n) }
                }
                SliderRow("Tint strength", v.tintStrength, CustomValues.RANGES.getValue("tintStrength"), "%") { n ->
                    CustomSettings.set { it.copy(tintStrength = n) }
                }
                SliderRow("Refraction", v.refraction, CustomValues.RANGES.getValue("refraction"), "%") { n ->
                    CustomSettings.set { it.copy(refraction = n) }
                }
                SliderRow("Clear edges", v.clearEdges, CustomValues.RANGES.getValue("clearEdges"), "%") { n ->
                    CustomSettings.set { it.copy(clearEdges = n) }
                }
                SliderRow("Shadow", v.shadow, CustomValues.RANGES.getValue("shadow"), "%") { n ->
                    CustomSettings.set { it.copy(shadow = n) }
                }
                ToggleRow(
                    "Blur along the bottom",
                    "The page fades into the bar instead of stopping under it.",
                    v.bottomBlur, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.tertiary,
                ) { on -> CustomSettings.set { it.copy(bottomBlur = on) } }
            }

            SettingsGroup("Shape") {
                SliderRow("Height", v.barHeightDp, CustomValues.RANGES.getValue("barHeightDp"), "dp") { n ->
                    CustomSettings.set { it.copy(barHeightDp = n) }
                }
                SliderRow("Space at the sides", v.sideMarginDp, CustomValues.RANGES.getValue("sideMarginDp"), "dp") { n ->
                    CustomSettings.set { it.copy(sideMarginDp = n) }
                }
                SliderRow("Space below", v.bottomGapDp, CustomValues.RANGES.getValue("bottomGapDp"), "dp") { n ->
                    CustomSettings.set { it.copy(bottomGapDp = n) }
                }
                SliderRow("Roundness", v.roundness, CustomValues.RANGES.getValue("roundness"), "%") { n ->
                    CustomSettings.set { it.copy(roundness = n) }
                }
                SliderRow("Space at the ends", v.tabInsetDp, CustomValues.RANGES.getValue("tabInsetDp"), "dp") { n ->
                    CustomSettings.set { it.copy(tabInsetDp = n) }
                }
            }

            SettingsGroup("Selected tab") {
                ToggleRow(
                    "Liquid drop",
                    "The mark melts from one tab to the next, leaving a piece of itself behind.",
                    v.liquidDrop, icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary,
                ) { on -> CustomSettings.set { it.copy(liquidDrop = on) } }
                SliderRow("Shade", v.selectionShade, CustomValues.RANGES.getValue("selectionShade"), "%") { n ->
                    CustomSettings.set { it.copy(selectionShade = n) }
                }
                SliderRow("Extra width", v.selectionWidthDp, CustomValues.RANGES.getValue("selectionWidthDp"), "dp") { n ->
                    CustomSettings.set { it.copy(selectionWidthDp = n) }
                }
                SliderRow("Space above and below", v.selectionInsetDp, CustomValues.RANGES.getValue("selectionInsetDp"), "dp") { n ->
                    CustomSettings.set { it.copy(selectionInsetDp = n) }
                }
                SliderRow("Size while pressed", v.dropSize, CustomValues.RANGES.getValue("dropSize"), "%") { n ->
                    CustomSettings.set { it.copy(dropSize = n) }
                }
            }

            SettingsGroup("Mini player") {
                SliderRow("Song bar height", v.songHeightDp, CustomValues.RANGES.getValue("songHeightDp"), "dp") { n ->
                    CustomSettings.set { it.copy(songHeightDp = n) }
                }
                SliderRow("Song bar tint", v.songTint, CustomValues.RANGES.getValue("songTint"), "%") { n ->
                    CustomSettings.set { it.copy(songTint = n) }
                }
                ChoiceRow(
                    "Progress ring", listOf(0, 1, 2), v.progressRing,
                    { listOf("Red", "White", "Off")[it] },
                    icon = Icons.Rounded.PlayCircle, tint = MaterialTheme.colorScheme.secondary,
                ) { ring -> CustomSettings.set { it.copy(progressRing = ring) } }
            }

            SettingsGroup("Light and edges") {
                SliderRow("Shadow", v.shadow, CustomValues.RANGES.getValue("shadow"), "%") { n ->
                    CustomSettings.set { it.copy(shadow = n) }
                }
                SliderRow("Edge colours", v.edgeColors, CustomValues.RANGES.getValue("edgeColors"), "%") { n ->
                    CustomSettings.set { it.copy(edgeColors = n) }
                }
                SliderRow("Edge glow", v.edgeGlow, CustomValues.RANGES.getValue("edgeGlow"), "%") { n ->
                    CustomSettings.set { it.copy(edgeGlow = n) }
                }
            }

            SettingsGroup("Feedback") {
                ToggleRow(
                    "Vibrate on a new tab",
                    "A short tick as the mark lands.",
                    v.haptics, icon = Icons.Rounded.Vibration, tint = MaterialTheme.colorScheme.secondary,
                ) { on -> CustomSettings.set { it.copy(haptics = on) } }
            }

            SettingsGroup("Reset") {
                Row(
                    Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                        .pressClickable({ CustomSettings.reset() }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.Refresh, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Reset customization", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Puts every value back to the one it shipped with.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Reset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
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
