package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.text.NumberFormat
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import uniffi.wfhub_core.codexManifestUrl
import uniffi.wfhub_core.codexSections
import uniffi.wfhub_core.parseCodexCounts
import uniffi.wfhub_core.categoryRoutes
import uniffi.wfhub_core.categoryUrl
import uniffi.wfhub_core.filterTiles
import uniffi.wfhub_core.itemUrl
import uniffi.wfhub_core.parseCategory
import uniffi.wfhub_core.parseItem

private const val FEATURED = "warframes"

/** The Codex tab, as iOS's `CodexCategoriesView`: search, the Warframes on top, then every category in the sections of the core. */
@Composable
fun CodexScreen(nav: NavController) {
  // The counts are decoration: without them the screen works the same, so a failure is not shown.
  val counts = load("codexCounts") { parseCodexCounts(Http.get(codexManifestUrl())) }.value.orEmpty()
  val sections = remember { codexSections() }
  val featured = sections.flatMap { it.categories }.firstOrNull { it.endpoint == FEATURED }
  LazyVerticalGrid(
    GridCells.Fixed(3),
    contentPadding = PaddingValues(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(span = { GridItemSpan(3) }) { ScreenTitle(t("codex")) }
    item(span = { GridItemSpan(3) }) { SearchBar { nav.navigate("search") } }
    featured?.let { route ->
      item(span = { GridItemSpan(3) }) { CodexHero(route.title, categoryImageUrl(route.endpoint), counts[route.endpoint]) { nav.navigate(Routes.category(route.endpoint)) } }
    }
    item(span = { GridItemSpan(3) }) { MasteryRow { nav.navigate("mastery") } }
    sections.forEach { section ->
      item(span = { GridItemSpan(3) }) { CodexHeader(t(section.titleKey), section.categories.sumOf { counts[it.endpoint]?.toLong() ?: 0L }) }
      items(section.categories.filter { it.endpoint != FEATURED }, key = { it.endpoint }) { route ->
        CategoryTile(route.title, categoryImageUrl(route.endpoint), counts[route.endpoint]) { nav.navigate(Routes.category(route.endpoint)) }
      }
    }
  }
}

private fun number(value: Number): String = NumberFormat.getIntegerInstance().format(value)

@Composable
private fun SearchBar(onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    Text(t("codexSearchHint"), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun CodexHero(title: String, image: String, count: UInt?, onClick: () -> Unit) {
  val shape = RoundedCornerShape(12.dp)
  val gold = LocalColorTheme.current.face
  Box(Modifier.fillMaxWidth().height(170.dp).clip(shape).background(WF.artwork).border(1.dp, gold.copy(alpha = 0.35f), shape).clickable(onClick = onClick)) {
    Artwork(image, Modifier.fillMaxSize(), alignment = Alignment.CenterEnd)
    Column(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      count?.let { Text(number(it.toLong()), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black) }
      Text(td(title).uppercase(), color = gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
  }
}

@Composable
private fun MasteryRow(onClick: () -> Unit) {
  val shape = RoundedCornerShape(12.dp)
  val accent = MaterialTheme.colorScheme.primary
  Row(
    Modifier.fillMaxWidth().clip(shape).background(accent.copy(alpha = 0.12f)).border(1.dp, accent.copy(alpha = 0.35f), shape).clickable(onClick = onClick).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(Icons.Outlined.Checklist, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
    Text(t("masteryRankChecklist"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
  }
}

@Composable
private fun CodexHeader(title: String, total: Long) {
  Row(Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.size(width = 3.dp, height = 18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    if (total > 0) Text(number(total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun CategoryTile(title: String, image: String, count: UInt?, onClick: () -> Unit) {
  Column(
    Modifier.clip(RoundedCornerShape(12.dp)).background(WF.artwork).clickable(onClick = onClick).padding(8.dp).fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Artwork(image, Modifier.height(68.dp).fillMaxWidth())
    Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
      Text(td(title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    // A space keeps the tiles of a row equally tall while the counts load.
    Text(count?.let { number(it.toLong()) } ?: " ", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, lineHeight = 13.sp)
  }
}

@Composable
fun CategoryScreen(nav: NavController, category: String) {
  val state = load(category) { parseCategory(category, Http.get(categoryUrl(category))) }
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
  val state = load(category to slug) { parseItem(category, Http.get(itemUrl(category, slug))) }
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
          WFCard(padding = 0.dp) { MarketPriceRow(traded, prices) { openMarket(traded.slug) } }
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
