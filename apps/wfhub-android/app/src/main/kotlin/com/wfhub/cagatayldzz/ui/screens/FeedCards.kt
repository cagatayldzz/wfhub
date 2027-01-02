package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.FeedCard
import uniffi.wfhub_core.expiryUnix

private class FeedLook(val icon: ImageVector, val color: Color)

private fun look(icon: ImageVector, color: Long) = FeedLook(icon, Color(0xFF000000 or color))

/** The icon and colour of a feed card, by the `look` the core gives it. iOS: `feedLook`. */
private fun feedLook(name: String): FeedLook = when (name) {
  // Things.
  "forma" -> look(Icons.Filled.Hexagon, 0xC79A3B)
  "reactor" -> look(Icons.Filled.Bolt, 0x3B8FD9)
  "catalyst" -> look(Icons.Filled.Science, 0x9B6BD3)
  "blueprint" -> look(Icons.Filled.Description, 0x4F86C6)
  "mod" -> look(Icons.Filled.Style, 0xB0703C)
  "endo" -> look(Icons.Filled.AutoAwesome, 0x2FA5A0)
  "kuva" -> look(Icons.Filled.WaterDrop, 0xC8453C)
  "nitain" -> look(Icons.Filled.Diamond, 0xD0609A)
  "relic" -> look(Icons.Filled.ChangeHistory, 0xA98B5D)
  "arcane" -> look(Icons.Filled.Verified, 0x7A6FE0)
  "platinum" -> look(Icons.Filled.Toll, 0x8FA6BF)
  "credits" -> look(Icons.Filled.Paid, 0x8C8F94)
  "part" -> look(Icons.Filled.Settings, 0x7F93A8)
  "pack" -> look(Icons.Filled.CardGiftcard, 0xD48B35)
  "cosmetic" -> look(Icons.Filled.Palette, 0xC765A8)
  // Missions.
  "survival" -> look(Icons.Filled.Favorite, 0xD05757)
  "defense" -> look(Icons.Filled.Shield, 0x3B8FD9)
  "mobile" -> look(Icons.Filled.SettingsInputAntenna, 0x2FA5A0)
  "extermination" -> look(Icons.Filled.GpsFixed, 0xD9743B)
  "capture" -> look(Icons.Filled.Lock, 0x4FA36A)
  "spy" -> look(Icons.Filled.Visibility, 0x9B6BD3)
  "rescue" -> look(Icons.AutoMirrored.Filled.DirectionsRun, 0x4FA36A)
  "sabotage" -> look(Icons.Filled.Build, 0xC79A3B)
  "assassination" -> look(Icons.Filled.GppBad, 0xC8453C)
  "interception" -> look(Icons.Filled.Sensors, 0x4F86C6)
  "excavation" -> look(Icons.Filled.Hardware, 0xA98B5D)
  "disruption" -> look(Icons.Filled.VpnKey, 0xD0609A)
  "void" -> look(Icons.Filled.Cyclone, 0x7A6FE0)
  "mission" -> look(Icons.Filled.Map, 0x6E9A5B)
  // Factions.
  "grineer" -> look(Icons.Filled.LocalFireDepartment, 0xC8453C)
  "corpus" -> look(Icons.Filled.ViewInAr, 0x3B8FD9)
  "infested", "infestation" -> look(Icons.Filled.BugReport, 0x6E9A5B)
  "orokin" -> look(Icons.Filled.WbSunny, 0xC79A3B)
  "sentient" -> look(Icons.Filled.MonitorHeart, 0x9B6BD3)
  // Relic tiers.
  "lith" -> look(Icons.Filled.ChangeHistory, 0xB5805A)
  "meso" -> look(Icons.Filled.ChangeHistory, 0x2FA5A0)
  "neo" -> look(Icons.Filled.ChangeHistory, 0x4F86C6)
  "axi" -> look(Icons.Filled.ChangeHistory, 0xC79A3B)
  "requiem" -> look(Icons.Filled.ChangeHistory, 0xC8453C)
  "omnia" -> look(Icons.Filled.ChangeHistory, 0x9B6BD3)
  // Labels.
  "steel" -> look(Icons.Filled.Security, 0x8FA6BF)
  "event" -> look(Icons.Filled.Flag, 0xD9743B)
  "target" -> look(Icons.Filled.CenterFocusStrong, 0x2FA5A0)
  "archwing" -> look(Icons.AutoMirrored.Filled.Send, 0x4F86C6)
  "warning" -> look(Icons.Filled.Warning, 0xD9953B)
  "sale" -> look(Icons.Filled.Sell, 0x4FA36A)
  "featured" -> look(Icons.Filled.Star, 0xC79A3B)
  "popular" -> look(Icons.Filled.Whatshot, 0xD9743B)
  "active" -> look(Icons.Filled.CheckCircle, 0x4FA36A)
  "inactive" -> look(Icons.Filled.Bedtime, 0x8C8F94)
  "news" -> look(Icons.Filled.Newspaper, 0x4F86C6)
  "update" -> look(Icons.Filled.Download, 0x4FA36A)
  "prime" -> look(Icons.Filled.WorkspacePremium, 0xC79A3B)
  "stream" -> look(Icons.Filled.LiveTv, 0x9B6BD3)
  else -> look(Icons.Filled.Inventory2, 0x6E9A5B)
}

@Composable
private fun FeedIcon(name: String, size: Dp = 40.dp) {
  val look = feedLook(name)
  Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.22f)).background(look.color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
    Icon(look.icon, contentDescription = null, tint = look.color, modifier = Modifier.size(size * 0.55f))
  }
}

/** One card of an activity screen, in the style of `AlertDetailCard`. iOS: `FeedDetailCard`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedDetailCard(card: FeedCard) {
  val uri = LocalUriHandler.current
  val color = feedLook(card.look).color
  val shape = RoundedCornerShape(12.dp)
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
      .border(
        if (card.highlighted) 1.5.dp else 1.dp,
        if (card.highlighted) color.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), shape,
      )
      .let { base -> card.link?.let { link -> base.clickable { uri.openUri(link) } } ?: base },
  ) {
    card.image?.let { Artwork(it, Modifier.fillMaxWidth().height(170.dp), ContentScale.Crop) }
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      FeedIcon(card.look)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(card.title, style = MaterialTheme.typography.titleMedium)
        card.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) }
        card.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        card.rows.forEach { row ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeedIcon(row.look, 28.dp)
            Column {
              Text(row.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
              row.detail?.let { Text(it, fontSize = 13.sp, color = muted) }
            }
          }
        }
        card.progress?.let { progress ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(progress = { progress.fraction.toFloat() }, Modifier.weight(1f), color = color)
            Text(progress.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = muted)
          }
        }
        card.date?.let { expiryUnix(it) }?.let { seconds ->
          val locale = java.util.Locale.forLanguageTag(LocalSettings.current.languageCode)
          val date = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", locale)
            .format(java.time.Instant.ofEpochSecond(seconds).atZone(java.time.ZoneId.systemDefault()))
          Text(date, fontSize = 12.sp, color = muted)
        }
        val timer = isFuture(card.expiry)
        if (card.tags.isNotEmpty() || timer) {
          Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              card.tags.forEach { tag ->
                val look = feedLook(tag.look)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Icon(look.icon, contentDescription = null, tint = look.color, modifier = Modifier.size(13.dp))
                  Text(tag.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = look.color)
                }
              }
            }
            if (timer) {
              TimerLabel(card.expiry, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).padding(horizontal = 8.dp, vertical = 4.dp))
            }
          }
        }
      }
    }
  }
}
