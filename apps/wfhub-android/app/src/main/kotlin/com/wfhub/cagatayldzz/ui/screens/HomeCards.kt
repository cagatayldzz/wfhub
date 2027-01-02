package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.delay
import uniffi.wfhub_core.EventCard
import uniffi.wfhub_core.HomeBanner
import uniffi.wfhub_core.HomeCircuit
import uniffi.wfhub_core.HomeCycle
import uniffi.wfhub_core.HomeFissure
import uniffi.wfhub_core.HomeHonor
import uniffi.wfhub_core.HomeHunt
import uniffi.wfhub_core.NewsCard
import uniffi.wfhub_core.NightwaveSummary
import uniffi.wfhub_core.TraderSummary
import uniffi.wfhub_core.categoryImageUrl
import uniffi.wfhub_core.countdown
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.fissureTally
import uniffi.wfhub_core.objectiveList
import uniffi.wfhub_core.publicUrl

// The pieces of the Home screen. iOS: `HomeCards.swift`.

private val cardShape = RoundedCornerShape(12.dp)

@Composable
private fun clock(periodSeconds: Long): Long {
  var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
  LaunchedEffect(periodSeconds) {
    while (true) {
      now = System.currentTimeMillis() / 1000
      delay(periodSeconds * 1000)
    }
  }
  return now
}

/** A live time left: seconds tick below a day, above it days and hours are enough. */
@Composable
fun HomeTimer(expiry: String?, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: Int = 13) {
  val end = expiry?.let { expiryUnix(it) } ?: return
  val now = clock(1)
  val left = end - now
  val text = when {
    left <= 0 -> t("expired")
    left < 86_400 -> String.format(java.util.Locale.ROOT, "%d:%02d:%02d", left / 3600, left / 60 % 60, left % 60)
    else -> countdown(expiry, now).orEmpty()
  }
  Text(text, modifier = modifier, color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}

@Composable
fun HomeSectionHeader(title: String, onViewAll: (() -> Unit)? = null) {
  Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.size(width = 3.dp, height = 18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    if (onViewAll != null) {
      Text(t("viewAll"), color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onViewAll).padding(vertical = 6.dp, horizontal = 4.dp))
    }
  }
}

/** The greeting with the two resets every player plans around. */
@Composable
fun HomeHeader(name: String) {
  val language = LocalSettings.current.languageCode
  val now = clock(60)
  // The checklist of the core knows when the day and the week turn over.
  val items = remember(language, now) { objectiveList("", language, now).items }
  Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Column {
      Text(t("welcome"), color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(name, fontSize = 32.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Reset(t("homeDailyReset"), Icons.Outlined.WbTwilight, items.firstOrNull { it.id == "dailyTribute" }?.resetsAt, Modifier.weight(1f))
      Reset(t("homeWeeklyReset"), Icons.Outlined.CalendarMonth, items.firstOrNull { it.id == "archonHunt" }?.resetsAt, Modifier.weight(1f))
    }
  }
}

@Composable
private fun Reset(title: String, icon: ImageVector, expiry: String?, modifier: Modifier) {
  Row(
    modifier.clip(cardShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    Column {
      Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      HomeTimer(expiry, fontSize = 15)
    }
  }
}

@Composable
fun HomeBannerCard(banner: HomeBanner, onClick: () -> Unit) {
  Box(Modifier.fillMaxWidth().height(110.dp).clip(cardShape).clickable(onClick = onClick)) {
    Artwork(banner.image, Modifier.matchParentSize(), ContentScale.Crop, Alignment.CenterStart)
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)))
    Text(banner.title.uppercase(), fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 20.dp))
  }
}

