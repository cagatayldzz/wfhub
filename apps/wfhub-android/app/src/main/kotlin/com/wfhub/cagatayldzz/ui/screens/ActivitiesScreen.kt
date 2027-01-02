package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.ActivityStatus
import uniffi.wfhub_core.HomeState
import uniffi.wfhub_core.Route
import uniffi.wfhub_core.TraderSummary
import uniffi.wfhub_core.activityImageUrl
import uniffi.wfhub_core.activitySections
import uniffi.wfhub_core.activityStatus
import uniffi.wfhub_core.homeRequests
import uniffi.wfhub_core.mergeHome
import uniffi.wfhub_core.parseHome

/**
 * The Activities tab, as iOS's `ActivitiesView`: Baro Ki'Teer on top, then every screen in the sections of the core, each tile
 * saying what is open there right now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitiesScreen(nav: NavController) {
  val settings = LocalSettings.current
  val language = settings.languageCode
  val sections = remember { activitySections() }
  // What the tiles showed last, with its platform, as on the Home screen.
  val last = remember { arrayOfNulls<Pair<String, HomeState>>(1) }
  // The tiles work without their status, so a failure stays silent here; the screen behind a tile reports it.
  val state = load(Triple(settings.platform, language, settings.worldStateProvider), refreshSeconds = 60) {
    val platform = settings.platform
    // The tiles show no news and no banners.
    val requests = homeRequests(platform).filter { it.key != "news" && it.key != "banners" }
    val refreshed = parseHome(homeResponses(platform, requests), language)
    val merged = last[0]?.let { (previousPlatform, previous) -> mergeHome(previous, refreshed, previousPlatform, platform) } ?: refreshed
    last[0] = platform to merged
    merged
  }
  val home = state.value
  fun open(endpoint: String) = nav.navigate(if (endpoint == "cycles") "cycles" else Routes.activity(endpoint))

  PullToRefreshBox(isRefreshing = state.loading && home != null, onRefresh = state.reload) {
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      item { ScreenTitle(t("activities")) }
      item { HomeTraderCard(home?.trader ?: TraderSummary(null, null, null)) { open("voidTrader") } }
      sections.forEach { section ->
        item { HomeSectionHeader(t(section.titleKey)) }
        items(section.routes.chunked(2)) { pair ->
          // Both tiles of a row as tall as the taller one.
          Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { route ->
              val status = home?.let { activityStatus(it, route.endpoint, System.currentTimeMillis() / 1000) }
              ActivityTile(route, status, Modifier.weight(1f).fillMaxHeight()) { open(route.endpoint) }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun ActivityTile(route: Route, status: ActivityStatus?, modifier: Modifier, onClick: () -> Unit) {
  val accent = MaterialTheme.colorScheme.primary
  val dim = MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(Modifier.fillMaxWidth()) {
      Artwork(activityImageUrl(route.endpoint), Modifier.size(44.dp), colorFilter = themePictureFilter())
      Spacer(Modifier.weight(1f))
      status?.count?.let { count ->
        Box(Modifier.clip(CircleShape).background(accent.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
          Text(count.toString(), fontSize = 14.sp, fontWeight = FontWeight.Black, color = accent)
        }
      }
    }
    Text(td(route.title), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
    Column {
      status?.detail?.let { Text(td(it), fontSize = 12.sp, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
      status?.expiry?.let { HomeTimer(it, color = accent, fontSize = 12) }
    }
  }
}
