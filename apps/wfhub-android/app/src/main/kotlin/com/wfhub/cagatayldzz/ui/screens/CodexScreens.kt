package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.BestPrices
import uniffi.wfhub_core.CodexItem
import uniffi.wfhub_core.MarketItem
import uniffi.wfhub_core.DetailLine
import uniffi.wfhub_core.categoryImageUrl
import uniffi.wfhub_core.categoryRoutes
import uniffi.wfhub_core.categoryUrl
import uniffi.wfhub_core.filterTiles
import uniffi.wfhub_core.itemUrl
import uniffi.wfhub_core.parseCategory
import uniffi.wfhub_core.parseItem

@Composable
fun CodexScreen(nav: NavController) {
  Column(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ScreenTitle(t("codex"))
    CodexMenuCard(Icons.Outlined.Search, t("search"), t("codexCatalogue")) { nav.navigate("search") }
    CodexMenuCard(Icons.Outlined.Checklist, t("masteryRankChecklist"), t("warframes")) { nav.navigate("mastery") }
    CodexMenuCard(Icons.Outlined.Book, t("codexCatalogue"), t("browseCategories")) { nav.navigate("catalogue") }
  }
}

/** A row of the Codex menu, as iOS's `CodexMenuCard`: icon, title and subtitle, chevron. */
@Composable
private fun CodexMenuCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
  WFCard(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
  }
}

@Composable
fun CatalogueScreen(nav: NavController) {
  DetailScreen(nav, t("codexCatalogue")) {
    LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      items(categoryRoutes()) { route -> ArtworkCard(route.title, categoryImageUrl(route.endpoint)) { nav.navigate(Routes.category(route.endpoint)) } }
    }
  }
}

@Composable
fun CategoryScreen(nav: NavController, category: String) {
  val state = load(category) { parseCategory(Http.get(categoryUrl(category))) }
  var query by rememberSaveable { mutableStateOf("") }
  DetailScreen(nav, td(categoryRoutes().firstOrNull { it.endpoint == category }?.title ?: category)) {
    LoadedContent(state) { tiles ->
      val shown = filterTiles(tiles, query)
      LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(2) }) { SearchField(query, { query = it }) }
        if (shown.isEmpty()) item(span = { GridItemSpan(2) }) { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(shown) { tile -> ArtworkCard(tile.title, tile.image) { nav.navigate(Routes.item(category, tile.slug)) } }
      }
    }
  }
}

@Composable
fun ItemScreen(nav: NavController, category: String, slug: String) {
  val state = load(category to slug) { parseItem(Http.get(itemUrl(category, slug))) }
  val market = rememberCodexPrice(category, slug, LocalSettings.current.platform)
  DetailScreen(nav, state.value?.title ?: "") {
    LoadedContent(state) { ItemView(it, market) { item -> nav.navigate(Routes.marketItem(item)) } }
  }
}

@Composable
private fun ItemView(item: CodexItem, market: Pair<MarketItem, BestPrices?>?, openMarket: (String) -> Unit) {
  LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    item {
      Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(WF.artwork).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Artwork(item.image, Modifier.height(190.dp).fillMaxWidth())
        Text(item.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
      }
    }
    market?.let { (traded, prices) ->
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(t("marketPrices"), style = MaterialTheme.typography.titleMedium)
          MarketPriceRow(traded, prices) { openMarket(traded.slug) }
        }
      }
    }
    item.description?.let { description ->
      item { WFCard { Text(t("description"), style = MaterialTheme.typography.titleMedium); SelectionContainer { Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
    }
    if (item.stats.isNotEmpty()) item { WFCard { Text(t("information"), style = MaterialTheme.typography.titleMedium); item.stats.forEach { Line(it) } } }
    if (item.abilities.isNotEmpty()) {
      item {
        WFCard {
          Text(t("abilities"), style = MaterialTheme.typography.titleMedium)
          item.abilities.forEach { ability ->
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Artwork(ability.image, Modifier.size(48.dp).clip(RoundedCornerShape(7.dp)).background(WF.artwork))
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ability.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                ability.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
              }
            }
          }
        }
      }
    }
    if (item.damage.isNotEmpty()) item { WFCard { Text(t("damage"), style = MaterialTheme.typography.titleMedium); item.damage.forEach { Line(it) } } }
  }
}

/** A `label: value` row (or a header when there is no value), indented by its depth. */
@Composable
private fun Line(line: DetailLine) {
  Row(Modifier.fillMaxWidth().padding(start = (line.depth.toInt() * 12).dp)) {
    Text(td(line.label), style = MaterialTheme.typography.bodyMedium, fontWeight = if (line.value == null) FontWeight.Bold else FontWeight.Normal, color = if (line.value == null) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    line.value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
  }
}
