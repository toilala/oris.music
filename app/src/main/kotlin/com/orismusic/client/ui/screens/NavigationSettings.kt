package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.NavAccent
import com.orismusic.client.settings.NavEffect
import com.orismusic.client.settings.NavLift
import com.orismusic.client.settings.NavSettings
import com.orismusic.client.settings.NavSize
import com.orismusic.client.settings.NavStyle
import com.orismusic.client.settings.NavWidth
import com.orismusic.client.ui.components.OrisDock
import com.orismusic.client.ui.components.pressClickable

/** Everything about the bottom bar in one place. A live bar at the top shows each change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationSettings(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var previewTab by remember { mutableIntStateOf(0) }
    val names = listOf("Home", "Search", "Library")
    val icons = listOf(com.orismusic.client.ui.theme.OrisIcons.Home, com.orismusic.client.ui.theme.OrisIcons.Search, Icons.Rounded.LibraryMusic)
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Tabs & mini player", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                OrisDock(3, previewTab, { names[it] }, { icons[it] }, { previewTab = it; })
            }
            Text("Tap the bar above to try it. Changes apply to the whole app straight away.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsGroup("Bar") {
                ChoiceRow("Selection effect", NavEffect.entries, NavSettings.effect, { it.label },
                    icon = Icons.Rounded.AutoAwesome, tint = MaterialTheme.colorScheme.secondary) { NavSettings.effect = it; NavSettings.save() }
                ChoiceRow("Bar style", NavStyle.entries, NavSettings.style, { it.label },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary) { NavSettings.style = it; NavSettings.save() }
                ChoiceRow("Accent", NavAccent.entries, NavSettings.accent, { it.label },
                    icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.secondary) { NavSettings.accent = it; NavSettings.save() }
                ChoiceRow("Icon size", NavSize.entries, NavSettings.size, { it.label },
                    icon = Icons.Rounded.LinearScale, tint = MaterialTheme.colorScheme.tertiary) { NavSettings.size = it; NavSettings.save() }
                ChoiceRow("Width", NavWidth.entries, NavSettings.width, { it.label },
                    icon = Icons.Rounded.LinearScale, tint = MaterialTheme.colorScheme.secondary) { NavSettings.width = it; NavSettings.save() }
                ChoiceRow("Distance from the bottom", NavLift.entries, NavSettings.lift, { it.label },
                    icon = Icons.Rounded.KeyboardArrowUp, tint = MaterialTheme.colorScheme.tertiary) { NavSettings.lift = it; NavSettings.save() }
                ToggleRow("Hide while scrolling", "The bar slides away when you scroll down and returns when you scroll up.",
                    NavSettings.hideOnScroll, icon = Icons.Rounded.Swipe, tint = MaterialTheme.colorScheme.secondary) {
                    NavSettings.hideOnScroll = it; NavSettings.save()
                }
            }
            SettingsGroup("Mini player") {
                ChoiceRow("Style", com.orismusic.client.settings.MiniStyle.entries, NavSettings.miniStyle, { it.label },
                    icon = Icons.Rounded.PlayCircle, tint = MaterialTheme.colorScheme.secondary) { NavSettings.miniStyle = it; NavSettings.save() }
                ChoiceRow("Shape", com.orismusic.client.settings.MiniShape.entries, NavSettings.miniShape, { it.label },
                    icon = Icons.Rounded.Style, tint = MaterialTheme.colorScheme.tertiary) { NavSettings.miniShape = it; NavSettings.save() }
                ChoiceRow("Height", com.orismusic.client.settings.MiniHeight.entries, NavSettings.miniHeight, { it.label },
                    icon = Icons.Rounded.LinearScale, tint = MaterialTheme.colorScheme.secondary) { NavSettings.miniHeight = it; NavSettings.save() }
                ToggleRow("Mini player swipes", "Swipe the mini player sideways to skip, up to open it, down to stop.",
                    com.orismusic.client.settings.MotionSettings.miniGestures, icon = Icons.Rounded.Swipe,
                    tint = MaterialTheme.colorScheme.tertiary) {
                    com.orismusic.client.settings.MotionSettings.miniGestures = it
                    com.orismusic.client.settings.MotionSettings.save()
                }
            }
            SettingsGroup("Feedback") {
                ToggleRow("Tap feedback", "A short vibration when you switch tabs.",
                    NavSettings.haptics, icon = Icons.Rounded.Vibration, tint = MaterialTheme.colorScheme.secondary) {
                    NavSettings.haptics = it; NavSettings.save()
                }
            }
            SettingsGroup("Reset") {
                Row(
                    Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                        .pressClickable({ NavSettings.reset() }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.Refresh, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Reset navigation", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Puts the bar and the mini player back to their defaults.",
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

/** True while rows sit inside a rounded settings card, so they drop their own boxes. */
internal val LocalInSettingsCard = androidx.compose.runtime.compositionLocalOf { false }

