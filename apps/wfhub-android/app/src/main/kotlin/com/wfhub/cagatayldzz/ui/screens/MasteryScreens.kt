package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.CancellationException
import org.json.JSONException
import uniffi.wfhub_core.MasteryEntry
import uniffi.wfhub_core.masteryCategories
import uniffi.wfhub_core.masteryProgress
import uniffi.wfhub_core.masteryUpdatedAt
import uniffi.wfhub_core.masteryUpdatedUrl
import uniffi.wfhub_core.masteryUrl
import uniffi.wfhub_core.parseMastery
private suspend fun fetchMastery(category: String, settings: Settings): List<MasteryEntry> {
  val url = requireNotNull(masteryUrl(category))
  val cached = settings.cachedMastery(category)
  try {
    val latest = Http.get(url)
    val items = parseMastery(category, latest)
    if (items.isNotEmpty()) {
      settings.cacheMastery(category, latest)
      return items
    }
    if (cached == null) throw JSONException("empty catalogue")
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    // The failure of the request is what the screen names, when there is no earlier copy to show.
    if (cached == null) throw e
  }
  return parseMastery(category, cached)
}

@Composable
fun MasteryScreen(nav: NavController) {
  val settings = LocalSettings.current
  val updated = load(Unit) { masteryUpdatedAt(Http.get(masteryUpdatedUrl())) }
  val categories = remember { masteryCategories() }
  DetailScreen(nav, t("masteryRankChecklist")) {
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      updated.value?.let { date ->
        item {
          Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(t("checklistUpdated"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(date, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
      items(categories, key = { it.key }) { (category, title) ->
        val marks = settings.masteryMarks
        val state = load(category) { fetchMastery(category, settings) }
        WFCard(onClick = { nav.navigate("mastery/$category") }, verticalSpacing = 12.dp) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(td(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          state.value?.let { entries ->
            val progress = masteryProgress(entries, marks.toList())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${progress.completed} / ${progress.total}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(tf("masteryPoints", progress.points), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
            if (entries.isNotEmpty()) LinearProgressIndicator(
              progress = { progress.completed.toFloat() / progress.total.toFloat() }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary,
            )
          } ?: if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
          } else {
            Text(t("unableToLoad"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
fun MasteryCategoryScreen(nav: NavController, category: String) {
  val settings = LocalSettings.current
  val state = load(category) { fetchMastery(category, settings) }
  var query by rememberSaveable { mutableStateOf("") }
  var filter by rememberSaveable { mutableIntStateOf(0) }
  val title = remember(category) { masteryCategories().firstOrNull { it.key == category }?.title ?: category }
  DetailScreen(nav, td(title)) {
    LoadedContent(state) { entries ->
      val marks = settings.masteryMarks
      val matching = entries.filter {
        it.name.contains(query.trim(), ignoreCase = true) &&
          (filter == 0 || (it.id in marks) == (filter == 2))
      }
      val grouped = matching.groupBy { it.group }
      val totals = entries.groupBy { it.group }
      LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SearchField(query, { query = it }) }
        item { SegmentedControl(listOf("all", "remaining", "completed").withIndex().map { (i, key) -> i.toString() to t(key) }, filter.toString()) { filter = it.toInt() } }
        if (matching.isEmpty()) item { Text(t("noItemsFound"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        for (group in grouped.keys.filterNotNull() + listOf(null)) {
          val rows = grouped[group] ?: continue
          if (group != null) {
            val all = totals.getValue(group)
            item {
              Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(td(group), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${masteryProgress(all, marks.toList()).completed} / ${all.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          items(rows, key = { it.id }) { entry ->
            val done = entry.id in marks
            WFCard(onClick = { settings.toggleMastery(entry.id) }, padding = 12.dp) {
              Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                entry.image?.let { Artwork(it, Modifier.size(52.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(entry.name, style = MaterialTheme.typography.titleMedium)
                  Text(entry.level?.let { tf("rankAndMastery", it, entry.mastery) } ?: tf("masteryPoints", entry.mastery), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                  if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, Modifier.size(28.dp),
                  tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
