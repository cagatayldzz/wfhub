package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.ActivityEntry
import uniffi.wfhub_core.AlertInfo
import uniffi.wfhub_core.expiryUnix

private class Look(val icon: ImageVector, val color: Color)

/** The icon and colour of an alert, taken from its first reward; credits when it gives nothing else. */
private fun rewardLook(kind: String?): Look = when (kind) {
  "forma" -> Look(Icons.Filled.Hexagon, Color(0xFFC79A3B))
  "reactor" -> Look(Icons.Filled.Bolt, Color(0xFF3B8FD9))
  "catalyst" -> Look(Icons.Filled.Science, Color(0xFF9B6BD3))
  "blueprint" -> Look(Icons.Filled.Description, Color(0xFF4F86C6))
  "mod" -> Look(Icons.Filled.Style, Color(0xFFB0703C))
  "endo" -> Look(Icons.Filled.AutoAwesome, Color(0xFF2FA5A0))
  "kuva" -> Look(Icons.Filled.WaterDrop, Color(0xFFC8453C))
  "nitain" -> Look(Icons.Filled.Diamond, Color(0xFFD0609A))
  null -> Look(Icons.Filled.Paid, Color(0xFF8C8F94))
  else -> Look(Icons.Filled.Inventory2, Color(0xFF6E9A5B))
}

private fun rewardText(alert: AlertInfo): String =
  (alert.rewards.map { if (it.count > 1) "%,d × %s".format(it.count, it.name) else it.name } +
    listOfNotNull(alert.credits.takeIf { it > 0 }?.let { "%,d cr".format(it) })).joinToString(", ")

/** An alert on the Home screen, a row of `HomeRows`: where, what it gives and the time left. iOS: `AlertHomeRow`. */
@Composable
fun AlertHomeRow(entry: ActivityEntry, alert: AlertInfo) {
  val look = rewardLook(alert.rewards.firstOrNull()?.kind)
  HomeRow(entry.title, rewardText(alert), look.icon, look.color) { HomeTimer(entry.expiry, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** One alert: what it gives, then where and how hard. iOS: `AlertDetailCard`. */
@Composable
fun AlertDetailCard(entry: ActivityEntry, alert: AlertInfo) {
  val variant = when (alert.variant) {
    "gift" -> t("alertGift")
    "nightmare" -> t("alertNightmare")
    "archwing" -> t("alertArchwing")
    else -> null
  }
  val rewards = rewardText(alert)
  val facts = listOfNotNull(
    alert.missionType.takeIf { it.isNotEmpty() }?.let { td(it) },
    alert.faction.takeIf { it.isNotEmpty() }?.let { td(it) },
    alert.levels?.let { tf("alertLevel", it) },
    alert.waves?.let { tf("alertWaves", it) },
  ).joinToString(" · ")
  val look = rewardLook(alert.rewards.firstOrNull()?.kind)
  WFCard {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)).background(look.color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Icon(look.icon, contentDescription = null, tint = look.color, modifier = Modifier.size(22.dp))
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(entry.title, style = MaterialTheme.typography.titleMedium)
        if (facts.isNotEmpty()) Text(facts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (rewards.isNotEmpty()) Text(rewards, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          variant?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
          Spacer(Modifier.weight(1f))
          if (entry.expiry?.let { expiryUnix(it) }?.let { it > System.currentTimeMillis() / 1000 } == true) {
            TimerLabel(entry.expiry, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).padding(horizontal = 8.dp, vertical = 4.dp))
          }
        }
      }
    }
  }
}
