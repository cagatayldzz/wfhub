package com.wfhub.cagatayldzz.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import uniffi.wfhub_core.WorldStateProvider
import uniffi.wfhub_core.providerSetting
import uniffi.wfhub_core.resolveLanguage

/** The preferences of the iOS app (`tennoName`, `platform`, `appLanguage`, `appTheme`), kept in SharedPreferences. */
class Settings(context: Context) {
  private val prefs = context.getSharedPreferences("wfhub", Context.MODE_PRIVATE)

  /** The stars window and when it asks. */
  val rating = Rating(prefs)

  /** The chosen source of the live game state; the one the app was built with while nothing was chosen. */
  var worldStateProvider by mutableStateOf(WorldState.provider(prefs.getString("worldStateProvider", null)))
    private set

  init {
    WorldState.configure(prefs.getString("worldStateProvider", null))
  }

  fun updateWorldStateProvider(value: WorldStateProvider) {
    val choice = providerSetting(value)
    prefs.edit().putString("worldStateProvider", choice).apply()
    WorldState.configure(choice)
    worldStateProvider = value
  }

  var tennoName by mutableStateOf(prefs.getString("tennoName", "Tenno") ?: "Tenno")
    private set
  var platform by mutableStateOf(prefs.getString("platform", "pc") ?: "pc")
    private set
  /** `system` or a language code. */
  var language by mutableStateOf(prefs.getString("appLanguage", "system") ?: "system")
    private set
  /** `system`, `light` or `dark`. */
  var theme by mutableStateOf(prefs.getString("appTheme", "system") ?: "system")
    private set
  var colorTheme by mutableStateOf(prefs.getString("colorTheme", "standard") ?: "standard")
    private set
  /** Whether the welcome screens of 3.0 are done; a player who updates sees them once more (iOS: `OnboardingView.seenKey`). */
  var onboarded by mutableStateOf(prefs.getBoolean("onboarded-3.0", false))
    private set

  /** Whether the player finished the welcome screens of an earlier version. */
  val returning: Boolean get() = prefs.getBoolean("onboarded", false)
  var masteryMarks by mutableStateOf(prefs.getStringSet("masteryMarks", emptySet()).orEmpty().toSet())
    private set

  /** The daily checklist as the core stores it (`objective_list`). */
  var objectives by mutableStateOf(prefs.getString("objectives", "") ?: "")
    private set

  fun updateObjectives(value: String) {
    objectives = value
    prefs.edit().putString("objectives", value).apply()
  }

  /** The ticked Nightwave challenges as the core stores them (`nightwave_set_done`). */
  var nightwaveDone by mutableStateOf(prefs.getString("nightwaveDone", "") ?: "")
    private set

  fun updateNightwaveDone(value: String) {
    nightwaveDone = value
    prefs.edit().putString("nightwaveDone", value).apply()
  }

  var nightwaveHideDone by mutableStateOf(prefs.getBoolean("nightwaveHideDone", false))
    private set

  fun updateNightwaveHideDone(value: Boolean) {
    nightwaveHideDone = value
    prefs.edit().putBoolean("nightwaveHideDone", value).apply()
  }

  /** The order and visibility of the parts of the Home screen (`HomeLayout`); empty is the default. */
  var homeLayout by mutableStateOf(prefs.getString("homeLayout", "") ?: "")
    private set

  fun updateHomeLayout(value: String) {
    homeLayout = value
    prefs.edit().putString("homeLayout", value).apply()
  }

  /** The favorite market items as the core stores them (`favorite_slugs`). */
  var marketFavorites by mutableStateOf(prefs.getString("marketFavorites", "") ?: "")
    private set

  fun updateMarketFavorites(value: String) {
    marketFavorites = value
    prefs.edit().putString("marketFavorites", value).apply()
  }

  /** The route of the tab the app opens on: `home`, `activities`, `market` or `codex`. */
  var startTab by mutableStateOf(prefs.getString("startTab", null)?.takeIf { it in START_TABS } ?: "home")
    private set

  fun updateStartTab(value: String) {
    startTab = value
    prefs.edit().putString("startTab", value).apply()
  }

  fun finishOnboarding(name: String, platform: String) {
    saveProfile(name, platform)
    onboarded = true
    prefs.edit().putBoolean("onboarded", true).putBoolean("onboarded-3.0", true).apply()
  }

  fun updateColorTheme(value: String) {
    colorTheme = value
    prefs.edit().putString("colorTheme", value).apply()
  }

  fun toggleMastery(id: String) {
    masteryMarks = if (id in masteryMarks) masteryMarks - id else masteryMarks + id
    prefs.edit().putStringSet("masteryMarks", masteryMarks).apply()
  }

  fun cachedMastery(category: String): String? = prefs.getString("mastery.catalogue.$category", null)

  fun cacheMastery(category: String, catalogue: String) {
    prefs.edit().putString("mastery.catalogue.$category", catalogue).apply()
  }

  /** The language the texts are shown in: the choice, or the first supported language of the device. */
  val languageCode: String
    get() = if (language == "system") resolveLanguage(deviceLanguages()) else language

  fun saveProfile(name: String, platform: String) {
    tennoName = name.trim().ifEmpty { "Tenno" }
    this.platform = platform
    prefs.edit().putString("tennoName", tennoName).putString("platform", platform).apply()
  }

  fun updateLanguage(value: String) {
    language = value
    prefs.edit().putString("appLanguage", value).apply()
  }

  fun updateTheme(value: String) {
    theme = value
    prefs.edit().putString("appTheme", value).apply()
  }

  private fun deviceLanguages(): List<String> {
    val locales = android.content.res.Resources.getSystem().configuration.locales
    return (0 until locales.size()).map { locales[it].let { l -> l.language + "-" + l.country } } + Locale.getDefault().language
  }

  companion object {
    /** The tabs the app can open on; the names are their routes and translation keys. */
    val START_TABS = listOf("home", "activities", "market", "codex")
  }
}
