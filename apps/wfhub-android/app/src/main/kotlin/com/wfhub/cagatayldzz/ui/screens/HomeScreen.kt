package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
import uniffi.wfhub_core.AlertCard
import uniffi.wfhub_core.EventCard
import uniffi.wfhub_core.HomeBanner
import uniffi.wfhub_core.HomeResponse
import uniffi.wfhub_core.HomeState
import uniffi.wfhub_core.mergeHome
import uniffi.wfhub_core.NewsCard
import uniffi.wfhub_core.alternativeProvider
import uniffi.wfhub_core.categoryImageUrl
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.homeRequests
import uniffi.wfhub_core.parseHome
import uniffi.wfhub_core.publicUrl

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

  LoadedContent(state) { home ->
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
      item { Text("${t("welcome")}, ${settings.tennoName}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)) }
      // The data source does not answer: choosing the other one loads the screen again through it.
      alternativeProvider(settings.worldStateProvider, home.failed)?.let { other ->
        item {
          WFCard(Modifier.padding(bottom = 12.dp), verticalSpacing = 10.dp) {
            Text(t("switchProviderTitle"), fontWeight = FontWeight.Bold)
            Text(t("switchProviderMessage"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { settings.updateWorldStateProvider(other) }) { Text(tf("switchProviderButton", WorldState.name(other))) }
          }
        }
      }
      item { ChecklistCard { nav.navigate("checklist") } }
      items(home.banners.size) { index -> home.banners[index].let { Banner(it.image, it.title, null, null) { uri.openUri(it.link) } } }
      home.nightwave?.let { nightwave ->
        item {
          // As on iOS: plain text, no card, with a divider below.
          Column(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.activity("nightwave")) }.padding(horizontal = 4.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("nightwave").uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            Text(tf("seasonNumber", nightwave.season ?: 0))
            Countdown(nightwave.expiry)
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
      if (home.events.isNotEmpty()) {
        item { SectionHeader(t("events"), t("latestEvents")) { nav.navigate(Routes.activity("events")) } }
        items(home.events.size) { EventRow(home.events[it]) }
      }
      if (com.wfhub.cagatayldzz.ads.Ads.ready) {
        item { com.wfhub.cagatayldzz.ads.HomeAdBanner(Modifier.padding(top = 24.dp, bottom = 8.dp)) }
      }
      if (home.news.isNotEmpty()) {
        item { SectionHeader(t("news"), t("latestNews")) { nav.navigate(Routes.activity("news")) } }
        items(home.news.size) { NewsRow(home.news[it], it + 1) { link -> uri.openUri(link) } }
      }
      home.trader?.let { trader ->
        item {
          Banner(publicUrl("sections/baro-ki-teer.png"), "Baro Ki'Teer", trader.location, trader.expiry, 140.dp) { nav.navigate(Routes.activity("voidTrader")) }
        }
      }
      if (home.alerts.isNotEmpty()) {
        item { SectionHeader(t("activities"), t("latestActivities")) { nav.navigate(Routes.activity("alerts")) } }
        items(home.alerts.size) { AlertRow(home.alerts[it]) }
      }
      item {
        SectionHeader(t("codex"), t("codexContent")) { nav.navigate("catalogue") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          for (category in listOf("warframes", "secondary")) {
            Box(Modifier.weight(1f)) { ArtworkCard(t(category), categoryImageUrl(category)) { nav.navigate(Routes.category(category)) } }
          }
        }
      }
      if (home.stale.isNotEmpty()) {
        item {
          Text(t("showingLastKnownData"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
        }
      }
      if (home.failed.isNotEmpty()) {
        item {
          Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("someContentFailedToLoad"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = state.reload) { Text(t("retry")) }
          }
        }
      }
    }
  }
}

@Composable
private fun Banner(image: String?, title: String, subtitle: String?, expiry: String?, height: Dp = 110.dp, onClick: () -> Unit) {
  Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(height).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
    Artwork(image, Modifier.matchParentSize(), ContentScale.Crop, Alignment.CenterStart)
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)))
    Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(title.uppercase(), fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
      if (!subtitle.isNullOrEmpty()) Text(subtitle, color = Color.White)
      if (expiry != null && expiryUnix(expiry) != null) Countdown(expiry, color = Color.White)
    }
  }
}

@Composable
private fun EventRow(event: EventCard) {
  WFCard(Modifier.padding(vertical = 6.dp)) {
    Row {
      Text(event.title, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
      event.progress?.let { Text("%.2f%%".format(it), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
    }
    Row {
      Text(event.node, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
      Countdown(event.expiry)
    }
  }
}

@Composable
private fun AlertRow(alert: AlertCard) {
  WFCard(Modifier.padding(vertical = 6.dp)) {
    Text(alert.title, fontWeight = FontWeight.Bold)
    Row {
      Text(alert.rewards, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
      Countdown(alert.expiry)
    }
  }
}

@Composable
private fun NewsRow(item: NewsCard, index: Int, open: (String) -> Unit) {
  Column(
    Modifier.padding(vertical = 8.dp).let { base -> item.link?.let { link -> base.clickable { open(link) } } ?: base },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box {
      Artwork(item.image, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(5.dp)), ContentScale.Crop)
      Box(Modifier.padding(10.dp).size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("$index", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      }
    }
    Text(item.title.uppercase(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    // As on iOS: the date and time under the title, in the app's language ("7 Ara 2026 23:15").
    item.date?.let { expiryUnix(it) }?.let { seconds ->
      val locale = java.util.Locale.forLanguageTag(LocalSettings.current.languageCode)
      val text = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", locale)
        .format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault()))
      Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
