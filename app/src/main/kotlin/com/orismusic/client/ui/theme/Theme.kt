package com.orismusic.client.ui.theme

import androidx.compose.ui.graphics.toArgb
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.orismusic.client.settings.ArtAccent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.orismusic.client.settings.AppearanceSettings
import com.orismusic.client.settings.LookStyle
import com.orismusic.client.settings.ThemeMode

/**
 * One Oris look in two lights. Dark is warm charcoal, light is warm paper; both share the
 * same accent, shapes and type so the app reads as one thing day and night. The player and
 * lyrics stay a dark room on purpose: that is where the artwork glows.
 */
@Composable
fun OrisTheme(
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    AppearanceSettings.init(context)
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (AppearanceSettings.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val look = AppearanceSettings.look
    // Material You means real dynamic colour: the platform's own palette from the wallpaper, and
    // on a phone that cannot do that, the same scheme derived from the colour in hand.
    val useDynamic = (AppearanceSettings.dynamicColor || look == LookStyle.MaterialYou) &&
        Build.VERSION.SDK_INT >= 31
    val amoledOn = AppearanceSettings.amoled

    val baseColorScheme = if (useDynamic) {
        if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(context)
        else androidx.compose.material3.dynamicLightColorScheme(context)
    } else if (darkTheme) {
        // Warm charcoal. Never pure grey: every step leans a little brown so the
        // dark app feels like a dim room, not a void.
        darkColorScheme(
            primary = Color(0xFFEDE6DB),
            onPrimary = Color(0xFF1A1613),
            primaryContainer = Color(0xFF322C26),
            onPrimaryContainer = Color(0xFFF1EBE1),
            secondary = Color(0xFFBEB4A7),
            onSecondary = Color(0xFF1A1613),
            secondaryContainer = Color(0xFF2E2924),
            onSecondaryContainer = Color(0xFFEDE6DB),
            tertiary = Color(0xFFD9A7A0),
            onTertiary = Color(0xFF2A1210),
            tertiaryContainer = Color(0xFF3B2B29),
            onTertiaryContainer = Color(0xFFF3DCD8),
            background = Color(0xFF131110),
            onBackground = Color(0xFFEFE9E1),
            surface = Color(0xFF131110),
            onSurface = Color(0xFFEFE9E1),
            surfaceVariant = Color(0xFF1D1A17),
            onSurfaceVariant = Color(0xFFA79D91),
            surfaceTint = Color(0xFFEDE6DB),
            surfaceContainerLowest = Color(0xFF0E0C0A),
            surfaceContainerLow = Color(0xFF17140F),
            surfaceContainer = Color(0xFF1C1915),
            surfaceContainerHigh = Color(0xFF242019),
            surfaceContainerHighest = Color(0xFF2E2822),
            outline = Color(0xFF6F665B),
            outlineVariant = Color(0xFF35302A),
        )
    } else {
        // Warm paper. Soft cream surfaces with ink text; the accent deepens so it
        // still reads on the light ground.
        lightColorScheme(
            primary = Color(0xFF292421),
            onPrimary = Color(0xFFFBF7F1),
            primaryContainer = Color(0xFFE8E0D5),
            onPrimaryContainer = Color(0xFF2A2520),
            secondary = Color(0xFF6B6157),
            onSecondary = Color(0xFFFBF7F1),
            secondaryContainer = Color(0xFFE4DCD1),
            onSecondaryContainer = Color(0xFF2A2520),
            tertiary = Color(0xFFA15B53),
            onTertiary = Color(0xFFFFFAF7),
            tertiaryContainer = Color(0xFFF4D9D3),
            onTertiaryContainer = Color(0xFF59302B),
            background = Color(0xFFFAF6F0),
            onBackground = Color(0xFF211C17),
            surface = Color(0xFFFAF6F0),
            onSurface = Color(0xFF211C17),
            surfaceVariant = Color(0xFFEAE3D9),
            onSurfaceVariant = Color(0xFF6E6459),
            surfaceTint = Color(0xFF292421),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF3EDE5),
            surfaceContainer = Color(0xFFEDE6DB),
            surfaceContainerHigh = Color(0xFFE7DFD3),
            surfaceContainerHighest = Color(0xFFE0D7C9),
            outline = Color(0xFF9C9184),
            outlineVariant = Color(0xFFD9CFC1),
        )
    }

    // Accent seed tints the Oris palette; Material You supplies its own accent.
    val seed = AppearanceSettings.accent
    // The song's cover colour, when that option is on; it glides from one song to the next.
    val artRaw = if (AppearanceSettings.artworkColor && !useDynamic) com.orismusic.client.ui.components.rememberArtworkColor(ArtAccent.url) else null
    val artColor by androidx.compose.animation.animateColorAsState(
        targetValue = artRaw ?: seed.swatch,
        animationSpec = androidx.compose.animation.core.tween(700),
        label = "artwork accent",
    )
    val artOn = artRaw != null
    val colorScheme = if (look == LookStyle.MaterialYou && !useDynamic) {
        // No platform palette on this phone, so the scheme is built here from the one colour we
        // have: the playing cover if there is one, otherwise the accent seed. Same roles, same
        // relationships, different source.
        materialYouScheme(darkTheme, artColor)
    } else if (AppearanceSettings.brutalist) {
        // The brutalist language paints a page: paper, ink, and one loud colour. No cover tint,
        // no containers, no tonal steps, because a card is exactly what this look refuses.
        lightColorScheme(
            primary = Color(0xFF101010), onPrimary = Color(0xFFF7F4EE),
            primaryContainer = Color(0xFFF7F4EE), onPrimaryContainer = Color(0xFF101010),
            secondary = Color(0xFF101010), onSecondary = Color(0xFFF7F4EE),
            secondaryContainer = Color(0xFFF7F4EE), onSecondaryContainer = Color(0xFF101010),
            tertiary = Color(0xFFE8452B), onTertiary = Color(0xFFF7F4EE),
            tertiaryContainer = Color(0xFFF7F4EE), onTertiaryContainer = Color(0xFFE8452B),
            background = Color(0xFFF7F4EE), onBackground = Color(0xFF101010),
            surface = Color(0xFFF7F4EE), onSurface = Color(0xFF101010),
            surfaceVariant = Color(0xFFF7F4EE), onSurfaceVariant = Color(0xFF565350),
            outline = Color(0xFF101010), outlineVariant = Color(0xFF101010),
            surfaceContainerLowest = Color(0xFFF7F4EE), surfaceContainerLow = Color(0xFFF7F4EE),
            surfaceContainer = Color(0xFFF7F4EE), surfaceContainerHigh = Color(0xFFF7F4EE),
            surfaceContainerHighest = Color(0xFFF7F4EE),
        )
    } else remember(baseColorScheme, pureBlack, darkTheme, amoledOn, seed, artOn, if (artOn) artColor else Color.Unspecified) {
        var scheme = baseColorScheme
        if (!useDynamic && artOn) {
            val c = artColor
            scheme = if (darkTheme) scheme.copy(
                tertiary = androidx.compose.ui.graphics.lerp(c, Color.White, 0.35f),
                onTertiary = Color(0xFF14110F),
                tertiaryContainer = androidx.compose.ui.graphics.lerp(c, Color(0xFF131110), 0.72f),
                onTertiaryContainer = androidx.compose.ui.graphics.lerp(c, Color.White, 0.85f),
            ) else scheme.copy(
                tertiary = androidx.compose.ui.graphics.lerp(c, Color.Black, 0.35f),
                onTertiary = Color(0xFFFFFAF7),
                tertiaryContainer = androidx.compose.ui.graphics.lerp(c, Color.White, 0.78f),
                onTertiaryContainer = androidx.compose.ui.graphics.lerp(c, Color.Black, 0.7f),
            )
        } else if (!useDynamic) {
            scheme = scheme.copy(
                tertiary = if (darkTheme) seed.accent else seed.lightAccent,
                onTertiary = if (darkTheme) seed.onAccent else seed.lightOnAccent,
                tertiaryContainer = if (darkTheme) seed.container else seed.lightContainer,
                onTertiaryContainer = if (darkTheme) seed.onContainer else seed.lightOnContainer,
            )
        }
        if (darkTheme && (pureBlack || amoledOn)) {
            scheme.copy(
                surface = Color.Black,
                background = Color.Black,
                surfaceContainerLow = Color.Black,
            )
        } else {
            scheme
        }
    }

    // One line whenever the resolved scheme changes: theme mode, Material You, and the two
    // colours a page actually paints with. A screen that changes colour between two looks has
    // to be visible somewhere, and this is that somewhere.
    androidx.compose.runtime.LaunchedEffect(darkTheme, useDynamic, colorScheme.background, colorScheme.tertiary) {
        com.orismusic.client.utils.PlaybackDiagnostic.note(
            "theme: " + (if (darkTheme) "dark" else "light") +
                " | materialYou=" + useDynamic +
                " | bg=#" + Integer.toHexString(colorScheme.background.toArgb()) +
                " | tertiary=#" + Integer.toHexString(colorScheme.tertiary.toArgb()),
        )
    }
    val font = InterFontFamily
    val typography = remember(font) { appTypography(font) }
    // The page decides the ink. A content page is painted from a cover, so on a phone in light
    // mode the theme's dark ink landed on a dark page and the headings vanished. Whichever page
    // is on screen publishes its colour, and every surface, heading, title, subtitle, icon and
    // rule under here reads ink from that colour's measured brightness: a dark page gets light
    // ink, a light page dark ink. Nothing on a page asks the theme what colour words are.
    val pageTone = com.orismusic.client.ui.player.skin.PageTone.colour
    val inkedScheme = if (pageTone == androidx.compose.ui.graphics.Color.Unspecified) colorScheme else {
        val ink = com.orismusic.client.ui.player.skin.WashColour.inkFor(pageTone)
        colorScheme.copy(
            background = pageTone,
            surface = pageTone,
            surfaceContainerLowest = pageTone,
            surfaceContainerLow = pageTone,
            surfaceContainer = pageTone,
            surfaceContainerHigh = pageTone,
            surfaceContainerHighest = pageTone,
            onBackground = ink,
            onSurface = ink,
            onSurfaceVariant = ink.copy(alpha = 0.72f),
            // State marks too: a filled heart, a ticked row, a selected chip. They were drawn in
            // the theme's primary, which on a phone in light mode is dark, so a liked song's heart
            // was a dark shape on a dark page. On a page painted from a cover the reading colour
            // is the page's ink, filled or not.
            primary = ink,
            onPrimary = pageTone,
            secondary = ink.copy(alpha = 0.85f),
            onSecondary = pageTone,
            outline = ink.copy(alpha = 0.34f),
            outlineVariant = ink.copy(alpha = 0.14f),
        )
    }
    MaterialTheme(
        colorScheme = inkedScheme,
        typography = typography,
        // The brutalist Look squares every Material shape too, so dialogs, sheets, menus and
        // snackbars come up square without each one having to be rewritten.
        shapes = if (AppearanceSettings.brutalist) androidx.compose.material3.Shapes(
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
            small = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
        ) else androidx.compose.material3.Shapes(
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            small = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(40.dp),
        ),
    ) {
        // Every press answers. Material's own controls take their feedback from the local
        // indication, so one provision here gives every button, icon button, row and chip an ink
        // pulse in the page's own ink instead of the system's grey. Controls that carry their own
        // spring set their indication to null, so nothing pulses twice.
        val pressInk = if (pageTone == androidx.compose.ui.graphics.Color.Unspecified) {
            androidx.compose.foundation.LocalIndication.current
        } else {
            androidx.compose.material3.ripple(
                color = com.orismusic.client.ui.player.skin.WashColour.inkFor(pageTone).copy(alpha = 0.20f),
            )
        }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides pressInk,
            LocalGlassLook provides (look == LookStyle.LiquidGlass),
        ) {
            ProvideTextStyle(
                value = typography.bodyLarge,
                content = content
            )
        }
    }
}

