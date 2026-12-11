package com.wfhub.cagatayldzz.ui

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import com.wfhub.cagatayldzz.data.Settings

val LocalSettings = compositionLocalOf<Settings> { error("Settings are provided by WFHubApp") }

/** Same palette as `WFStyle` of the iOS app. */
object WF {
  val gold = Color(0xFFE0C773)
  val goldDark = Color(0xFF735409)
  val artwork = Brush.verticalGradient(listOf(Color(0xFF141417), Color(0xFF262E36), Color.Black))
}

/** What iOS's `AppTheme.Look` does for a theme: the accent per look, the main button, the text on it, the titles and the glow behind the screens. */
internal class Glow(val color: Color, val dark: Float, val light: Float)

internal data class ColorTheme(
  val id: String, val title: String, val group: String, val light: Color, val dark: Color,
  val face: Color, val onFace: Color, val titleColor: Color, val glow: Glow?,
) {
  /** How far the hue of the gold pictures from the server is turned (degrees) and how much colour they keep, as iOS's `Look.hue` and `saturation`. */
  val hue: Float get() = pictureTone[id]?.first ?: 0f
  val saturation: Float get() = pictureTone[id]?.second ?: 1f
}

private val pictureTone = mapOf(
  "tau" to (-45f to 1f), "winter" to (150f to 1f), "newYear" to (-45f to 1f), "grineer" to (-20f to 1f), "corpus" to (140f to 1f),
  "infested" to (75f to 1f), "sentient" to (-140f to 1f), "void" to (-150f to 1f), "duviri" to (0f to 0.6f), "hex" to (125f to 1f),
  "cetus" to (-23f to 1f), "stalker" to (0f to 0.12f), "murmur" to (0f to 0.3f), "scaldra" to (55f to 1f), "techrot" to (-63f to 1f),
  "anarchs" to (105f to 1f), "halloween" to (-20f to 1f), "valentine" to (-68f to 1f), "ramadan" to (92f to 1f),
)

