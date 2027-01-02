package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.billing.GoldLedger
import com.wfhub.cagatayldzz.billing.GoldShop
import com.wfhub.cagatayldzz.billing.RemoveAds
import com.wfhub.cagatayldzz.ui.t

/** WFHub's own store: gold packs and "Remove ads". Not the Warframe Market of the Market tab. */
@Composable
fun StoreScreen(nav: NavController) {
  val activity = LocalContext.current as? android.app.Activity
  val colors = MaterialTheme.colorScheme
  LaunchedEffect(Unit) {
    GoldShop.loadProducts()
    RemoveAds.loadProduct()
  }
  DetailScreen(nav, "") {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(t("store"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      Text(t("storeNote"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)

      StoreCard {
        StoreRow {
          Text(t("yourGold"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
          GoldAmount(GoldShop.ledger.balance)
        }
      }

      StoreCard {
        GoldLedger.packs.forEachIndexed { index, pack ->
          if (index > 0) StoreDivider()
          val price = GoldShop.prices[pack.productId]
          StoreRow(onClick = price?.let { { activity?.let { GoldShop.purchase(it, pack.productId) } } }) {
            Box(Modifier.weight(1f)) { GoldAmount(pack.gold) }
            // "—" until Play has the product.
            Text(price ?: "—", color = colors.primary, fontWeight = FontWeight.Bold)
          }
        }
      }

      StoreCard {
        if (RemoveAds.owned) {
          StoreRow {
            Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF2E9E6B))
            Text(t("adsRemoved"))
          }
        } else {
          val price = RemoveAds.price
          StoreRow(onClick = price?.let { { activity?.let(RemoveAds::purchase) } }) {
            Text(t("removeAds"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(price ?: "—", color = colors.primary, fontWeight = FontWeight.Bold)
          }
          StoreDivider()
          StoreRow(onClick = { RemoveAds.restore() }) { Text(t("restorePurchases"), color = colors.primary) }
        }
      }
    }
  }
  RemoveAds.message?.let { key ->
    AlertDialog(
      onDismissRequest = { RemoveAds.message = null },
      confirmButton = { TextButton(onClick = { RemoveAds.message = null }) { Text(t("ok")) } },
      title = { Text(t(key)) },
    )
  }
}

/** A number of WFHub gold with its mark. */
@Composable
internal fun GoldAmount(amount: Int) {
  val label = "$amount ${t("gold")}"
  Row(
    Modifier.clearAndSetSemantics { contentDescription = label },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(Icons.Filled.Hexagon, null, Modifier.size(18.dp), tint = Color(0xFFEDB326))
    Text("%,d".format(amount), fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun StoreCard(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), content = content)
}

@Composable
private fun StoreRow(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
  Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    content = content,
  )
}

@Composable
private fun StoreDivider() {
  HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}