/** The symbol of a cycle state, as iOS's `CycleLook`. */
private fun cycleIcon(state: String): ImageVector = when (state.lowercase()) {
  "day" -> Icons.Outlined.WbSunny
  "night" -> Icons.Outlined.DarkMode
  "warm" -> Icons.Outlined.Thermostat
  "cold" -> Icons.Outlined.AcUnit
  "fass" -> Icons.Outlined.LocalFireDepartment
  "vome" -> Icons.Outlined.WaterDrop
  "corpus" -> Icons.Outlined.Memory
  "grineer" -> Icons.Outlined.Shield
  "joy" -> Icons.Outlined.Mood
  "anger" -> Icons.Outlined.Bolt
  "envy" -> Icons.Outlined.Visibility
  "sorrow" -> Icons.Outlined.Cloud
  "fear" -> Icons.Outlined.Warning
  else -> Icons.Outlined.Cloud
}

/** The open worlds side by side, on the same surface as the resets. */
@Composable
fun HomeCycleStrip(cycles: List<HomeCycle>, onClick: () -> Unit) {
  Row(Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    for (cycle in cycles) {
      val icon = cycleIcon(cycle.state)
      Column(
        Modifier.width(128.dp).fillMaxHeight().clip(cardShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Text(td(cycle.title), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(td(cycle.state), fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        HomeTimer(cycle.expiry)
      }
    }
  }
}

@Composable
fun HomeTraderCard(trader: TraderSummary, onClick: () -> Unit) {
  val now = clock(30)
  val coming = (trader.arrives?.let { expiryUnix(it) } ?: 0L) > now
  val over = (trader.expiry?.let { expiryUnix(it) } ?: 0L) <= now
  val phase = if (over) "baroUnknown" else if (coming) "baroComing" else "baroHere"
  val gold = MaterialTheme.colorScheme.primary
  Box(Modifier.fillMaxWidth().clip(cardShape).border(1.dp, gold.copy(alpha = 0.35f), cardShape).clickable(onClick = onClick)) {
    Artwork(publicUrl("sections/baro-ki-teer.png"), Modifier.matchParentSize(), ContentScale.Crop)
    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.35f)))))
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(t(phase).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Black, color = WF.gold)
      Text("Baro Ki'Teer", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
      trader.location?.let { Text(it, fontSize = 14.sp, color = Color.White.copy(alpha = 0.85f)) }
      if (!over) {
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(t(if (coming) "widgetBaroArrives" else "widgetBaroLeaves"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
          HomeTimer(if (coming) trader.arrives else trader.expiry, color = Color.White, fontSize = 14)
        }
      }
    }
  }
}

/** The Sortie or the Archon Hunt: who, and the three missions in order. */
@Composable
fun HomeHuntCard(title: String, hunt: HomeHunt, onClick: () -> Unit) {
  val dim = MaterialTheme.colorScheme.onSurfaceVariant
  val dark = MaterialTheme.colorScheme.background == Color.Black
  val shard = when (hunt.shard) {
    "crimson" -> "Crimson Archon Shard" to if (dark) Color(0xFFF0606E) else Color(0xFFB02A36)
    "amber" -> "Amber Archon Shard" to if (dark) Color(0xFFF0B83C) else Color(0xFF96690A)
    "azure" -> "Azure Archon Shard" to if (dark) Color(0xFF5FAEF5) else Color(0xFF1F66B0)
    else -> null
  }
  val color = shard?.second ?: MaterialTheme.colorScheme.primary
  Box(Modifier.border(1.dp, color.copy(alpha = 0.35f), cardShape)) {
    WFCard(onClick = onClick, verticalSpacing = 12.dp) {
      Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
          Text(title.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Black, color = color)
          Text(hunt.boss, fontWeight = FontWeight.Bold)
          if (hunt.faction.isNotEmpty()) Text(td(hunt.faction), fontSize = 12.sp, color = dim)
        }
        HomeTimer(hunt.expiry, color = dim)
      }
      hunt.steps.forEachIndexed { index, step ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(Modifier.size(22.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text("${index + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
          }
          Column {
            Text(td(step.missionType), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(listOfNotNull(step.node, step.modifier).joinToString(" · "), fontSize = 12.sp, color = dim)
          }
        }
      }
      shard?.let { (name, tint) ->
        Row(
          Modifier.clip(CircleShape).background(tint.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Outlined.Diamond, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
          Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tint)
        }
      }
    }
  }
}

