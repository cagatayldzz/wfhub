package com.wfhub.cagatayldzz.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import uniffi.wfhub_core.MarketItem
import uniffi.wfhub_core.marketHeaders
import uniffi.wfhub_core.marketTopUrl
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.MarketBook
import uniffi.wfhub_core.OrderRow
import uniffi.wfhub_core.marketItemsUrl
import uniffi.wfhub_core.marketOrdersUrl

/** Keeps the item catalogue for both market screens, so it is only downloaded again once an hour. */
private val book = MarketBook()

private suspend fun loadCatalogue(headers: Map<String, String>) {
  val now = System.currentTimeMillis() / 1000
  if (book.needsCatalogue(now)) book.setCatalogue(Http.get(marketItemsUrl(), headers), now)
}

@Composable
fun MarketScreen(nav: NavController) {
  var type by rememberSaveable { mutableStateOf("sell") }
  var query by rememberSaveable { mutableStateOf("") }
  val platform = LocalSettings.current.platform
  val state = load(platform, refreshSeconds = 60) {
    val headers = marketHeaders(platform)
    val orders = Http.get(marketOrdersUrl(), headers)
    loadCatalogue(headers)
    book.rows(orders)
  }
  Column(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp)) {
    ScreenTitle(t("market"))
    SearchField(query, { query = it })
    val searching = query.isNotBlank()
    if (!searching) SegmentedControl(listOf("sell", "buy").map { it to t(it) }, type, Modifier.padding(vertical = 8.dp)) { type = it }
    LoadedContent(state, Modifier.padding(top = if (searching) 10.dp else 0.dp)) { rows ->
      LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (searching) {
          val found = book.search(query)
          if (found.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
          items(found) { hit -> ResultCard(hit) { nav.navigate(Routes.marketItem(hit.slug)) } }
        } else {
          items(if (type == "sell") rows.sell else rows.buy) { row ->
            OrderCard(row, row.slug?.let { slug -> { nav.navigate(Routes.marketItem(slug)) } })
          }
        }
      }
    }
  }
}

/** An item of the market: the best orders of the players who are online. */
@Composable
fun MarketItemScreen(nav: NavController, slug: String) {
  var type by rememberSaveable { mutableStateOf("sell") }
  var chosen by rememberSaveable { mutableStateOf<String?>(null) }
  val platform = LocalSettings.current.platform
  val catalogue = load(platform) {
    loadCatalogue(marketHeaders(platform))
    book.item(slug) ?: error("unknown market item")
  }
  DetailScreen(nav, catalogue.value?.name.orEmpty()) {
    LoadedContent(catalogue) { item ->
      val variant = chosen ?: item.variants.firstOrNull()?.query.orEmpty()
      val orders = load(variant to platform, refreshSeconds = 60) {
        book.topRows(slug, Http.get(marketTopUrl(slug, variant), marketHeaders(platform)))
      }
      val uri = LocalUriHandler.current
      val rows = orders.value
      LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Artwork(item.icon, Modifier.size(88.dp).clip(RoundedCornerShape(10.dp)).background(WF.artwork).padding(8.dp))
            Column {
              Text(item.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
              TextButton(onClick = { uri.openUri(item.link) }, contentPadding = PaddingValues(0.dp)) { Text(t("openOnMarket")) }
              item.codex?.let { codex ->
                TextButton(onClick = { nav.navigate(Routes.item(codex.category, codex.slug)) }, contentPadding = PaddingValues(0.dp)) { Text(t("codex")) }
              }
            }
          }
        }
        if (item.variants.isNotEmpty()) item { SegmentedControl(item.variants.map { it.query to it.label }, variant) { chosen = it } }
        item { SegmentedControl(listOf("sell", "buy").map { it to t(it) }, type) { type = it } }
        if (rows != null) {
          val list = if (type == "sell") rows.sell else rows.buy
          if (list.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
          items(list) { row -> OrderCard(row) }
        } else if (orders.error != null) {
          item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
              Text(t(orders.error), color = MaterialTheme.colorScheme.onSurfaceVariant)
              TextButton(onClick = orders.reload) { Text(t("retry")) }
            }
          }
        } else {
          item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(32.dp)) } }
        }
      }
    }
  }
}

@Composable
private fun ResultCard(item: MarketItem, open: () -> Unit) {
  WFCard(onClick = open, padding = 10.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Artwork(item.icon, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(WF.artwork).padding(4.dp))
      Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun OrderCard(row: OrderRow, open: (() -> Unit)? = null) {
  WFCard(onClick = open, padding = 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Artwork(row.icon, Modifier.size(76.dp).clip(RoundedCornerShape(10.dp)).background(WF.artwork).padding(8.dp))
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(row.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(row.user, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text(listOfNotNull(row.variant, "×${row.quantity}").joinToString(" · "), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Filled.Diamond, contentDescription = null, modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.primary)
          Text("${row.platinum}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Text(t("platinum"), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    CopyMessageButton(row.whisper)
  }
}

@Composable
private fun CopyMessageButton(message: String) {
  val context = LocalContext.current
  // What was copied, so that a card that now shows another order does not say it was.
  var copied by remember { mutableStateOf<String?>(null) }
  OutlinedButton(
    onClick = {
      context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("warframe.market", message))
      copied = message
    },
    modifier = Modifier.fillMaxWidth(),
  ) { Text(t(if (copied == message) "messageCopied" else "copyMessage"), fontSize = 12.sp) }
}
