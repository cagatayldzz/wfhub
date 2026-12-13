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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import org.json.JSONArray
import uniffi.wfhub_core.ActivityEntry
import uniffi.wfhub_core.ActivityPage
import uniffi.wfhub_core.BuildProgress
import uniffi.wfhub_core.PageHero
import uniffi.wfhub_core.SubRow
import uniffi.wfhub_core.activityRoute
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.filterEntries
import uniffi.wfhub_core.parseActivity
import uniffi.wfhub_core.publicUrl

/** One flash sale of the raw answer (the core's entries do not carry the prices). */
private class FlashSale(val item: String, val discount: Int, val platinum: Int, val credits: Int, val expiry: String?)

private class ActivityData(val page: ActivityPage, val sales: List<FlashSale>, val stale: Boolean)

private fun flashSales(body: String): List<FlashSale> = runCatching {
  val array = JSONArray(body)
  (0 until array.length()).mapNotNull { array.optJSONObject(it) }.map {
    FlashSale(it.optString("item", "Item"), it.optInt("discount"), it.optInt("premiumOverride"), it.optInt("regularOverride"), it.optString("expiry").ifEmpty { null })
  }.sortedBy { it.expiry ?: "" }
}.getOrDefault(emptyList())

/** One world state endpoint: the Rust core reads the JSON into an `ActivityPage`, this only draws it. */
@Composable
fun ActivityScreen(nav: NavController, endpoint: String) {
  val settings = LocalSettings.current
  val route = activityRoute(endpoint, endpoint)
  val state = load(settings.platform to endpoint, refreshSeconds = 60) {
    val answer = WorldState.get(settings.platform, endpoint)
    val body = answer.body
    ActivityData(parseActivity(endpoint, body), if (endpoint == "flashSales") flashSales(body) else emptyList(), answer.stale)
  }
  DetailScreen(nav, td(route.title)) { LoadedContent(state) { data -> ActivityPageView(endpoint, data) } }
}

@Composable
private fun ActivityPageView(endpoint: String, data: ActivityData) {
  val page = data.page
  var query by rememberSaveable { mutableStateOf("") }
  var tier by rememberSaveable { mutableStateOf("All") }
  val entries = filterEntries(page.entries, query, tier)
  val sales = data.sales.filter { query.isEmpty() || it.item.contains(query, ignoreCase = true) }
  LazyColumn(contentPadding = PaddingValues(if (page.hero != null) 0.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (data.stale) item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
    page.hero?.let { hero -> item { Hero(hero) } }
    if (page.progress.isNotEmpty()) item { Text(t("constructionProgressDescription"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
    items(page.progress) { ProgressCard(it) }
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
    } else if (endpoint == "flashSales") {
      items(sales) { FlashSaleCard(it) }
    } else {
      if (entries.isEmpty() && page.progress.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
      items(entries) { if (endpoint == "news") NewsDetailRow(it) else EntryCard(it) }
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

@Composable
private fun ProgressCard(progress: BuildProgress) {
  WFCard(verticalSpacing = 12.dp) {
    Row(verticalAlignment = Alignment.Top) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(progress.title, style = MaterialTheme.typography.titleMedium)
        Text(progress.faction, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (progress.percent != null) Text("%.2f%%".format(progress.percent), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
      else Text(t("unavailable"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    progress.percent?.let { LinearProgressIndicator(progress = { (it / 100).toFloat() }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary) }
  }
}

/** A news item of the full list: the picture, the title in capitals and the date, as iOS's `NewsDetailRow`. */
@Composable
private fun NewsDetailRow(entry: ActivityEntry) {
  val uri = LocalUriHandler.current
  Column(
    Modifier.fillMaxWidth().padding(vertical = 6.dp).let { base -> entry.link?.let { link -> base.clickable { uri.openUri(link) } } ?: base },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    entry.image?.let { Artwork(it, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)), ContentScale.Crop) }
    Text(entry.title.uppercase(), style = MaterialTheme.typography.titleMedium)
    entry.date?.let { expiryUnix(it) }?.let { seconds ->
      val locale = java.util.Locale.forLanguageTag(LocalSettings.current.languageCode)
      val text = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", locale)
        .format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault()))
      Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** A flash sale: the item with its discount badge, the prices and the time left, as iOS's `FlashSaleCard`. */
@Composable
private fun FlashSaleCard(sale: FlashSale) {
  val theme = LocalColorTheme.current
  WFCard(verticalSpacing = 12.dp) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(sale.item, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
      if (sale.discount > 0) {
        Text("−${sale.discount}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = theme.onFace,
          modifier = Modifier.clip(CircleShape).background(theme.face).padding(horizontal = 8.dp, vertical = 5.dp))
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      if (sale.platinum > 0) CurrencyLabel("platinum", sale.platinum)
      if (sale.credits > 0) CurrencyLabel("credits", sale.credits)
      Box(Modifier.weight(1f))
      TimerLabel(sale.expiry)
    }
  }
}

@Composable
private fun CurrencyLabel(icon: String, value: Int) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Artwork(publicUrl("icons/$icon.png"), Modifier.size(16.dp))
    Text("%,d".format(value), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/** The generic card of iOS's `ActivityRow`. */
@Composable
private fun EntryCard(entry: ActivityEntry) {
  val uri = LocalUriHandler.current
  WFCard(onClick = entry.link?.let { link -> { uri.openUri(link) } }, verticalSpacing = 10.dp) {
    entry.image?.let { Artwork(it, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(5.dp)), ContentScale.Crop) }
    Row(verticalAlignment = Alignment.Top) {
      Text(td(entry.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
      entry.badge?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
    }
    entry.detail?.let { Text(td(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (isFuture(entry.expiry)) TimerLabel(entry.expiry)
    entry.fields.forEach { field ->
      Row {
        Text(td(field.label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(field.value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
      }
    }
    entry.sections.forEach { SubRowView(it) }
    entry.notes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
  }
}

/** A numbered mission (fissure variants) or a Baro item with its ducats. */
@Composable
private fun SubRowView(row: SubRow) {
  val theme = LocalColorTheme.current
  val ducats = row.trailing?.endsWith("◈") == true
  HorizontalDivider(Modifier.padding(vertical = 4.dp))
  Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!ducats) row.trailing?.let {
      Box(Modifier.size(26.dp).clip(CircleShape).background(theme.face), contentAlignment = Alignment.Center) {
        Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = theme.onFace)
      }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(row.title, fontSize = 15.sp, fontWeight = if (ducats) FontWeight.Normal else FontWeight.Bold)
      if (row.detail.isNotEmpty()) Text(row.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (ducats) row.trailing?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
  }
}
