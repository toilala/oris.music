package com.orismusic.client.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.ExperimentalTextApi
import com.orismusic.client.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalTextApi::class)
private val Inter = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.width(100f),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.width(100f),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(100f),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

/** a look module's font, standing in for inter across the app while that look is on; null is inter */
object LookFont {
    var family: FontFamily? by mutableStateOf(null)
}

/** The fonts the app and lyrics pickers offer: the bundled Google Sans, then the system families. */
object AppFonts {
    val keys = listOf("default", "sans", "serif", "mono")
    fun familyFor(key: String): FontFamily? = when (key) {
        "sans" -> FontFamily.SansSerif
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> null
    }
    fun labelFor(key: String): String = when (key) {
        "sans" -> "System sans"
        "serif" -> "Serif"
        "mono" -> "Monospace"
        else -> "Google Sans"
    }
}

// read through a state, so text set in it follows a look's font turning on or off
val InterFontFamily: FontFamily get() = LookFont.family
    ?: AppFonts.familyFor(com.orismusic.client.settings.AppearanceSettings.appFont)
    ?: OpenSans

val DisplaySerif: FontFamily get() = InterFontFamily

/**
 * The player face's own type: Inter's variable font with its optical size axis, which does the
 * job SF does between text and display sizes. The face only. The app keeps Google Sans.
 * The font and its licence travel together: app/src/main/res/font/inter_variable.ttf and
 * third_party/Inter-OFL.txt, unmodified, under the SIL Open Font License 1.1.
 */
@OptIn(ExperimentalTextApi::class)
val FaceInter: FontFamily = FontFamily(
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.Setting("opsz", 14f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.Setting("opsz", 17f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.Setting("opsz", 24f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(800),
            FontVariation.Setting("opsz", 32f),
        ),
    ),
)

/**
 * The approved face's display type: Bricolage Grotesque, variable over optical size, width and
 * weight. A long title still has to sit on one line, so the width axis is pulled in a touch at
 * display sizes. Bundled with its licence: app/src/main/res/font/bricolage_variable.ttf and
 * third_party/BricolageGrotesque-OFL.txt, unmodified, under the SIL Open Font License 1.1.
 */
@OptIn(ExperimentalTextApi::class)
val FaceDisplay: FontFamily = FontFamily(
    Font(
        resId = R.font.bricolage_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.width(96f),
            FontVariation.Setting("opsz", 24f),
        ),
    ),
    Font(
        resId = R.font.bricolage_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(96f),
            FontVariation.Setting("opsz", 32f),
        ),
    ),
    Font(
        resId = R.font.bricolage_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(96f),
            FontVariation.Setting("opsz", 40f),
        ),
    ),
)

/**
 * The face's text type: Figtree, variable over weight only. Every small line on the face, the
 * album line, the artist, the times and the lyric strip. Bundled with its licence:
 * app/src/main/res/font/figtree_variable.ttf and third_party/Figtree-OFL.txt, under the OFL 1.1.
 */
@OptIn(ExperimentalTextApi::class)
val FaceText: FontFamily = FontFamily(
    Font(
        resId = R.font.figtree_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.figtree_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.figtree_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

/** The heavy display face for big page titles: the bundled variable font pulled heavy and a touch condensed. */
@OptIn(ExperimentalTextApi::class)
val DisplayHeavy: FontFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(800),
            FontVariation.width(80f),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

/**
 * The app's own face: Open Sans, bundled as one variable file so the app renders the same on
 * every phone instead of picking up whatever the system calls sans. Four weights, which is every
 * weight the app sets. The file and its licence travel together:
 * app/src/main/res/font/opensans_variable.ttf and third_party/OpenSans-OFL.txt, unmodified,
 * under the SIL Open Font License 1.1.
 */
@OptIn(ExperimentalTextApi::class)
val OpenSans = FontFamily(
    Font(resId = R.font.opensans_variable, weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(resId = R.font.opensans_variable, weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(resId = R.font.opensans_variable, weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(resId = R.font.opensans_variable, weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

fun appTypography(font: FontFamily) = Typography(
    displayLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = 0.sp),
    displayMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = 0.sp),
    displaySmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = 0.sp),
    headlineLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = 0.sp),
    headlineMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = 0.sp),
    headlineSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    bodyLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    bodyMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    bodySmall = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp)
)

/** The face's type pairing, the one source the player and the lyrics page both read. */
fun faceTitleFamily(): FontFamily =
    if (com.orismusic.client.settings.PlayerSettings.faceFont == com.orismusic.client.settings.FaceFont.Inter) {
        FaceInter
    } else {
        FaceDisplay
    }

/** The text half of the same pairing. */
fun faceTextFamily(): FontFamily =
    if (com.orismusic.client.settings.PlayerSettings.faceFont == com.orismusic.client.settings.FaceFont.Inter) {
        FaceInter
    } else {
        FaceText
    }