internal val colorThemes = listOf(
  ColorTheme("standard", "themeDefault", "", Color(0xFF735409), Color(0xFFE0C773), Color(0xFFE0C773), Color(0xFF000000), Color(0xFFD4BA70), null),
  ColorTheme("tau", "themeTau", "themeGroupUpdates", Color(0xFFB8302A), Color(0xFFE85850), Color(0xFFE85850), Color(0xFF14090A), Color(0xFFF3D9A8), Glow(Color(0xFF8A2A1E), 0.3f, 0.14f)),
  ColorTheme("hex", "themeHex", "themeGroupUpdates", Color(0xFF2E8A78), Color(0xFFA8E8E0), Color(0xFFA8E8E0), Color(0xFF000000), Color(0xFFF8B828), Glow(Color(0xFF8A5A14), 0.24f, 0.12f)),
  ColorTheme("duviri", "themeDuviri", "themeGroupUpdates", Color(0xFF8A6A3C), Color(0xFFD9B98A), Color(0xFFD9B98A), Color(0xFF000000), Color(0xFFE6CBA0), Glow(Color(0xFFE8C99A), 0.1f, 0.18f)),
  ColorTheme("cetus", "themeCetus", "themeGroupUpdates", Color(0xFFC0601A), Color(0xFFFF9B4A), Color(0xFFFF9B4A), Color(0xFF000000), Color(0xFFFFB070), Glow(Color(0xFFFF7A3A), 0.22f, 0.16f)),
  ColorTheme("grineer", "themeGrineer", "themeGroupFactions", Color(0xFFB4501A), Color(0xFFE0732B), Color(0xFFE0732B), Color(0xFF000000), Color(0xFFE8894A), Glow(Color(0xFFC4501A), 0.2f, 0.14f)),
  ColorTheme("corpus", "themeCorpus", "themeGroupFactions", Color(0xFF0E8FA8), Color(0xFF4FD8F0), Color(0xFF4FD8F0), Color(0xFF000000), Color(0xFF7FE3F5), Glow(Color(0xFF2BC4E0), 0.16f, 0.14f)),
  ColorTheme("infested", "themeInfested", "themeGroupFactions", Color(0xFF3D8A22), Color(0xFF8BD04A), Color(0xFF8BD04A), Color(0xFF000000), Color(0xFFA6DC6C), Glow(Color(0xFF8A1F3D), 0.24f, 0.14f)),
  ColorTheme("stalker", "themeStalker", "themeGroupFactions", Color(0xFF4A5666), Color(0xFFC4CCD8), Color(0xFF9AA6B6), Color(0xFF000000), Color(0xFFD8DEE6), Glow(Color(0xFF2E5A44), 0.3f, 0.14f)),
  ColorTheme("narmer", "themeNarmer", "themeGroupFactions", Color(0xFFA8761A), Color(0xFFE8B84A), Color(0xFFD43A3A), Color(0xFFFFF1D6), Color(0xFFF0C860), Glow(Color(0xFF8A1A20), 0.28f, 0.14f)),
  ColorTheme("murmur", "themeMurmur", "themeGroupFactions", Color(0xFF7A6A52), Color(0xFFCDBFA6), Color(0xFFB8A890), Color(0xFF000000), Color(0xFFE0D2B4), Glow(Color(0xFF4A3A2A), 0.3f, 0.14f)),
  ColorTheme("scaldra", "themeScaldra", "themeGroupFactions", Color(0xFF5E8A12), Color(0xFFC6FF3A), Color(0xFFC6FF3A), Color(0xFF000000), Color(0xFFD8D08A), Glow(Color(0xFF3A5A1A), 0.28f, 0.14f)),
  ColorTheme("techrot", "themeTechrot", "themeGroupFactions", Color(0xFFB03A5A), Color(0xFFE0708A), Color(0xFFE0708A), Color(0xFF000000), Color(0xFF8FD8C8), Glow(Color(0xFF6A2A3A), 0.3f, 0.14f)),
  ColorTheme("anarchs", "themeAnarchs", "themeGroupFactions", Color(0xFF1F8A76), Color(0xFF42C0A0), Color(0xFFC8873A), Color(0xFF000000), Color(0xFFE8C88A), Glow(Color(0xFF1E5A4E), 0.3f, 0.14f)),
  ColorTheme("orokin", "themeOrokin", "themeGroupOrokin", Color(0xFF8C6B1F), Color(0xFFF0D98A), Color(0xFFF0D98A), Color(0xFF000000), Color(0xFFF5E2A0), Glow(Color(0xFFFFE9A8), 0.14f, 0.2f)),
  ColorTheme("sentient", "themeSentient", "themeGroupOrokin", Color(0xFF7A3FC4), Color(0xFFB98CF2), Color(0xFFB98CF2), Color(0xFF000000), Color(0xFFC9A8F5), Glow(Color(0xFF6F3FD0), 0.22f, 0.14f)),
  ColorTheme("void", "themeVoid", "themeGroupOrokin", Color(0xFF5B3FA8), Color(0xFF9B7BE8), Color(0xFF9B7BE8), Color(0xFF000000), Color(0xFFB59CF0), Glow(Color(0xFF3A1F7A), 0.34f, 0.16f)),
  ColorTheme("winter", "themeWinter", "themeGroupSeasonal", Color(0xFF2F7DB8), Color(0xFF7CC4EE), Color(0xFF7CC4EE), Color(0xFF000000), Color(0xFF7CC4EE), Glow(Color(0xFF7FD4F2), 0.16f, 0.22f)),
  ColorTheme("newYear", "themeNewYear", "themeGroupSeasonal", Color(0xFFC48F1E), Color(0xFFF2C14E), Color(0xFFD94452), Color(0xFFFFF6E8), Color(0xFFF2C14E), Glow(Color(0xFFD94452), 0.16f, 0.12f)),
  ColorTheme("halloween", "themeHalloween", "themeGroupSeasonal", Color(0xFFD9570A), Color(0xFFFF7A1A), Color(0xFFFF7A1A), Color(0xFF000000), Color(0xFFFF9A4A), Glow(Color(0xFF7A2BD0), 0.24f, 0.12f)),
  ColorTheme("valentine", "themeValentine", "themeGroupSeasonal", Color(0xFFC2185B), Color(0xFFFF6FA5), Color(0xFFFF6FA5), Color(0xFF000000), Color(0xFFFF9CC0), Glow(Color(0xFFFF4F8B), 0.2f, 0.14f)),
  ColorTheme("ramadan", "themeRamadan", "themeGroupSeasonal", Color(0xFF1F7A4D), Color(0xFF4FD08F), Color(0xFF4FD08F), Color(0xFF000000), Color(0xFFF2C14E), Glow(Color(0xFF1F7A4D), 0.26f, 0.14f)),
)

internal val LocalColorTheme = compositionLocalOf { colorThemes.first() }

