package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.HomeBlock
import com.wfhub.cagatayldzz.data.HomeLayout
import com.wfhub.cagatayldzz.ui.*

/** Which parts the Home screen shows and in which order (opened from the settings). Changes apply at once. iOS: `EditHomeView`. */
@Composable
fun EditHomeScreen(nav: NavController) {
  val settings = LocalSettings.current
  val layout = HomeLayout.of(settings.homeLayout)
  val muted = MaterialTheme.colorScheme.onSurfaceVariant

  DetailScreen(nav, t("editHomeScreen")) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ) {
        Column {
          layout.order.forEachIndexed { index, block ->
            key(block) {
              if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
              val title = title(block)
              val up = "${t("moveUp")}: $title"
              val down = "${t("moveDown")}: $title"
              Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), color = if (block in layout.hidden) muted else MaterialTheme.colorScheme.onSurface)
                IconButton(onClick = { settings.updateHomeLayout(layout.move(block, -1).stored) }, enabled = index > 0) {
                  Icon(Icons.Filled.KeyboardArrowUp, contentDescription = up)
                }
                IconButton(onClick = { settings.updateHomeLayout(layout.move(block, 1).stored) }, enabled = index < layout.order.lastIndex) {
                  Icon(Icons.Filled.KeyboardArrowDown, contentDescription = down)
                }
                Switch(
                  checked = block !in layout.hidden,
                  onCheckedChange = { settings.updateHomeLayout(layout.toggle(block).stored) },
                  modifier = Modifier.padding(start = 8.dp).semantics { contentDescription = title },
                )
              }
            }
          }
        }
      }
      Text(t("editHomeScreenHint"), Modifier.padding(horizontal = 16.dp), color = muted, fontSize = 13.sp)
      TextButton(onClick = { settings.updateHomeLayout("") }, enabled = settings.homeLayout.isNotEmpty()) { Text(t("resetToDefault")) }
    }
  }
}

@Composable
private fun title(block: HomeBlock): String = when (block) {
  HomeBlock.Worlds -> t("homeWorlds")
  HomeBlock.Today -> t("homeToday")
  HomeBlock.Mastery -> t("masteryRankChecklist")
  HomeBlock.Trader -> "Baro Ki'Teer"
  HomeBlock.Alerts -> t("alerts")
  HomeBlock.Events -> t("events")
  HomeBlock.News -> t("news")
}
