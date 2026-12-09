package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.Choice
import uniffi.wfhub_core.languages
import uniffi.wfhub_core.platforms

@Composable
fun OnboardingScreen(settings: Settings) {
  var page by rememberSaveable { mutableIntStateOf(0) }
  var name by rememberSaveable { mutableStateOf(settings.tennoName) }
  var platform by rememberSaveable { mutableStateOf(settings.platform) }
  Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    ScreenTitle("WFHub")
    when (page) {
      0 -> {
        Text(t("onboardingWelcome"), style = MaterialTheme.typography.headlineSmall)
        val choices = listOf(Choice("system", t("system"))) + languages()
        Picker(t("language"), choices.firstOrNull { it.code == settings.language }?.title ?: t("system"), choices, settings::updateLanguage)
      }
      1 -> {
        Text(t("onboardingFeaturesTitle"), style = MaterialTheme.typography.headlineSmall)
        for (key in listOf("onboardingCycles", "onboardingActivities", "onboardingMarket", "onboardingCodex")) {
          WFCard { Text(t(key)) }
        }
      }
      2 -> {
        Text(t("onboardingProfileTitle"), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t("tennoName")) }, singleLine = true)
        val choices = platforms()
        Picker(t("platform"), choices.firstOrNull { it.code == platform }?.title ?: "PC", choices) { platform = it }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      if (page > 0) TextButton(onClick = { page-- }) { Text(td("Back")) }
      Button(onClick = {
        if (page == 2) settings.finishOnboarding(name, platform) else page++
      }) { Text(t(if (page == 2) "onboardingStart" else "onboardingNext")) }
    }
  }
}

@Composable
fun ThemeScreen(nav: NavController) {
  val settings = LocalSettings.current
  DetailScreen(nav, t("theme")) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      for ((group, themes) in colorThemes.groupBy { it.group }) {
        if (group.isNotEmpty()) Text(t(group), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        for (theme in themes) {
          WFCard(onClick = { settings.updateColorTheme(theme.id) }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(t(theme.title), color = MaterialTheme.colorScheme.onSurface)
              RadioButton(selected = settings.colorTheme == theme.id, onClick = null)
            }
          }
        }
      }
    }
  }
}
