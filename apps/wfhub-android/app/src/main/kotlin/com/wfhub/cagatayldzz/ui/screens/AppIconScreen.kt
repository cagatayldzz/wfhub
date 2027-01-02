package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.billing.GoldLedger
import com.wfhub.cagatayldzz.billing.GoldShop
import com.wfhub.cagatayldzz.data.AppIcon
import com.wfhub.cagatayldzz.data.AppIcons
import com.wfhub.cagatayldzz.ui.t

/** The launcher icon picker (opened from the settings). Every icon but the usual one is unlocked once with WFHub gold. The change happens when the player leaves the app, see [AppIcons.apply]. */
@Composable
fun AppIconScreen(nav: NavController) {
  val context = LocalContext.current
  var selected by remember { mutableStateOf(AppIcons.selected(context)) }
  val colors = MaterialTheme.colorScheme
  // The locked icon that was tapped.
  var unlocking by remember { mutableStateOf<AppIcon?>(null) }
  var poor by remember { mutableStateOf(false) }
  fun pick(icon: AppIcon) {
    AppIcons.choose(context, icon.id)
    selected = icon.id
  }
  DetailScreen(nav, "") {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(t("appIconTitle"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      Text(t("appIconAndroidHint"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
      Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)
          .clickable(onClickLabel = t("openStore")) { nav.navigate("store") }.heightIn(min = 52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(t("yourGold"), Modifier.weight(1f))
        GoldAmount(GoldShop.ledger.balance)
        Icon(Icons.Filled.AddCircle, null, tint = colors.primary)
      }
      Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)) {
        AppIcons.all.forEachIndexed { index, icon ->
          if (index > 0) HorizontalDivider(Modifier.padding(start = 90.dp), color = colors.outlineVariant)
          Row(
            Modifier.fillMaxWidth().clickable {
              when {
                selected == icon.id -> {}
                GoldShop.ledger.owns(icon.id) -> pick(icon)
                GoldShop.ledger.balance >= GoldLedger.ICON_PRICE -> unlocking = icon
                else -> poor = true
              }
            }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // As a launcher shows it: the middle 72 of the 108 dp of the layers.
            Box(Modifier.size(60.dp).clip(RoundedCornerShape(13.dp)).background(colorResource(icon.background)), contentAlignment = Alignment.Center) {
              Image(painterResource(icon.foreground), null, Modifier.requiredSize(90.dp))
            }
            Text(t(icon.nameKey), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (selected == icon.id) {
              Icon(Icons.Outlined.Check, null, tint = colors.primary)
            } else if (!GoldShop.ledger.owns(icon.id)) {
              Icon(Icons.Filled.Lock, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
              GoldAmount(GoldLedger.ICON_PRICE)
            }
          }
        }
      }
    }
  }
  unlocking?.let { icon ->
    AlertDialog(
      onDismissRequest = { unlocking = null },
      confirmButton = {
        TextButton(onClick = {
          if (GoldShop.unlock(icon.id)) pick(icon)
          unlocking = null
        }) { Text("${t("unlock")} (${GoldLedger.ICON_PRICE} ${t("gold")})") }
      },
      dismissButton = { TextButton(onClick = { unlocking = null }) { Text(t("cancel")) } },
      title = { Text(t("unlockIconTitle")) },
      text = { Text(t(icon.nameKey)) },
    )
  }
  if (poor) {
    AlertDialog(
      onDismissRequest = { poor = false },
      confirmButton = {
        TextButton(onClick = {
          poor = false
          nav.navigate("store")
        }) { Text(t("openStore")) }
      },
      dismissButton = { TextButton(onClick = { poor = false }) { Text(t("cancel")) } },
      title = { Text(t("notEnoughGold")) },
    )
  }
}
