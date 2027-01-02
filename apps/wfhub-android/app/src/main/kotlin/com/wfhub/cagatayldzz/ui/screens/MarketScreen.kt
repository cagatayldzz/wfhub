package com.wfhub.cagatayldzz.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.OrderRow
import uniffi.wfhub_core.bestPrices
import uniffi.wfhub_core.favoriteSlugs
import uniffi.wfhub_core.marketOrdersUrl
import uniffi.wfhub_core.marketTopUrl
import uniffi.wfhub_core.partsTotal
import uniffi.wfhub_core.toggleFavorite

/** The market tab, as iOS's `MarketView`: search, the favorites side by side, then the latest orders. */
@Composable
fun MarketScreen(nav: NavController) {
  var type by rememberSaveable { mutableStateOf("sell") }
  var query by rememberSaveable { mutableStateOf("") }
  val settings = LocalSettings.current
  val platform = settings.platform
  val (favorites, favoritePrices) = rememberFavorites(settings.marketFavorites, platform)
  val state = load(platform, refreshSeconds = 60) {
    val orders = Market.fetch(marketOrdersUrl(), platform)
    Market.loadCatalogue(platform)
    Market.book.rows(orders)
  }
  fun open(slug: String) = nav.navigate(Routes.marketItem(slug))

  Column(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp)) {
    ScreenTitle(t("market"))
    SearchField(query, { query = it })
    LoadedContent(state, Modifier.padding(top = 10.dp)) { rows ->
      LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        if (query.isNotBlank()) {
          val found = Market.book.search(query)
          if (found.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
          marketGroup(found.size) { index -> found[index].let { hit -> ResultRow(hit) { open(hit.slug) } } }
        } else {
          if (favorites.isNotEmpty()) {
            item { HomeSectionHeader(t("favorites")) }
            item {
              Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                favorites.forEach { favorite -> FavoriteTile(favorite, favoritePrices[favorite.slug]) { open(favorite.slug) } }
              }
            }
          }
          item { HomeSectionHeader(t("recentOrders")) }
          item { SegmentedControl(listOf("sell", "buy").map { it to t(it) }, type, Modifier.padding(vertical = 10.dp)) { type = it } }
          val list = if (type == "sell") rows.sell else rows.buy
          if (list.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
          marketGroup(list.size) { index -> list[index].let { row -> OrderLine(row, showsItem = true, row.slug?.let { slug -> { open(slug) } }) } }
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
  val settings = LocalSettings.current
  val platform = settings.platform
  val (set, setPrices) = rememberSet(slug, platform)
  val catalogue = load(platform) {
    Market.loadCatalogue(platform)
    Market.book.item(slug) ?: error("unknown market item")
  }
  val isFavorite = slug in favoriteSlugs(settings.marketFavorites)
  val star: @Composable () -> Unit = {
    IconButton(onClick = { settings.updateMarketFavorites(toggleFavorite(settings.marketFavorites, slug)) }) {
      Icon(
        if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
        contentDescription = t(if (isFavorite) "removeFavorite" else "addFavorite"),
        tint = MaterialTheme.colorScheme.primary,
      )
    }
  }
  fun open(other: String) = nav.navigate(Routes.marketItem(other))

  DetailScreen(nav, catalogue.value?.name.orEmpty(), action = star) {
    LoadedContent(catalogue) { item ->
      val variant = chosen ?: item.variants.firstOrNull()?.query.orEmpty()
      val orders = load(variant to platform, refreshSeconds = 60) {
        Market.book.topRows(slug, Market.fetch(marketTopUrl(slug, variant), platform))
      }
      val uri = LocalUriHandler.current
      val rows = orders.value
      val best = rows?.let { bestPrices(it) }
      LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item { ItemHero(item.name, item.icon) }
        item {
          Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton("warframe.market", Icons.Outlined.Explore, Modifier.weight(1f)) { uri.openUri(item.link) }
            item.codex?.let { codex ->
              ActionButton(t("codex"), Icons.AutoMirrored.Outlined.MenuBook, Modifier.weight(1f)) { nav.navigate(Routes.item(codex.category, codex.slug)) }
            }
          }
        }
        if (item.variants.isNotEmpty()) {
          item { SegmentedControl(item.variants.map { it.query to it.label }, variant, Modifier.padding(top = 10.dp)) { chosen = it } }
        }
        item {
          Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PriceTile(t("sell"), best?.sell, type == "sell", Modifier.weight(1f)) { type = "sell" }
            PriceTile(t("buy"), best?.buy, type == "buy", Modifier.weight(1f)) { type = "buy" }
          }
        }
        if (rows != null) {
          val list = if (type == "sell") rows.sell else rows.buy
          if (list.isEmpty()) item { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
          marketGroup(list.size) { index -> OrderLine(list[index]) }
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
        if (set != null) {
          item { Box(Modifier.padding(bottom = 10.dp)) { HomeSectionHeader(t("setOrParts")) } }
          val entries = listOf(set.set to 1L) + set.parts.map { it.item to it.quantity }
          marketGroup(entries.size + 1) { index ->
            if (index < entries.size) {
              val (part, quantity) = entries[index]
              MarketPriceRow(part, setPrices[part.slug], quantity) { open(part.slug) }
            } else {
              Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(t("partsTotal"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                PlatinumLabel(partsTotal(set.parts, setPrices.toMap()), 20)
              }
            }
          }
        }
      }
    }
  }
}

/** The item as the large card of the Codex. */
@Composable
private fun ItemHero(name: String, icon: String?) {
  val shape = RoundedCornerShape(12.dp)
  val gold = LocalColorTheme.current.face
  Row(
    Modifier.fillMaxWidth().clip(shape).background(WF.artwork).border(1.dp, gold.copy(alpha = 0.35f), shape).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(name.uppercase(), color = gold, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
    Artwork(icon, Modifier.size(112.dp))
  }
}

/** A way out of the market: its page on the web or the Codex entry. */
@Composable
private fun ActionButton(title: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
  val accent = MaterialTheme.colorScheme.primary
  Row(
    modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

/** The best price of one side; the chosen one decides which orders are listed. */
@Composable
private fun PriceTile(title: String, price: Long?, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(12.dp)
  val accent = MaterialTheme.colorScheme.primary
  Column(
    modifier
      .clip(shape)
      .background(if (chosen) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, if (chosen) accent.copy(alpha = 0.6f) else Color.Transparent, shape)
      .clickable(onClick = onClick)
      .semantics { selected = chosen }
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (chosen) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant)
    PlatinumLabel(price, 26)
  }
}

/** One order as a row of a group. With `showsItem` it names the item; on the item's own page it names the seller. */
@Composable
private fun OrderLine(row: OrderRow, showsItem: Boolean = false, open: (() -> Unit)? = null) {
  val accent = MaterialTheme.colorScheme.primary
  Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      Modifier.weight(1f).let { if (open != null) it.clickable(onClick = open) else it },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (showsItem) {
        MarketIcon(row.icon)
      } else {
        Box(Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
          Icon(Icons.Filled.Person, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          if (showsItem) row.name else row.user, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
          maxLines = if (showsItem) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
          listOfNotNull(row.user.takeIf { showsItem }, row.variant, "×${row.quantity}").joinToString(" · "),
          fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
      }
      PlatinumLabel(row.platinum, 17)
    }
    CopyMessageButton(row.whisper)
  }
}

@Composable
private fun CopyMessageButton(message: String) {
  val context = LocalContext.current
  val accent = MaterialTheme.colorScheme.primary
  // What was copied, so that a row that now shows another order does not say it was.
  var copied by remember { mutableStateOf<String?>(null) }
  Box(
    Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)).clickable {
      context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("warframe.market", message))
      copied = message
    },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      if (copied == message) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
      contentDescription = t(if (copied == message) "messageCopied" else "copyMessage"),
      tint = accent,
      modifier = Modifier.size(18.dp),
    )
  }
}
