package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.HuntArchon
import uniffi.wfhub_core.HuntMission
import uniffi.wfhub_core.HuntPage
import uniffi.wfhub_core.HuntReward
import uniffi.wfhub_core.objectiveList
import uniffi.wfhub_core.objectiveSetDone
import uniffi.wfhub_core.parseHunt

private class HuntData(val page: HuntPage, val stale: Boolean)

private fun shardColor(shard: String?): Color = when (shard) {
  "crimson" -> Color(0xFFE0454D)
  "amber" -> Color(0xFFF0A633)
  "azure" -> Color(0xFF4099F0)
  else -> Color(0xFF8C8F94)
}

@Composable
private fun shardName(shard: String): String = t("huntShard" + shard.replaceFirstChar { it.uppercase() })

/** The Archon Hunt: this week's Archon and shard, the three missions and what to bring. iOS: `HuntView`. */
@Composable
fun HuntScreen(nav: NavController) {
  val settings = LocalSettings.current
  val state = load(settings.platform to "archonHunt", refreshSeconds = 60) {
    val answer = WorldState.get(settings.platform, "archonHunt")
    HuntData(parseHunt(answer.body, System.currentTimeMillis() / 1000), answer.stale)
  }
  DetailScreen(nav, t("archonHunt")) { LoadedContent(state) { HuntPageView(it) } }
}

@Composable
private fun HuntPageView(data: HuntData) {
  val page = data.page
  val color = shardColor(page.archon?.shard)
  var allRewards by rememberSaveable { mutableStateOf(false) }
  LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (data.stale) item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    item { HuntHeader(page, color) }
    if (!page.ended) item { DoneButton(color) }
    if (page.archon != null) {
      item { SectionTitle("huntRotation") }
      item { Rotation(page) }
    }
    if (page.missions.isNotEmpty()) {
      item { SectionTitle("huntMissions") }
      item { Missions(page.missions, color) }
    }
    page.archon?.let { archon ->
      item { SectionTitle("huntReward") }
      item { ShardReward(archon, color) }
    }
    item { SectionTitle("huntPrepare") }
    item { Preparation(page) }
    item { SectionTitle("huntBonus") }
    item { Bonus(page.rewards, allRewards) { allRewards = !allRewards } }
  }
}