/** The rounded card a run of settings rows sits in. */
/** The coloured mark that leads a settings row: one feature, one colour, one glyph. */
@Composable
internal fun SettingsRowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color?) {
    // In the brutalist Look the mark is a dot, not a tile: the language reduces everything that is
    // not type to a hairline or a dot, and a tinted rounded square is a small card.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        val loud = tint == MaterialTheme.colorScheme.tertiary
        androidx.compose.foundation.layout.Box(
            Modifier.padding(end = 14.dp).size(34.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(7.dp).background(
                    if (loud) androidx.compose.ui.graphics.Color(0xFFE8452B) else androidx.compose.ui.graphics.Color(0xFF101010),
                    androidx.compose.foundation.shape.CircleShape,
                ),
            )
        }
        return
    }
    val color = tint ?: MaterialTheme.colorScheme.primary
    androidx.compose.foundation.layout.Box(
        Modifier.padding(end = 14.dp).size(34.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
            .background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
    }
}

@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    val brutalist = com.orismusic.client.settings.AppearanceSettings.brutalist
    Surface(
        shape = if (brutalist) androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
                else androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = if (brutalist) androidx.compose.ui.graphics.Color(0xFFF7F4EE) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (brutalist) androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF101010)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalInSettingsCard provides true) { content() }
        }
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: androidx.compose.ui.graphics.Color? = null,
    onChange: (Boolean) -> Unit,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    val change: (Boolean) -> Unit = { v ->
        if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        onChange(v)
    }
    Row(Modifier.fillMaxWidth().clickable { change(!checked) }.padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) SettingsRowIcon(icon, tint)
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = change)
    }
}

@Composable
internal fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: androidx.compose.ui.graphics.Color? = null,
    detail: String = "",
    onPick: (T) -> Unit,
) {
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    val inCard = LocalInSettingsCard.current
    Surface(onClick = { open = true },
        color = if (inCard) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = com.orismusic.client.ui.theme.OrisShapes.Row) {
        Row(Modifier.fillMaxWidth().padding(horizontal = if (inCard) 4.dp else 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) SettingsRowIcon(icon, tint)
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(label(selected), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp).widthIn(max = 150.dp), maxLines = 2)
            Text(" ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) androidx.compose.material3.AlertDialog(onDismissRequest = { open = false }, title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { value ->
                Row(Modifier.fillMaxWidth().clickable { onPick(value); open = false }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = value == selected, onClick = { onPick(value); open = false })
                    Text(label(value), style = MaterialTheme.typography.bodyLarge)
                }
            }
        } }, confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } })
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
        SettingsCard(content)
    }
}

@Composable
internal fun SettingsFold(title: String, content: @Composable () -> Unit) {
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Same container rhythm as the settings links: full row tappable, the
        // trailing arrow says this row expands in place rather than navigating.
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().clickable { open = !open },
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(
                    if (open) com.orismusic.client.ui.theme.OrisIcons.KeyboardArrowUp else com.orismusic.client.ui.theme.OrisIcons.KeyboardArrowDown,
                    contentDescription = if (open) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (open) SettingsCard(content)
    }
}
