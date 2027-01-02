package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.TraderItem
import uniffi.wfhub_core.TraderPage
import uniffi.wfhub_core.TraderPhase
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.filterTraderItems
import uniffi.wfhub_core.parseTrader
import uniffi.wfhub_core.publicUrl

private class TraderData(val page: TraderPage, val stale: Boolean)

/** Baro Ki'Teer: the state of the visit, then, while in a relay, the goods by category. */
@Composable
fun TraderScreen(nav: NavController) {
  val settings = LocalSettings.current
  val state = load(settings.platform to "voidTrader", refreshSeconds = 60) {
    val answer = WorldState.get(settings.platform, "voidTrader")
    TraderData(parseTrader(answer.body, System.currentTimeMillis() / 1000), answer.stale)
  }
  DetailScreen(nav, "Baro Ki'Teer") { LoadedContent(state) { TraderPageView(it) } }
}

@Composable
private fun TraderPageView(data: TraderData) {
  val page = data.page
  var query by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf("") }
  // A category that is gone after a refresh does not leave the list empty.
  val selected = category.takeIf { it in page.categories } ?: ""
  val groups = filterTraderItems(page.items, query, selected).groupBy { it.category }
  LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (data.stale) item { Note(t("showingLastKnownData")) }
    item { TraderHeader(page) }
    if (page.phase == TraderPhase.COMING) item { Note(t("baroInventoryLater")) }
    if (page.phase == TraderPhase.HERE && page.items.isEmpty()) item { Note(t("baroInventoryEmpty")) }
    if (page.items.isNotEmpty()) {
      item { SearchField(query, { query = it }) }
      if (page.categories.size > 1) item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item { CategoryChip("${td("All")} ${page.items.size}", selected.isEmpty()) { category = "" } }
          items(page.categories) { key ->
            CategoryChip("${t(key)} ${page.items.count { it.category == key }}", selected == key) { category = key }
          }
        }
      }
      if (groups.isEmpty()) item { Note(t("noDataFound")) }
      groups.forEach { (key, goods) ->
        if (page.categories.size > 1) item { Text(t(key), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
        items(goods) { TraderItemRow(it) }
      }
    }
  }
}

@Composable
private fun Note(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

/** The picture with the state, the countdown to its next change, the relay and the dates of the visit. */
@Composable
private fun TraderHeader(page: TraderPage) {
  val here = page.phase == TraderPhase.HERE
  val next = if (here) page.leaves else page.arrives.takeIf { page.phase == TraderPhase.COMING }
  Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
    Artwork(publicUrl("sections/baro-ki-teer.png"), Modifier.matchParentSize(), ContentScale.Crop)
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.6f)))
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val phaseKey = when (page.phase) {
        TraderPhase.COMING -> "baroComing"
        TraderPhase.HERE -> "baroHere"
        TraderPhase.GONE -> "baroGone"
        TraderPhase.UNKNOWN -> "baroUnknown"
      }
      Text(t(phaseKey).uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
      if (next != null) {
        Text(t(if (here) "widgetBaroLeaves" else "widgetBaroArrives"), fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
        Box(Modifier.padding(bottom = 4.dp)) { Countdown(next, color = Color.White) }
      }
      if (page.phase == TraderPhase.COMING || here) {
        page.location?.let { Text(it, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
        DateRow(t("baroArrival"), page.arrives)
        DateRow(t("baroDeparture"), page.leaves)
      }
    }
  }
}

@Composable
private fun DateRow(label: String, date: String?) {
  val seconds = date?.let { expiryUnix(it) } ?: return
  val locale = java.util.Locale.forLanguageTag(LocalSettings.current.languageCode)
  val text = java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm", locale)
    .format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault()))
  Row(Modifier.fillMaxWidth()) {
    Text(label, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
  }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
  Text(
    label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
    color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.clip(CircleShape)
      .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
  )
}

@Composable
private fun TraderItemRow(item: TraderItem) {
  WFCard(padding = 14.dp) {
    Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Text("${item.ducats} ◈", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
      if (item.credits > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Artwork(publicUrl("icons/credits.png"), Modifier.size(14.dp))
        Text("%,d".format(item.credits), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