@Composable
private fun SectionTitle(key: String) {
  Text(t(key), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun HuntHeader(page: HuntPage, color: Color) {
  val shape = RoundedCornerShape(12.dp)
  Column(
    Modifier.fillMaxWidth().clip(shape).background(Color(0xFF0F0F14))
      .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.4f), Color.Transparent)))
      .border(1.5.dp, color.copy(alpha = 0.45f), shape).padding(horizontal = 16.dp, vertical = 22.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ShardGem(color, Modifier.size(84.dp, 108.dp))
    Text(
      listOf(t("archonHunt"), page.faction).filter { it.isNotEmpty() }.joinToString(" · ").uppercase(),
      fontSize = 12.sp, fontWeight = FontWeight.Black, color = color, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
    )
    Text(page.boss, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
    page.missions.lastOrNull()?.planet?.takeIf { it.isNotEmpty() }?.let { Text(td(it), fontSize = 14.sp, color = Color.White.copy(alpha = 0.65f)) }
    if (page.ended) {
      Text(t("huntEnded"), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
    } else if (isFuture(page.expiry)) {
      Row(
        Modifier.padding(top = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(t("huntResetsIn"), fontSize = 14.sp, color = Color.White)
        Countdown(page.expiry, color = Color.White)
      }
    }
  }
}

/** The same mark as in the daily checklist. */
@Composable
private fun DoneButton(color: Color) {
  val settings = LocalSettings.current
  val now = System.currentTimeMillis() / 1000
  val done = objectiveList(settings.objectives, settings.languageCode, now).items.any { it.id == "archonHunt" && it.done }
  val tint = if (done) color else MaterialTheme.colorScheme.onSurface
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
      .background(if (done) color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
      .toggleable(value = done, role = Role.Checkbox) { settings.updateObjectives(objectiveSetDone(settings.objectives, "archonHunt", it, System.currentTimeMillis() / 1000)) }
      .padding(13.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(if (done) Icons.Filled.CheckCircle else Icons.Outlined.Circle, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    Text(t(if (done) "huntDone" else "huntMarkDone"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = tint)
  }
}

@Composable
private fun Rotation(page: HuntPage) {
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    page.rotation.forEach { archon ->
      val current = archon.name == page.archon?.name
      val color = shardColor(archon.shard)
      val shape = RoundedCornerShape(12.dp)
      Column(
        Modifier.weight(1f).fillMaxHeight().alpha(if (current) 1f else 0.7f).clip(shape)
          .background(if (current) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
          .border(1.5.dp, if (current) color.copy(alpha = 0.6f) else Color.Transparent, shape)
          .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ShardGem(color, Modifier.size(24.dp, 31.dp))
        Text(archon.name.removePrefix("Archon "), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        val week = if (current) t("huntThisWeek") else if (archon.name == page.next?.name) t("huntNextWeek") else " "
        Text(week, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = if (current) color else MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

/** The three missions as steps on one line; the Archon's is filled with the shard colour. */
@Composable
private fun Missions(missions: List<HuntMission>, color: Color) {
  WFCard(verticalSpacing = 0.dp) {
    missions.forEachIndexed { index, mission ->
      val last = index == missions.lastIndex
      Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
          Box(Modifier.size(32.dp).clip(CircleShape).background(if (mission.isBoss) color else color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text("${index + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (mission.isBoss) Color.Black else color)
          }
          if (!last) Box(Modifier.weight(1f).width(2.dp).background(color.copy(alpha = 0.3f)))
        }
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          if (mission.isBoss) Text(t("huntShowdown").uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black, color = color)
          Text(td(mission.missionType), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          val planet = if (mission.planet.isEmpty()) null else td(mission.planet)
          Text(listOfNotNull(mission.node, planet).joinToString(" · "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (mission.level.isNotEmpty()) {
          Text(tf("alertLevel", mission.level), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
      }
    }
  }
}

@Composable
private fun ShardReward(archon: HuntArchon, color: Color) {
  WFCard(verticalSpacing = 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        ShardGem(color, Modifier.size(26.dp, 34.dp))
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(shardName(archon.shard), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(t("huntGuaranteed"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Row {
      Text(t("huntTauforged"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
      Text("20%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color)
    }
    LinearProgressIndicator(progress = { 0.2f }, Modifier.fillMaxWidth(), color = color, drawStopIndicator = {})
    Text(t("huntTauforgedNote"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun Preparation(page: HuntPage) {
  WFCard(verticalSpacing = 12.dp) {
    DamageRow("huntWeak", page.weak, Color(0xFF4CAF6A), Icons.Filled.ArrowUpward)
    DamageRow("huntResists", page.resists, Color(0xFFE0454D), Icons.Filled.Shield)
    HorizontalDivider()
    Rule(Icons.Filled.LockOpen, "huntRuleUnlock")
    Rule(Icons.Filled.Star, "huntRuleRank")
    Rule(Icons.Filled.Favorite, "huntRuleRevive")
    Rule(Icons.Filled.Group, "huntRuleSummons")
    Rule(Icons.Filled.Whatshot, "huntRuleEnemies")
  }
}

@Composable
private fun DamageRow(key: String, types: List<String>, color: Color, icon: ImageVector) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(t(key), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    types.forEach { type ->
      Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Text(td(type), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
      }
    }
  }
}

@Composable
private fun Rule(icon: ImageVector, key: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    Text(t(key), fontSize = 15.sp, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun Bonus(rewards: List<HuntReward>, all: Boolean, onToggle: () -> Unit) {
  WFCard(verticalSpacing = 10.dp) {
    (if (all) rewards else rewards.take(5)).forEach { reward ->
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(reward.name, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("${java.text.DecimalFormat("0.##").format(reward.chance)}%", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextButton(onClick = onToggle) { Text(t(if (all) "huntShowLess" else "huntShowAll")) } }
  }
}

/** A cut crystal in the shard's colour: six facets around the axis, lit from the left. */
@Composable
private fun ShardGem(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    fun point(x: Float, y: Float) = Offset(x * size.width, y * size.height)
    val top = point(0.5f, 0f)
    val bottom = point(0.5f, 1f)
    val upperLeft = point(0.06f, 0.3f)
    val upperRight = point(0.94f, 0.3f)
    val lowerLeft = point(0.18f, 0.72f)
    val lowerRight = point(0.82f, 0.72f)
    val upper = point(0.5f, 0.38f)
    val lower = point(0.5f, 0.68f)
    // The outline, then light and shade over it: a positive number is white, a negative one black.
    listOf(
      listOf(top, upper, upperLeft) to 0.4f, listOf(top, upperRight, upper) to 0.15f,
      listOf(upperLeft, upper, lower, lowerLeft) to 0.1f, listOf(upper, upperRight, lowerRight, lower) to -0.22f,
      listOf(lowerLeft, lower, bottom) to -0.15f, listOf(lower, lowerRight, bottom) to -0.42f,
    ).forEach { (corners, light) ->
      val path = Path().apply {
        moveTo(corners[0].x, corners[0].y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
      }
      drawPath(path, color)
      drawPath(path, if (light > 0) Color.White.copy(alpha = light) else Color.Black.copy(alpha = -light))
    }
  }
}
