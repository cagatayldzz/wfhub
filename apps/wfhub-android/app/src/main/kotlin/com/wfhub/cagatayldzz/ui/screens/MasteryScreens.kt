package com.wfhub.cagatayldzz.ui.screens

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
import java.text.Normalizer
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
private const val MASTERY_URL = "https://wfhub.cagatayldzz.com/api/mastery"

private val masteryCategories = linkedMapOf(
  "warframes" to "Warframes", "primary" to "Primary", "secondary" to "Secondary", "melee" to "Melee",
  "kitgun" to "Kitgun", "zaw" to "Zaw", "amp" to "Amp", "sentinel" to "Sentinel", "moa" to "MOA",
  "hound" to "Hound", "beast" to "Beast", "robotic" to "Robotic", "archwing" to "Archwing",
  "archgun" to "Archgun", "archmelee" to "Archmelee", "necramech" to "Necramech", "railjack" to "Railjack",
  "k-drive" to "K-Drive", "railjack-intrinsic" to "Railjack Intrinsic", "drifter-intrinsic" to "Drifter Intrinsic",
  "starchart" to "Starchart", "steel-path" to "The Steel Path", "founders" to "Founders Pack",
  "china-founders" to "China Founders Pack",
)

private data class MasteryItem(
  val id: String, val name: String, val points: Int, val level: Int?, val image: String?, val group: String?,
)

private suspend fun fetchMastery(category: String, settings: Settings): List<MasteryItem> {
  require(category in masteryCategories)
  val latest = Http.getOrNull("$MASTERY_URL/$category.json")
  if (latest != null) {
    val items = runCatching { parseMastery(category, latest) }.getOrNull()
    if (!items.isNullOrEmpty()) {
      settings.cacheMastery(category, latest)
      return items
    }
  }
  return parseMastery(category, settings.cachedMastery(category) ?: error("Mastery catalogue unavailable"))
}

private fun parseMastery(category: String, body: String): List<MasteryItem> {
  val rows = JSONArray(body)
  return List(rows.length()) { index ->
    val row = rows.getJSONObject(index)
    val name = row.getString("name")
    val slug = Normalizer.normalize(name, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
      .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
    val id = if (category == "warframes") slug else "$category:${row.text("id") ?: slug}"
    MasteryItem(id, name, row.getInt("mastery"), row.optInt("level", -1).takeIf { it >= 0 }, row.text("image"), row.text("group"))
  }.distinctBy { it.id }
}

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

@Composable
fun MasteryScreen(nav: NavController) {
  val settings = LocalSettings.current
  val updated = load(Unit) { JSONObject(Http.get("$MASTERY_URL/updated.json")).text("updatedAt") }
  DetailScreen(nav, t("masteryRankChecklist")) {
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      updated.value?.let { date -> item { Text("${t("checklistUpdated")}  $date") } }
      items(masteryCategories.keys.toList(), key = { it }) { category ->
        val marks = settings.masteryMarks
        val state = load(category) { fetchMastery(category, settings) }
        WFCard(onClick = { nav.navigate("mastery/$category") }) {
          Text(td(masteryCategories.getValue(category)), fontWeight = FontWeight.Bold)
          state.value?.let { entries ->
            val completed = entries.filter { it.id in marks }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${completed.size} / ${entries.size}")
              Text(tf("masteryPoints", completed.sumOf { it.points }))
            }
            if (entries.isNotEmpty()) LinearProgressIndicator(
              progress = { completed.size.toFloat() / entries.size }, modifier = Modifier.fillMaxWidth(),
            )
          } ?: if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
          } else {
            Text(t("unableToLoad"))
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
  DetailScreen(nav, td(masteryCategories[category] ?: category)) {
    LoadedContent(state) { entries ->
      val marks = settings.masteryMarks
      val matching = entries.filter {
        it.name.contains(query.trim(), ignoreCase = true) &&
          (filter == 0 || (it.id in marks) == (filter == 2))
      }
      val grouped = matching.groupBy { it.group }
      val totals = entries.groupBy { it.group }
      LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("search")) })
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("all", "remaining", "completed").withIndex().toList()) { (index, key) ->
              FilterChip(selected = index == filter, onClick = { filter = index }, label = { Text(t(key)) })
            }
          }
        }
        if (matching.isEmpty()) item { Text(t("noItemsFound")) }
        for (group in grouped.keys.filterNotNull() + listOf(null)) {
          val rows = grouped[group] ?: continue
          if (group != null) {
            val all = totals.getValue(group)
            item { Text("${td(group)}  ${all.count { it.id in marks }} / ${all.size}", fontWeight = FontWeight.Bold) }
          }
          items(rows, key = { it.id }) { entry ->
            WFCard(onClick = { settings.toggleMastery(entry.id) }) {
              Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                entry.image?.let { Artwork(it, Modifier.size(52.dp)) }
                Column(Modifier.weight(1f)) {
                  Text(entry.name, fontWeight = FontWeight.Bold)
                  Text(entry.level?.let { tf("rankAndMastery", it, entry.points) } ?: tf("masteryPoints", entry.points))
                }
                Checkbox(checked = entry.id in marks, onCheckedChange = null)
              }
            }
          }
        }
      }
    }
  }
}
