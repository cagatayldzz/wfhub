package com.wfhub.cagatayldzz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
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

private val Dark = darkColorScheme(primary = WF.gold, onPrimary = Color.Black, background = Color(0xFF121214), surface = Color(0xFF121214), surfaceVariant = Color(0xFF1F1F23))
private val Light = lightColorScheme(primary = WF.goldDark, onPrimary = Color.White, background = Color(0xFFF7F7F9), surface = Color(0xFFF7F7F9), surfaceVariant = Color(0xFFEAEAEF))

internal data class ColorTheme(val id: String, val title: String, val group: String, val light: Color, val dark: Color)

internal val colorThemes = listOf(
  ColorTheme("standard", "themeDefault", "", Color(0xFF735409), Color(0xFFE0C773)),
  ColorTheme("tau", "themeTau", "themeGroupUpdates", Color(0xFFB8302A), Color(0xFFE85850)),
  ColorTheme("hex", "themeHex", "themeGroupUpdates", Color(0xFF2E8A78), Color(0xFFA8E8E0)),
  ColorTheme("duviri", "themeDuviri", "themeGroupUpdates", Color(0xFF8A6A3C), Color(0xFFD9B98A)),
  ColorTheme("cetus", "themeCetus", "themeGroupUpdates", Color(0xFFC0601A), Color(0xFFFF9B4A)),
  ColorTheme("grineer", "themeGrineer", "themeGroupFactions", Color(0xFFB4501A), Color(0xFFE0732B)),
  ColorTheme("corpus", "themeCorpus", "themeGroupFactions", Color(0xFF0E8FA8), Color(0xFF4FD8F0)),
  ColorTheme("infested", "themeInfested", "themeGroupFactions", Color(0xFF3D8A22), Color(0xFF8BD04A)),
  ColorTheme("stalker", "themeStalker", "themeGroupFactions", Color(0xFF4A5666), Color(0xFFC4CCD8)),
  ColorTheme("narmer", "themeNarmer", "themeGroupFactions", Color(0xFFA8761A), Color(0xFFE8B84A)),
  ColorTheme("murmur", "themeMurmur", "themeGroupFactions", Color(0xFF7A6A52), Color(0xFFCDBFA6)),
  ColorTheme("scaldra", "themeScaldra", "themeGroupFactions", Color(0xFF5E8A12), Color(0xFFC6FF3A)),
  ColorTheme("techrot", "themeTechrot", "themeGroupFactions", Color(0xFFB03A5A), Color(0xFFE0708A)),
  ColorTheme("anarchs", "themeAnarchs", "themeGroupFactions", Color(0xFF1F8A76), Color(0xFF42C0A0)),
  ColorTheme("orokin", "themeOrokin", "themeGroupOrokin", Color(0xFF8C6B1F), Color(0xFFF0D98A)),
  ColorTheme("sentient", "themeSentient", "themeGroupOrokin", Color(0xFF7A3FC4), Color(0xFFB98CF2)),
  ColorTheme("void", "themeVoid", "themeGroupOrokin", Color(0xFF5B3FA8), Color(0xFF9B7BE8)),
  ColorTheme("winter", "themeWinter", "themeGroupSeasonal", Color(0xFF2F7DB8), Color(0xFF7CC4EE)),
  ColorTheme("newYear", "themeNewYear", "themeGroupSeasonal", Color(0xFFC48F1E), Color(0xFFF2C14E)),
  ColorTheme("halloween", "themeHalloween", "themeGroupSeasonal", Color(0xFFD9570A), Color(0xFFFF7A1A)),
  ColorTheme("valentine", "themeValentine", "themeGroupSeasonal", Color(0xFFC2185B), Color(0xFFFF6FA5)),
  ColorTheme("ramadan", "themeRamadan", "themeGroupSeasonal", Color(0xFF1F7A4D), Color(0xFF4FD08F)),
)

@Composable
fun WFHubTheme(settings: Settings, content: @Composable () -> Unit) {
  val dark = when (settings.theme) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
  }
  CompositionLocalProvider(LocalSettings provides settings) {
    val base = if (dark) Dark else Light
    val selected = colorThemes.firstOrNull { it.id == settings.colorTheme } ?: colorThemes.first()
    val accent = if (dark) selected.dark else selected.light
    val onAccent = if (accent.luminance() > 0.179f) Color.Black else Color.White
    val scheme = base.copy(primary = accent, onPrimary = onAccent)
    val glow = if (selected.id == "standard") Color.Transparent else accent.copy(alpha = 0.20f)
    MaterialTheme(colorScheme = scheme) {
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
        androidx.compose.ui.graphics.lerp(base.background, glow.copy(alpha = 1f), glow.alpha),
        base.background,
      )))) { content() }
    }
  }
}
