package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.ui.t

/** How to put the widgets on the home screen (opened from the settings). It describes what `widget/Widgets.kt` offers: keep the two together. */
@Composable
fun WidgetHelpScreen(nav: NavController) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  DetailScreen(nav, "") {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("widgetHelpTitle"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(t("widgetHelpIntro"), style = MaterialTheme.typography.bodyMedium, color = muted)
      }
      HelpSection(t("widgetHelpAvailable")) {
        WidgetInfo(Icons.Filled.Public, t("widgetCyclesName"), t("widgetCyclesDescription"), t("widgetHelpCyclesSizes"))
        HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
        WidgetInfo(Icons.Filled.ShoppingCart, "Baro Ki'Teer", t("widgetBaroDescription"), null)
        HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
        WidgetInfo(Icons.Filled.Checklist, t("dailyChecklist"), t("widgetChecklistDescription"), t("widgetHelpChecklistSizes"))
      }
      HelpSection(t("widgetHelpHomeScreen")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          listOf("widgetHelpAndroidHome1", "widgetHelpAndroidHome2", "widgetHelpAndroidHome3").forEachIndexed { index, key ->
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
              Text(
                "${index + 1}", Modifier.width(30.dp), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold,
              )
              Text(t(key), style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
      Text(t("widgetHelpTapHint"), Modifier.padding(horizontal = 4.dp), fontSize = 13.sp, color = muted)
    }
  }
}

@Composable
private fun HelpSection(title: String, content: @Composable ColumnScope.() -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      title.uppercase(), Modifier.padding(horizontal = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), content = content)
  }
}

@Composable
private fun WidgetInfo(icon: ImageVector, name: String, description: String, note: String?) {
  Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(16.dp),
    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
      Text(description, style = MaterialTheme.typography.bodyMedium)
      if (note != null) Text(note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
