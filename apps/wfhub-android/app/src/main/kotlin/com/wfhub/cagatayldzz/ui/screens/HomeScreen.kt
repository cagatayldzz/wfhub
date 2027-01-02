package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.HomeBlock
import com.wfhub.cagatayldzz.data.HomeLayout
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import uniffi.wfhub_core.HomeRequest
import uniffi.wfhub_core.HomeResponse
import uniffi.wfhub_core.HomeState
import uniffi.wfhub_core.mergeHome
import uniffi.wfhub_core.alternativeProvider
import uniffi.wfhub_core.expiryUnix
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
    val responses = homeResponses(platform, homeRequests(platform))
    val refreshed = parseHome(responses, language)
    val merged = last[0]?.let { (previousPlatform, previous) -> mergeHome(previous, refreshed, previousPlatform, platform) } ?: refreshed
    last[0] = platform to merged
    merged
  }
  val uri = LocalUriHandler.current
  fun open(endpoint: String) = nav.navigate(Routes.activity(endpoint))

  // Until the first answer the screen keeps its shape, instead of filling up piece by piece.
  if (state.value == null && state.loading) {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
      item { HomeHeader(settings.tennoName) }
      item { HomeSkeleton() }
    }
    return
  }

  LoadedContent(state) { home ->
    LazyColumn(
      Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(28.dp),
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
      // The parts in the order the user chose (`EditHomeScreen`), without the hidden ones.
      HomeLayout.of(settings.homeLayout).visible.forEach { part ->
        when (part) {
          HomeBlock.Worlds -> {
            if (home.cycles.isNotEmpty()) {
              item {
                Block(t("homeWorlds"), { nav.navigate("cycles") }) { HomeCycleStrip(home.cycles) { nav.navigate("cycles") } }
              }
            }
          }
          HomeBlock.Today -> {
            item {
              Block(t("homeToday")) {
                HomeRows {
                  home.sortie?.let { sortie ->
                    HomeHuntRow(td("Sortie"), Icons.Outlined.MyLocation, sortie) { open("sortie") }
                    HomeDivider()
                  }
                  home.archonHunt?.let { hunt ->
                    HomeHuntRow(t("archonHunt"), Icons.Outlined.Diamond, hunt) { open("archonHunt") }
                    HomeDivider()
                  }
                  home.steelPath?.let { honor ->
                    // Steel Essence is what Teshin takes.
                    HomeRow(honor.reward, "${t("homeTeshin")} · ${honor.cost} Steel Essence", Icons.Outlined.Shield, onClick = { open("steelPath") }) {
                      HomeTimer(honor.expiry, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HomeDivider()
                  }
                  home.circuit?.let { circuit ->
                    HomeRow(t("homeCircuit"), circuit.warframes.ifEmpty { circuit.weapons }.joinToString(" · "), Icons.Outlined.Autorenew)
                    HomeDivider()
                  }
                  ChecklistRow { nav.navigate("checklist") }
                }
              }
            }
          }
          HomeBlock.Mastery -> {
            item {
              HomeRows {
                HomeRow(t("masteryRankChecklist"), "", Icons.Outlined.Checklist, onClick = { nav.navigate("mastery") }) {
                  Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
          HomeBlock.Trader -> {
            home.trader?.let { trader -> item { HomeTraderCard(trader) { open("voidTrader") } } }
          }
          HomeBlock.Alerts -> {
            val alerts = home.alerts.filter { it.alert != null }.take(2)
            if (alerts.isNotEmpty()) {
              item {
                Block(t("alerts"), { open("alerts") }) {
                  HomeRows {
                    alerts.forEachIndexed { index, entry ->
                      if (index > 0) HomeDivider()
                      entry.alert?.let { AlertHomeRow(entry, it) }
                    }
                  }
                }
              }
            }
          }
          HomeBlock.Events -> {
            if (home.events.isNotEmpty()) {
              item {
                Block(t("events"), { open("events") }) {
                  HomeRows {
                    home.events.take(3).forEachIndexed { index, event ->
                      if (index > 0) HomeDivider(14.dp)
                      val detail = listOfNotNull(event.node, event.progress?.let { "%.0f%%".format(it) }).joinToString(" · ")
                      HomeRow(event.title, detail) { HomeTimer(event.expiry, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                  }
                }
              }
            }
          }
          HomeBlock.News -> {
            // The three newest; the rest is behind "View all".
            if (home.news.isNotEmpty()) {
              item {
                Block(t("news"), { open("news") }) {
                  HomeRows {
                    home.news.take(3).forEachIndexed { index, item ->
                      if (index > 0) HomeDivider(14.dp)
                      val date = item.date?.let { expiryUnix(it) }?.let { seconds ->
                        val locale = java.util.Locale.forLanguageTag(language)
                        java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", locale)
                          .format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault()))
                      }
                      HomeRow(item.title, date.orEmpty(), onClick = item.link?.let { link -> { uri.openUri(link) } })
                    }
                  }
                }
              }
            }
          }
        }
      }
      if (com.wfhub.cagatayldzz.ads.Ads.ready) {
        item { com.wfhub.cagatayldzz.ads.HomeAdBanner() }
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

/** A titled part of the Home screen. */
@Composable
private fun Block(title: String, onViewAll: (() -> Unit)? = null, content: @Composable () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    HomeSectionHeader(title, top = 0.dp, onViewAll = onViewAll)
    content()
  }
}

/** Makes the requests of the core (`home_requests`) at once; a request that fails has no body. */
internal suspend fun homeResponses(platform: String, requests: List<HomeRequest>): List<HomeResponse> = coroutineScope {
  requests.map { request ->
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
