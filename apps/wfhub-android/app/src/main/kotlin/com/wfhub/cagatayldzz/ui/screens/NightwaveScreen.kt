package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.delay
import uniffi.wfhub_core.NightwaveChallenge
import uniffi.wfhub_core.NightwavePage
import uniffi.wfhub_core.nightwaveSetDone
import uniffi.wfhub_core.parseNightwave

private class NightwaveData(val body: String, val stale: Boolean)

private val kinds = listOf("Daily", "Weekly", "Elite Weekly")

/** The filters by their text key. */
private val filters = listOf("all", "daily", "weekly")

private fun keeps(filter: String, challenge: NightwaveChallenge) = filter == "all" || (challenge.kind == "Daily") == (filter == "daily")

@Composable
private fun kindColor(kind: String): Color = when (kind) {
  "Daily" -> Color(0xFF5C8FD6)
  "Elite Weekly" -> Color(0xFFE0545F)
  else -> MaterialTheme.colorScheme.primary
}

/** The season and the standing earned from the open challenges, then the challenges to tick off. iOS: `NightwaveView`. */
@Composable
fun NightwaveScreen(nav: NavController) {
  val settings = LocalSettings.current
  val state = load(settings.platform to "nightwave", refreshSeconds = 60) {
    val answer = WorldState.get(settings.platform, "nightwave")
    // Read once here, so that an unreadable answer is a failed load.
    parseNightwave(answer.body, "", System.currentTimeMillis() / 1000)
    NightwaveData(answer.body, answer.stale)
  }
  DetailScreen(nav, t("nightwave")) { LoadedContent(state) { NightwavePageView(it) } }
}

@Composable
private fun NightwavePageView(data: NightwaveData) {
  val settings = LocalSettings.current
  var filter by rememberSaveable { mutableStateOf("all") }
  var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
  // A challenge leaves the list soon after it ends.
  LaunchedEffect(Unit) {
    while (true) {
      delay(30_000)
      now = System.currentTimeMillis() / 1000
    }
  }
  val stored = settings.nightwaveDone
  val page = remember(data.body, stored, now) { parseNightwave(data.body, stored, now) }
  val hideDone = settings.nightwaveHideDone
  val shown = page.challenges.filter { keeps(filter, it) && !(hideDone && it.done) }
  // The number on a segment is what is still to do there.
  val labels = filters.map { key -> "${t(key)} (${page.challenges.count { keeps(key, it) && !it.done }})" }
  LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (data.stale) item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    item { NightwaveHeader(page) }
    item { SegmentedControl(filters.zip(labels), filter) { filter = it } }
    item {
      Row(
        Modifier.fillMaxWidth().toggleable(value = hideDone, role = Role.Switch, onValueChange = settings::updateNightwaveHideDone).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(t("nightwaveHideDone"), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = hideDone, onCheckedChange = null)
      }
    }
    kinds.forEach { kind ->
      val group = shown.filter { it.kind == kind }
      if (group.isNotEmpty()) {
        item(key = kind) { HomeSectionHeader(td(kind)) }
        items(group, key = { it.id }) { challenge ->
          ChallengeCard(challenge) {
            settings.updateNightwaveDone(nightwaveSetDone(settings.nightwaveDone, challenge.id, challenge.expiry, it, System.currentTimeMillis() / 1000))
          }
        }
      }
    }
    if (shown.isEmpty()) {
      // Empty because everything is ticked and hidden, or because there is nothing.
      val allDone = page.challenges.any { keeps(filter, it) }
      item { Text(t(if (allDone) "nightwaveAllDone" else "noDataFound"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp)) }
    }
  }
}

@Composable
private fun NightwaveHeader(page: NightwavePage) {
  Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
    Artwork(page.image, Modifier.matchParentSize(), ContentScale.Crop)
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f)))))
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 60.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(page.season?.let { tf("seasonNumber", it) } ?: "", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.weight(1f))
        Countdown(page.expiry, color = Color.White)
      }
      Text(tf("nightwaveStanding", page.pointsDone, page.pointsTotal), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(top = 6.dp))
      LinearProgressIndicator(progress = { page.pointsDone.toFloat() / maxOf(page.pointsTotal.toFloat(), 1f) }, Modifier.fillMaxWidth())
      Text(tf("checklistProgress", page.done, page.challenges.size), fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
    }
  }
}

/** One challenge; a tap anywhere on the card ticks it or takes the tick back. */
@Composable
private fun ChallengeCard(challenge: NightwaveChallenge, onDone: (Boolean) -> Unit) {
  val color = kindColor(challenge.kind)
  val shape = RoundedCornerShape(12.dp)
  val tile = RoundedCornerShape(10.dp)
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    Modifier.fillMaxWidth().alpha(if (challenge.done) 0.55f else 1f).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), shape)
      .toggleable(value = challenge.done, role = Role.Checkbox, onValueChange = onDone).padding(16.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(52.dp).clip(tile).background(WF.artwork).border(1.dp, color.copy(alpha = 0.5f), tile), contentAlignment = Alignment.Center) {
      Artwork(challenge.image, Modifier.size(40.dp))
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(challenge.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (challenge.done) TextDecoration.LineThrough else null)
      Text(challenge.desc, fontSize = 14.sp, color = muted)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("+%,d".format(challenge.points.toInt()), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        TimerLabel(challenge.expiry)
      }
    }
    Icon(
      if (challenge.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle, contentDescription = null,
      tint = if (challenge.done) MaterialTheme.colorScheme.primary else muted, modifier = Modifier.size(26.dp),
    )
  }
}