/**
 * A Material You scheme built from one colour, for the phones and the moments where the platform
 * will not supply one. The roles keep Material's relationships: a tonal ramp around the seed's
 * hue, low chroma for surfaces, high chroma for the accent, and ink that flips with the light.
 * It is derived, not painted by hand, which is the difference between Material You and a fixed
 * palette wearing its name.
 */
internal fun materialYouScheme(dark: Boolean, seed: Color): androidx.compose.material3.ColorScheme {
    val hsl = rgbToHsl(seed)
    fun tone(l: Float, chroma: Float = 1f): Color =
        hslToColor(hsl[0], (hsl[1] * chroma).coerceIn(0f, 1f), l)
    return if (dark) {
        androidx.compose.material3.darkColorScheme(
            primary = tone(0.80f, 0.45f), onPrimary = tone(0.16f, 0.6f),
            primaryContainer = tone(0.30f, 0.55f), onPrimaryContainer = tone(0.92f, 0.30f),
            secondary = tone(0.72f, 0.28f), onSecondary = tone(0.16f, 0.4f),
            secondaryContainer = tone(0.26f, 0.32f), onSecondaryContainer = tone(0.90f, 0.22f),
            tertiary = tone(0.74f, 0.36f), onTertiary = tone(0.16f, 0.4f),
            tertiaryContainer = tone(0.28f, 0.40f), onTertiaryContainer = tone(0.92f, 0.26f),
            background = tone(0.06f, 0.18f), onBackground = tone(0.92f, 0.10f),
            surface = tone(0.07f, 0.16f), onSurface = tone(0.92f, 0.10f),
            surfaceVariant = tone(0.16f, 0.18f), onSurfaceVariant = tone(0.80f, 0.14f),
            surfaceContainerLowest = tone(0.04f, 0.14f), surfaceContainerLow = tone(0.09f, 0.16f),
            surfaceContainer = tone(0.11f, 0.16f), surfaceContainerHigh = tone(0.14f, 0.17f),
            surfaceContainerHighest = tone(0.18f, 0.18f),
            outline = tone(0.50f, 0.22f), outlineVariant = tone(0.26f, 0.20f),
        )
    } else {
        androidx.compose.material3.lightColorScheme(
            primary = tone(0.34f, 0.65f), onPrimary = tone(0.99f, 0.10f),
            primaryContainer = tone(0.88f, 0.45f), onPrimaryContainer = tone(0.20f, 0.60f),
            secondary = tone(0.42f, 0.40f), onSecondary = tone(0.99f, 0.10f),
            secondaryContainer = tone(0.90f, 0.32f), onSecondaryContainer = tone(0.24f, 0.40f),
            tertiary = tone(0.40f, 0.50f), onTertiary = tone(0.99f, 0.10f),
            tertiaryContainer = tone(0.90f, 0.36f), onTertiaryContainer = tone(0.24f, 0.45f),
            background = tone(0.97f, 0.16f), onBackground = tone(0.12f, 0.25f),
            surface = tone(0.98f, 0.14f), onSurface = tone(0.12f, 0.25f),
            surfaceVariant = tone(0.92f, 0.18f), onSurfaceVariant = tone(0.34f, 0.20f),
            surfaceContainerLowest = tone(0.99f, 0.10f), surfaceContainerLow = tone(0.96f, 0.14f),
            surfaceContainer = tone(0.94f, 0.16f), surfaceContainerHigh = tone(0.92f, 0.18f),
            surfaceContainerHighest = tone(0.89f, 0.20f),
            outline = tone(0.55f, 0.22f), outlineVariant = tone(0.80f, 0.18f),
        )
    }
}

/** Hue, saturation and lightness of a colour, 0..1. */
private fun rgbToHsl(c: Color): FloatArray {
    val r = c.red; val g = c.green; val b = c.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val l = (max + min) / 2f
    if (max == min) return floatArrayOf(0f, 0f, l)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f)
        g -> ((b - r) / d + 2f)
        else -> ((r - g) / d + 4f)
    } / 6f
    return floatArrayOf(h, s, l)
}

/** The inverse, so a tone keeps the seed's hue and carries its own lightness. */
private fun hslToColor(h: Float, s: Float, l: Float): Color {
    if (s == 0f) return Color(l, l, l)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun hue(t0: Float): Float {
        var t = t0
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 1f / 2f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    return Color(hue(h + 1f / 3f), hue(h), hue(h - 1f / 3f))
}

/** True while the Liquid Glass look is on, so any surface can ask instead of guessing. */
val LocalGlassLook = androidx.compose.runtime.staticCompositionLocalOf { false }
