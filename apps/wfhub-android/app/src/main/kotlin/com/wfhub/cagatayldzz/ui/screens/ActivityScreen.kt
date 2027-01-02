package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.ActivityPage
import uniffi.wfhub_core.PageHero
import uniffi.wfhub_core.SubRow
import uniffi.wfhub_core.activityRoute
import uniffi.wfhub_core.filterEntries
import uniffi.wfhub_core.parseActivity
import uniffi.wfhub_core.parseFeed

private class ActivityData(val page: ActivityPage, val body: String, val stale: Boolean)

/** One world state endpoint: the Rust core reads the JSON into an `ActivityPage`, this only draws it. */
@Composable
fun ActivityScreen(nav: NavController, endpoint: String) {
  if (endpoint == "voidTrader") return TraderScreen(nav)
  if (endpoint == "archonHunt") return HuntScreen(nav)
  val settings = LocalSettings.current
  val route = activityRoute(endpoint, endpoint)
  val state = load(settings.platform to endpoint, refreshSeconds = 60) {
    val answer = WorldState.get(settings.platform, endpoint)
    val body = answer.body
    ActivityData(parseActivity(endpoint, body), body, answer.stale)
  }
  DetailScreen(nav, td(route.title)) { LoadedContent(state) { data -> ActivityPageView(endpoint, data) } }
}

@Composable
private fun ActivityPageView(endpoint: String, data: ActivityData) {
  val page = data.page
  var query by rememberSaveable { mutableStateOf("") }
  var tier by rememberSaveable { mutableStateOf("All") }
  val entries = filterEntries(page.entries, query, tier)
  // Nightwave and alerts have layouts of their own; every other activity is a list of `FeedDetailCard`.
  val isFeed = endpoint != "nightwave" && endpoint != "alerts"
  val language = LocalSettings.current.languageCode
  val feed = remember(data.body, language) {
    if (isFeed) runCatching { parseFeed(endpoint, data.body, language, System.currentTimeMillis() / 1000) }.getOrDefault(emptyList()) else emptyList()
  }
  val cards = feed.filter { (tier == "All" || it.tier.equals(tier, ignoreCase = true)) && (query.isEmpty() || it.search.contains(query.lowercase())) }
  LazyColumn(contentPadding = PaddingValues(if (page.hero != null) 0.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (data.stale) item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
    page.hero?.let { hero -> item { Hero(hero) } }
    if (page.tiers.isNotEmpty()) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(page.tiers) { name -> TierChip(td(if (name == "All") "All" else name.uppercase()), tier == name) { tier = name } }
        }
      }
    }
    if (page.searchable) item { SearchField(query, { query = it }) }
    if (endpoint == "nightwave") {
      items(entries.flatMap { it.sections }) { NightwaveRow(it) }
    } else {
      if (if (isFeed) cards.isEmpty() else entries.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
      if (isFeed) {
        items(cards) { card ->
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            card.section?.takeIf { query.isEmpty() }?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp)) }
            FeedDetailCard(card)
          }
        }
      } else {
        items(entries) { entry -> entry.alert?.let { AlertDetailCard(entry, it) } }
      }
    }
  }
}

@Composable
private fun TierChip(label: String, selected: Boolean, onClick: () -> Unit) {
  Text(
    label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
    color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.clip(CircleShape)
      .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
  )
}

/** The Nightwave header: the full width picture with the season and its countdown. */
@Composable
private fun Hero(hero: PageHero) {
  Box(Modifier.fillMaxWidth()) {
    Artwork(hero.image, Modifier.matchParentSize(), ContentScale.Crop)
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)))
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(t("nightwave").uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
      hero.season?.let { Text(tf("seasonNumber", it), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White) }
      Countdown(hero.expiry, color = Color.White)
    }
  }
}

/** A Nightwave challenge: a dark tile with the picture and the points, then the title, the kind and the text. */
@Composable
private fun NightwaveRow(row: SubRow) {
  val shape = RoundedCornerShape(8.dp)
  Row(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(IntrinsicSize.Min).clip(shape).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), shape)) {
    Box(
      Modifier.width(80.dp).fillMaxHeight().background(Brush.verticalGradient(listOf(Color.Black, Color(0xFF262E33), Color(0xFF141414)))),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Artwork(row.image, Modifier.align(Alignment.Center).size(56.dp), colorFilter = null)
      row.trailing?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 5.dp)) }
    }
    Column(Modifier.weight(1f).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(row.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
      row.kind?.let { Text(td(it), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
      Text(row.detail, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
  }
}
