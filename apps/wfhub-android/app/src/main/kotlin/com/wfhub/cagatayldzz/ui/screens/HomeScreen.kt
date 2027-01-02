package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import uniffi.wfhub_core.HomeResponse
import uniffi.wfhub_core.HomeState
import uniffi.wfhub_core.mergeHome
import uniffi.wfhub_core.alternativeProvider
import uniffi.wfhub_core.homeRequests
import uniffi.wfhub_core.parseHome

@Composable
fun HomeScreen(nav: NavController) {
  val settings = LocalSettings.current
  val language = settings.languageCode
  // What the screen showed last, with its platform: a section that fails to refresh keeps its last good value (marked stale), but
  // nothing of another platform is kept.
  val last = remember { arrayOfNulls<Pair<String, HomeState>>(1) }
  val state = load(Triple(settings.platform, language, settings.worldStateProvider), refreshSeconds = 60) {
    val platform = settings.platform
    val responses = coroutineScope {
      homeRequests(platform).map { request ->
        async {
          val endpoint = request.endpoint
          // The game state goes through the provider router (first party, fallback); the site's banners are a plain request.
          if (endpoint != null) {
            val answer = WorldState.getOrNull(platform, endpoint)
            HomeResponse(request.key, answer?.body, answer?.stale == true)
          } else {
            HomeResponse(request.key, Http.getOrNull(request.url), false)
          }
        }
      }.awaitAll()
    }
    val refreshed = parseHome(responses, language)
    val merged = last[0]?.let { (previousPlatform, previous) -> mergeHome(previous, refreshed, previousPlatform, platform) } ?: refreshed
    last[0] = platform to merged
    merged
  }
  val uri = LocalUriHandler.current
  var steelPath by rememberSaveable { mutableStateOf(false) }
  fun open(endpoint: String) = nav.navigate(Routes.activity(endpoint))

  LoadedContent(state) { home ->
    LazyColumn(
      Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { HomeHeader(settings.tennoName) }
      // The data source does not answer: choosing the other one loads the screen again through it.
      alternativeProvider(settings.worldStateProvider, home.failed)?.let { other ->
        item {
          WFCard(verticalSpacing = 10.dp) {
            Text(t("switchProviderTitle"), fontWeight = FontWeight.Bold)
            Text(t("switchProviderMessage"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { settings.updateWorldStateProvider(other) }) { Text(tf("switchProviderButton", WorldState.name(other))) }
          }
        }
      }
      items(home.banners.size) { index -> home.banners[index].let { banner -> HomeBannerCard(banner) { uri.openUri(banner.link) } } }
      if (home.cycles.isNotEmpty()) {
        item { HomeSectionHeader(t("homeWorlds")) { nav.navigate("cycles") } }
        item { HomeCycleStrip(home.cycles) { nav.navigate("cycles") } }
      }
      home.trader?.let { trader -> item { HomeTraderCard(trader) { open("voidTrader") } } }
      item { ChecklistCard { nav.navigate("checklist") } }
      if (home.sortie != null || home.archonHunt != null || home.steelPath != null) {
        item { HomeSectionHeader(t("homeToday")) }
        home.sortie?.let { sortie -> item { HomeHuntCard(td("Sortie"), sortie) { open("sortie") } } }
        home.archonHunt?.let { hunt -> item { HomeHuntCard(t("archonHunt"), hunt) { open("archonHunt") } } }
        home.steelPath?.let { honor -> item { HomeHonorCard(honor) { open("steelPath") } } }
      }
      if (home.fissures.isNotEmpty()) {
        item { HomeSectionHeader(t("fissures")) { open("fissures") } }
        item { HomeFissureGrid(home.fissures, steelPath, { steelPath = it }) { open("fissures") } }
      }
      home.circuit?.let { circuit ->
        item { HomeSectionHeader(t("homeCircuit")) }
        item { HomeCircuitCard(circuit) }
      }
      val alerts = home.alerts.filter { it.alert != null }.take(3)
      if (alerts.isNotEmpty()) {
        item { HomeSectionHeader(t("alerts")) { open("alerts") } }
        items(alerts.size) { index -> alerts[index].let { entry -> entry.alert?.let { AlertDetailCard(entry, it) } } }
      }
      if (home.events.isNotEmpty()) {
        item { HomeSectionHeader(t("events")) { open("events") } }
        items(home.events.size) { HomeEventCard(home.events[it]) }
      }
      home.nightwave?.let { nightwave -> item { HomeNightwaveCard(nightwave) { open("nightwave") } } }
      if (com.wfhub.cagatayldzz.ads.Ads.ready) {
        item { com.wfhub.cagatayldzz.ads.HomeAdBanner(Modifier.padding(vertical = 8.dp)) }
      }
      if (home.news.isNotEmpty()) {
        item { HomeSectionHeader(t("news")) { open("news") } }
        item { HomeNewsCarousel(home.news) { uri.openUri(it) } }
      }
      item { HomeSectionHeader(t("codex")) { nav.openTab("codex") } }
      item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          for (category in listOf("warframes", "primary", "secondary", "melee")) {
            HomeCodexTile(category, Modifier.weight(1f)) { nav.navigate(Routes.category(category)) }
          }
        }
      }
      if (home.stale.isNotEmpty()) {
        item {
          Text(t("showingLastKnownData"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
      }
      if (home.failed.isNotEmpty()) {
        item {
          Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("someContentFailedToLoad"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = state.reload) { Text(t("retry")) }
          }
        }
      }
    }
  }
}