/** The colour filter that tints the gold pictures of the server for the chosen theme (iOS: `hueRotation` and `saturation`); `null` when nothing changes. */
@Composable
fun themePictureFilter(): ColorFilter? {
  val theme = LocalColorTheme.current
  return remember(theme.id) {
    if (theme.hue == 0f && theme.saturation == 1f) return@remember null
    val radians = Math.toRadians(theme.hue.toDouble())
    val c = Math.cos(radians).toFloat()
    val n = Math.sin(radians).toFloat()
    val hue = ColorMatrix(floatArrayOf(
      0.213f + 0.787f * c - 0.213f * n, 0.715f - 0.715f * c - 0.715f * n, 0.072f - 0.072f * c + 0.928f * n, 0f, 0f,
      0.213f - 0.213f * c + 0.143f * n, 0.715f + 0.285f * c + 0.140f * n, 0.072f - 0.072f * c - 0.283f * n, 0f, 0f,
      0.213f - 0.213f * c - 0.787f * n, 0.715f - 0.715f * c + 0.715f * n, 0.072f + 0.928f * c + 0.072f * n, 0f, 0f,
      0f, 0f, 0f, 1f, 0f,
    ))
    hue.timesAssign(ColorMatrix().apply { setToSaturation(theme.saturation) })
    ColorFilter.colorMatrix(hue)
  }
}


// iOS system colours: systemBackground, secondarySystemBackground, label, secondaryLabel and separator.
private val Dark = darkColorScheme(
  primary = WF.gold, onPrimary = Color.Black,
  background = Color.Black, onBackground = Color.White,
  surface = Color.Black, onSurface = Color.White,
  surfaceVariant = Color(0xFF1C1C1E), onSurfaceVariant = Color(0x99EBEBF5),
  surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0C0C0E), surfaceContainer = Color(0xFF151517),
  surfaceContainerHigh = Color(0xFF1C1C1E), surfaceContainerHighest = Color(0xFF2C2C2E),
  outline = Color(0xFF48484A), outlineVariant = Color(0xA6545458),
)
private val Light = lightColorScheme(
  primary = WF.goldDark, onPrimary = Color.White,
  background = Color.White, onBackground = Color.Black,
  surface = Color.White, onSurface = Color.Black,
  surfaceVariant = Color(0xFFF2F2F7), onSurfaceVariant = Color(0x993C3C43),
  surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9F9FB), surfaceContainer = Color(0xFFF9F9FB),
  surfaceContainerHigh = Color(0xFFF2F2F7), surfaceContainerHighest = Color(0xFFE5E5EA),
  outline = Color(0xFFC6C6C8), outlineVariant = Color(0x4A3C3C43),
)

// The iOS text styles (SF sizes: headline 17 semibold, subheadline 15, caption 12), without Roboto's extra tracking.
private fun style(size: Int, weight: FontWeight, line: Int) = TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)
private val IosTypography = Typography(
  displaySmall = style(34, FontWeight.Bold, 41), headlineMedium = style(28, FontWeight.Bold, 34),
  headlineSmall = style(24, FontWeight.Bold, 30), titleLarge = style(22, FontWeight.Bold, 28),
  titleMedium = style(17, FontWeight.SemiBold, 22), titleSmall = style(15, FontWeight.SemiBold, 20),
  bodyLarge = style(17, FontWeight.Normal, 22), bodyMedium = style(15, FontWeight.Normal, 20),
  bodySmall = style(12, FontWeight.Normal, 16), labelLarge = style(17, FontWeight.SemiBold, 22),
  labelMedium = style(12, FontWeight.SemiBold, 16), labelSmall = style(11, FontWeight.Medium, 13),
)

@Composable
fun WFHubTheme(settings: Settings, content: @Composable () -> Unit) {
  val dark = when (settings.theme) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
  }
  // The icons of the status bar and the navigation bar follow the look of the app, not the one of the phone.
  val view = LocalView.current
  SideEffect {
    var context = view.context
    while (context is ContextWrapper && context !is Activity) context = context.baseContext
    (context as? Activity)?.window?.let { window ->
      WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
      }
    }
  }
  CompositionLocalProvider(LocalSettings provides settings) {
    val base = if (dark) Dark else Light
    val selected = colorThemes.firstOrNull { it.id == settings.colorTheme } ?: colorThemes.first()
    val accent = if (dark) selected.dark else selected.light
    val onAccent = if (accent.luminance() > 0.179f) Color.Black else Color.White
    val scheme = base.copy(primary = accent, onPrimary = onAccent)
    // Text without its own colour takes this one; without it, it stays black on the black background of the dark look.
    CompositionLocalProvider(LocalColorTheme provides selected, LocalContentColor provides scheme.onBackground) {
      MaterialTheme(colorScheme = scheme, typography = IosTypography) {
        Box(Modifier.fillMaxSize().background(base.background)) {
          // The glow at the top of the screen, as behind iOS's screens (themes without one have none).
          selected.glow?.let { glow ->
            Box(Modifier.fillMaxWidth().height(280.dp).background(Brush.verticalGradient(listOf(glow.color.copy(alpha = if (dark) glow.dark else glow.light), Color.Transparent))))
          }
          ParticleField(selected.id, dark)
          content()
        }
      }
    }
  }
}
