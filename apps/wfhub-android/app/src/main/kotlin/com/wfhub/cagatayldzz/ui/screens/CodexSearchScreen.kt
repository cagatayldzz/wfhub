package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.wfhub_core.SearchHit
import uniffi.wfhub_core.SearchIndex
import uniffi.wfhub_core.categoryRoutes
import uniffi.wfhub_core.searchIndexUrl

/** Search across every Codex category. The core ranks the matches; this loads the index and draws them. */
@Composable
fun SearchScreen(nav: NavController) {
  val state = load("search") {
    val body = Http.get(searchIndexUrl())
    withContext(Dispatchers.Default) { SearchIndex(body) }
  }
  var query by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf<String?>(null) }
  DetailScreen(nav, t("search")) {
    LoadedContent(state) { index ->
      var hits by remember(index) { mutableStateOf<List<SearchHit>?>(null) }
      LaunchedEffect(index, query, category) {
        // Wait for a pause in the typing.
        delay(200)
        hits = if (query.isBlank()) null else withContext(Dispatchers.Default) { index.search(query, category, 100u) }
      }
      LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(2) }) { SearchField(query, { query = it }) }
        item(span = { GridItemSpan(2) }) { CategoryFilter(category) { category = it } }
        if (hits?.isEmpty() == true) item(span = { GridItemSpan(2) }) { Text(t("noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(hits.orEmpty(), key = { "${it.category}/${it.slug}" }) { hit ->
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArtworkCard(hit.title, hit.image) { nav.navigate(Routes.item(hit.category, hit.slug)) }
            Text(td(hit.categoryTitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
private fun CategoryFilter(selected: String?, onSelect: (String?) -> Unit) {
  var open by remember { mutableStateOf(false) }
  val routes = categoryRoutes()
  Box {
    TextButton(onClick = { open = true }) { Text(td(routes.firstOrNull { it.endpoint == selected }?.title ?: "All") + " ▾") }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      (listOf(null) + routes.map { it.endpoint }).forEach { endpoint ->
        DropdownMenuItem(
          text = { Text(td(routes.firstOrNull { it.endpoint == endpoint }?.title ?: "All")) },
          onClick = {
            open = false
            onSelect(endpoint)
          },
        )
      }
    }
  }
}
