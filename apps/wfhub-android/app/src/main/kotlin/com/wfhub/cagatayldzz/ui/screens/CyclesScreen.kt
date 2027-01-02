package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.data.load
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import uniffi.wfhub_core.CycleState
import uniffi.wfhub_core.Route
import uniffi.wfhub_core.cycleRoutes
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
      LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (cycles.any { it.third }) {
          item { Text(t("showingLastKnownData"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item {
          HomeRows {
            cycles.forEachIndexed { index, (route, cycle) ->
              if (index > 0) HomeDivider()
              CycleRow(route, cycle)
            }
          }
        }
        if (cycles.any { it.second == null }) {
          item { Button(onClick = state.reload) { Text(t("retry")) } }
        }
      }
    }
  }
}

/** A world as a row of the Home screen: its name, the state of its sky and the time left. */
@Composable
private fun CycleRow(route: Route, cycle: CycleState?) {
  HomeRow(td(route.title), cycle?.let { td(it.state) } ?: t("unableToLoad"), cycleIcon(cycle?.state.orEmpty())) {
    HomeTimer(cycle?.expiry, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
