package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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

private class Look(val icon: ImageVector, val color: Color)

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

/** One alert: what it gives first (icon and colour by reward), then where and how hard. iOS: `AlertDetailCard`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertDetailCard(entry: ActivityEntry, alert: AlertInfo) {
  val main = alert.rewards.firstOrNull()
  val look = rewardLook(main?.kind)
  val variant = when (alert.variant) {
    "gift" -> Triple(t("alertGift"), Icons.Filled.CardGiftcard, Color(0xFF2FA5A0))
    "nightmare" -> Triple(t("alertNightmare"), Icons.Filled.Bolt, Color(0xFFC8453C))
    "archwing" -> Triple(t("alertArchwing"), Icons.Filled.AutoAwesome, Color(0xFF3B8FD9))
    else -> null
  }
  WFCard(Modifier.border(1.5.dp, look.color.copy(alpha = 0.45f), RoundedCornerShape(12.dp)), verticalSpacing = 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      variant?.let { (label, icon, color) ->
        Row(
          Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
          Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        }
      }
      Box(Modifier.weight(1f))
      TimerLabel(entry.expiry)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(look.color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(look.icon, contentDescription = null, tint = look.color, modifier = Modifier.size(26.dp))
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val headline = main?.let { if (it.count > 1) "%,d × %s".format(it.count, it.name) else it.name }
          ?: if (alert.credits > 0) "%,d".format(alert.credits) else td(entry.title)
        Text(headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(entry.title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    val extra = alert.rewards.drop(1)
    // Credits are the headline when there is no item.
    val credits = alert.credits.takeIf { it > 0 && main != null }
    if (extra.isNotEmpty() || credits != null) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        extra.forEach { RewardChip(rewardLook(it.kind), if (it.count > 1) "%,d × %s".format(it.count, it.name) else it.name) }
        credits?.let { RewardChip(rewardLook(null), "%,d".format(it)) }
      }
    }
    val facts = listOfNotNull(
      alert.missionType.takeIf { it.isNotEmpty() }?.let { td(it) },
      alert.faction.takeIf { it.isNotEmpty() }?.let { td(it) },
      alert.levels?.let { tf("alertLevel", it) },
      alert.waves?.let { tf("alertWaves", it) },
    )
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun RewardChip(look: Look, label: String) {
  Row(
    Modifier.clip(CircleShape).background(look.color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(look.icon, contentDescription = null, tint = look.color, modifier = Modifier.size(13.dp))
    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
  }
}