@Composable
private fun Badge(icon: ImageVector) {
  val accent = MaterialTheme.colorScheme.primary
  Box(Modifier.size(44.dp).clip(cardShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
    Icon(icon, contentDescription = null, tint = accent)
  }
}

@Composable
fun HomeHonorCard(honor: HomeHonor, onClick: () -> Unit) {
  WFCard(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Badge(Icons.Outlined.Shield)
      Column(Modifier.weight(1f)) {
        Text(t("homeTeshin"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(honor.reward, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        // Steel Essence is what Teshin takes.
        Text("${honor.cost} Steel Essence", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
      }
      HomeTimer(honor.expiry, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** How many fissures are open for each relic tier, on the normal star chart or on the Steel Path. */
@Composable
fun HomeFissureGrid(fissures: List<HomeFissure>, hard: Boolean, onMode: (Boolean) -> Unit, onClick: () -> Unit) {
  val now = clock(30)
  val tally = remember(fissures, hard, now) { fissureTally(fissures, hard, now) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SegmentedControl(listOf("normal" to t("normal"), "steelPath" to t("steelPath")), if (hard) "steelPath" else "normal") { onMode(it == "steelPath") }
    for (row in tally.chunked(3)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (item in row) {
          Column(
            Modifier.weight(1f).alpha(if (item.count == 0u) 0.45f else 1f).clip(cardShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text("${item.count}", fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(td(item.tier.uppercase()), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
fun HomeCircuitCard(circuit: HomeCircuit) {
  WFCard(verticalSpacing = 12.dp) {
    if (circuit.warframes.isNotEmpty()) CircuitRow(t("warframes"), circuit.warframes)
    if (circuit.weapons.isNotEmpty()) CircuitRow("Incarnon · ${t("steelPath")}", circuit.weapons)
  }
}

@Composable
private fun CircuitRow(title: String, names: List<String>) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Text(names.joinToString(" · "), fontSize = 15.sp, fontWeight = FontWeight.Medium)
  }
}

@Composable
fun HomeEventCard(event: EventCard) {
  val dim = MaterialTheme.colorScheme.onSurfaceVariant
  WFCard(verticalSpacing = 8.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(event.title, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
      HomeTimer(event.expiry, color = dim)
    }
    Text(event.node, fontSize = 15.sp, color = dim)
    event.progress?.let { progress ->
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(progress = { (progress / 100).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.weight(1f), drawStopIndicator = {})
        Text("%.0f%%".format(progress), fontSize = 12.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
fun HomeNightwaveCard(nightwave: NightwaveSummary, onClick: () -> Unit) {
  val dim = MaterialTheme.colorScheme.onSurfaceVariant
  WFCard(Modifier.padding(top = 12.dp), onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Badge(Icons.Outlined.Sensors)
      Column(Modifier.weight(1f)) {
        Text(t("nightwave"), fontWeight = FontWeight.Bold)
        Text(tf("seasonNumber", nightwave.season ?: 0), fontSize = 12.sp, color = dim)
      }
      HomeTimer(nightwave.expiry, color = dim)
      Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = dim)
    }
  }
}

@Composable
fun HomeNewsCarousel(news: List<NewsCard>, open: (String) -> Unit) {
  val locale = java.util.Locale.forLanguageTag(LocalSettings.current.languageCode)
  val format = remember(locale) { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
  Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    for (item in news) {
      Column(
        Modifier.width(250.dp).let { base -> item.link?.let { link -> base.clickable { open(link) } } ?: base },
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Artwork(item.image, Modifier.fillMaxWidth().height(132.dp).clip(cardShape), ContentScale.Crop)
        Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        item.date?.let { expiryUnix(it) }?.let { seconds ->
          Text(format.format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault())), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

/** A small way into a Codex category: four of them share a row. */
@Composable
fun HomeCodexTile(category: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  Column(
    modifier.clip(cardShape).background(WF.artwork).clickable(onClick = onClick).padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Artwork(categoryImageUrl(category), Modifier.fillMaxWidth().height(56.dp))
    Text(t(category), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
  }
}
