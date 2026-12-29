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
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONException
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
  val cached = settings.cachedMastery(category)
  try {
    val latest = Http.get("$MASTERY_URL/$category.json")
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

private fun parseMastery(category: String, body: String): List<MasteryItem> {
  val rows = JSONArray(body)
  return List(rows.length()) { index ->
    val row = rows.getJSONObject(index)
    val name = row.getString("name")
    val slug = Normalizer.normalize(name, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
      .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
    val key = row.text("id") ?: slug
    val id = if (category == "warframes") key else "$category:$key"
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
      updated.value?.let { date ->
        item {
          Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(t("checklistUpdated"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(date, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
      items(masteryCategories.keys.toList(), key = { it }) { category ->
        val marks = settings.masteryMarks
        val state = load(category) { fetchMastery(category, settings) }
        WFCard(onClick = { nav.navigate("mastery/$category") }, verticalSpacing = 12.dp) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(td(masteryCategories.getValue(category)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          state.value?.let { entries ->
            val completed = entries.filter { it.id in marks }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${completed.size} / ${entries.size}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(tf("masteryPoints", completed.sumOf { it.points }), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
            if (entries.isNotEmpty()) LinearProgressIndicator(
              progress = { completed.size.toFloat() / entries.size }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary,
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
  DetailScreen(nav, td(masteryCategories[category] ?: category)) {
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
                Text("${all.count { it.id in marks }} / ${all.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                  Text(entry.level?.let { tf("rankAndMastery", it, entry.points) } ?: tf("masteryPoints", entry.points), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
