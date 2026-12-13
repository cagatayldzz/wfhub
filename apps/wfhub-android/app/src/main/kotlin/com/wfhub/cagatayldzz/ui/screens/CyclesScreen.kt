package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.Locale
import uniffi.wfhub_core.CycleState
import uniffi.wfhub_core.Route
import uniffi.wfhub_core.cycleRoutes
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.parseCycle

@Composable
fun CyclesScreen(nav: NavController) {
  val settings = LocalSettings.current
  val state = load(settings.platform, refreshSeconds = 60) {
    coroutineScope {
      cycleRoutes().map { route ->
        async {
          val answer = WorldState.getOrNull(settings.platform, route.endpoint)
          Triple(route, answer?.let { runCatching { parseCycle(it.body) }.getOrNull() }, answer?.stale == true)
        }
      }.awaitAll()
    }
  }
  DetailScreen(nav, t("cycles")) {
    LoadedContent(state) { cycles ->
      LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (cycles.any { it.third }) {
          item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(cycles) { (route, cycle) -> CycleCard(route, cycle) }
        if (cycles.any { it.second == null }) {
          item { Button(onClick = state.reload) { Text(t("retry")) } }
        }
      }
    }
  }
}

@Composable
private fun CycleCard(route: Route, cycle: CycleState?) {
  WFCard {
    Text(td(route.title), fontWeight = FontWeight.Bold)
    if (cycle == null) {
      Text(t("unableToLoad"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
      Row {
        Text(td(cycle.state), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(end = 8.dp))
        cycle.expiry?.let { expiryUnix(it) }?.let { CycleCountdown(it) }
      }
    }
  }
}

@Composable
private fun CycleCountdown(expiry: Long) {
  val remaining by produceState((expiry - System.currentTimeMillis() / 1000).coerceAtLeast(0), expiry) {
    while (value > 0) {
      delay(1_000)
      value = (expiry - System.currentTimeMillis() / 1000).coerceAtLeast(0)
    }
  }
  Text(if (remaining == 0L) t("expired") else String.format(
    Locale.ROOT, "%d:%02d:%02d", remaining / 3600, remaining / 60 % 60, remaining % 60,
  ), fontWeight = FontWeight.Bold)
}
