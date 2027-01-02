package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.wfhub_core.BestPrices
import uniffi.wfhub_core.MarketBook
import uniffi.wfhub_core.MarketItem
import uniffi.wfhub_core.MarketSet
import uniffi.wfhub_core.bestPrices
import uniffi.wfhub_core.favoriteSlugs
import uniffi.wfhub_core.marketHeaders
import uniffi.wfhub_core.marketItemsUrl
import uniffi.wfhub_core.marketSetUrl
import uniffi.wfhub_core.marketTopUrl

/** What the market screens share: one catalogue, and one pace for the requests. */
internal object Market {
  val book = MarketBook()
  private val gate = Mutex()
  private var next = 0L

  /** The market allows three requests a second, so each one waits for its turn. */
  suspend fun fetch(url: String, platform: String): String {
    gate.withLock {
      delay(next - System.currentTimeMillis())
      next = System.currentTimeMillis() + 350
    }
    return Http.get(url, marketHeaders(platform))
  }

  suspend fun loadCatalogue(platform: String) {
    val now = System.currentTimeMillis() / 1000
    if (book.needsCatalogue(now)) book.setCatalogue(fetch(marketItemsUrl(), platform), now)
  }

  suspend fun prices(item: MarketItem, platform: String): BestPrices =
    bestPrices(book.topRows(item.slug, fetch(marketTopUrl(item.slug, item.variants.firstOrNull()?.query.orEmpty()), platform)))
}

/** A price that does not load stays a dash, it does not fail the screen around it. */
private suspend fun quietly(block: suspend () -> Unit) {
  try {
    block()
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
  }
}

internal fun platinumText(value: Long?): String = value?.let { "${it}p" } ?: "–"

/** The favorite items and their prices, refreshed every minute. */
@Composable
internal fun rememberFavorites(stored: String, platform: String): Pair<List<MarketItem>, Map<String, BestPrices>> {
  var items by remember { mutableStateOf(emptyList<MarketItem>()) }
  val prices = remember(platform) { mutableStateMapOf<String, BestPrices>() }
  LaunchedEffect(stored, platform) {
    while (true) {
      quietly {
        if (stored.isNotEmpty()) Market.loadCatalogue(platform)
        items = favoriteSlugs(stored).mapNotNull { Market.book.item(it) }
        items.forEach { prices[it.slug] = Market.prices(it, platform) }
      }
      delay(60_000)
    }
  }
  return items to prices
}

/** The market item of a Codex entry and its prices; `null` for an entry the market does not trade. */
@Composable
internal fun rememberCodexPrice(category: String, slug: String, platform: String): Pair<MarketItem, BestPrices?>? {
  var item by remember { mutableStateOf<MarketItem?>(null) }
  var prices by remember(platform) { mutableStateOf<BestPrices?>(null) }
  LaunchedEffect(category, slug, platform) {
    quietly {
      Market.loadCatalogue(platform)
      item = Market.book.itemForCodex(category, slug)
      prices = item?.let { Market.prices(it, platform) }
    }
  }
  return item?.let { it to prices }
}

/** The set of an item with the prices of the set and of each part, as they arrive. */
@Composable
internal fun rememberSet(slug: String, platform: String): Pair<MarketSet?, Map<String, BestPrices>> {
  var set by remember { mutableStateOf<MarketSet?>(null) }
  val prices = remember(platform) { mutableStateMapOf<String, BestPrices>() }
  LaunchedEffect(slug, platform) {
    quietly {
      Market.loadCatalogue(platform)
      set = Market.book.setOf(Market.fetch(marketSetUrl(slug), platform))
      set?.let { found -> (listOf(found.set) + found.parts.map { it.item }).forEach { prices[it.slug] = Market.prices(it, platform) } }
    }
  }
  return set to prices
}

/** `count` rows of the market in one rounded card, as the groups of the settings; each row is an item of the list. */
internal fun LazyListScope.marketGroup(count: Int, row: @Composable (Int) -> Unit) {
  items(count) { index ->
    val top = if (index == 0) 12.dp else 0.dp
    val bottom = if (index == count - 1) 12.dp else 0.dp
    Column(Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).background(MaterialTheme.colorScheme.surfaceVariant)) {
      if (index > 0) HorizontalDivider(Modifier.padding(start = 12.dp))
      row(index)
    }
  }
}

@Composable
internal fun MarketIcon(url: String?) {
  Artwork(url, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(WF.artwork).padding(4.dp))
}

/** A price in platinum, a dash while there is none. */
@Composable
internal fun PlatinumLabel(value: Long?, size: Int) {
  val accent = MaterialTheme.colorScheme.primary
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Icon(Icons.Filled.Diamond, contentDescription = t("platinum"), tint = accent, modifier = Modifier.size((size * 0.65f).dp))
    Text(value?.toString() ?: "–", fontSize = size.sp, fontWeight = FontWeight.Black, color = accent)
  }
}

/** An item with its best prices, opening its market page. A row of a group. */
@Composable
internal fun MarketPriceRow(item: MarketItem, prices: BestPrices?, quantity: Long = 1, open: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = open).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    MarketIcon(item.icon)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(if (quantity > 1) "$quantity× ${item.name}" else item.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
      Text(
        listOfNotNull(item.variants.firstOrNull()?.label, "${t("buy")} ${platinumText(prices?.buy)}").joinToString(" · "),
        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Column(horizontalAlignment = Alignment.End) {
      PlatinumLabel(prices?.sell, 17)
      Text(t("sell"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
  }
}

/** A search hit: the item without prices. */
@Composable
internal fun ResultRow(item: MarketItem, open: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = open).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    MarketIcon(item.icon)
    Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
  }
}

/** A favorite with its prices, one of the row on top of the market. */
@Composable
internal fun FavoriteTile(item: MarketItem, prices: BestPrices?, open: () -> Unit) {
  Column(
    Modifier.width(144.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = open).padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Artwork(item.icon, Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(8.dp)).background(WF.artwork).padding(8.dp))
    // Two lines are kept, so that the tiles are equally tall.
    Text(item.name, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    PlatinumLabel(prices?.sell, 20)
    Text("${t("buy")} ${platinumText(prices?.buy)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
