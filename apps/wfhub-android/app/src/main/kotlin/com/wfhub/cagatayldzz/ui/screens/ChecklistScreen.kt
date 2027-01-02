package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.ui.Countdown
import com.wfhub.cagatayldzz.ui.LocalSettings
import com.wfhub.cagatayldzz.ui.SegmentedControl
import com.wfhub.cagatayldzz.ui.WFCard
import com.wfhub.cagatayldzz.ui.t
import com.wfhub.cagatayldzz.ui.tf
import kotlinx.coroutines.delay
import uniffi.wfhub_core.Objective
import uniffi.wfhub_core.ObjectiveList
import uniffi.wfhub_core.ResetRule
import uniffi.wfhub_core.objectiveAdd
import uniffi.wfhub_core.objectiveList
import uniffi.wfhub_core.objectiveRemove
import uniffi.wfhub_core.objectiveSetDone
import uniffi.wfhub_core.objectiveSetHidden

// The daily objective checklist. The player ticks it by hand; which objectives there are and when they reset is decided by the shared
// core (`objective_list`). The one stored text stays in this device's preferences (no game account). The same as iOS's `ChecklistView`.

private fun now(): Long = System.currentTimeMillis() / 1000

/** The checklist as it is now, looked at again every 15 seconds so that a reset clears the marks on screen. */
@Composable
private fun currentList(): ObjectiveList {
  val settings = LocalSettings.current
  var time by remember { mutableLongStateOf(now()) }
  LaunchedEffect(Unit) {
    while (true) {
      time = now()
      delay(15_000)
    }
  }
  val stored = settings.objectives
  val language = settings.languageCode
  return remember(stored, language, time) { objectiveList(stored, language, time) }
}

/** The Home screen's way into the checklist, with today's progress. */
@Composable
fun ChecklistCard(onClick: () -> Unit) {
  val list = currentList()
  WFCard(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          progress = { list.done.toFloat() / maxOf(list.total.toInt(), 1) }, modifier = Modifier.size(52.dp), strokeWidth = 6.dp,
          trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        )
        Text("${list.done}/${list.total}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(t("dailyChecklist"), fontWeight = FontWeight.Bold)
        Text(tf("checklistProgress", list.done, list.total), color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
fun ChecklistScreen(nav: NavController) {
  val settings = LocalSettings.current
  val list = currentList()
  var editing by rememberSaveable { mutableStateOf(false) }
  var newTitle by rememberSaveable { mutableStateOf("") }
  var weekly by rememberSaveable { mutableStateOf(false) }

  fun add() {
    val changed = objectiveAdd(settings.objectives, newTitle, if (weekly) ResetRule.WEEKLY else ResetRule.DAILY)
    if (changed == settings.objectives) return
    settings.updateObjectives(changed)
    newTitle = ""
  }

  DetailScreen(nav, t("dailyChecklist")) {
    val sections = listOf(
      t("daily") to list.items.filter { it.rule != ResetRule.WEEKLY },
      t("weekly") to list.items.filter { it.rule == ResetRule.WEEKLY },
    )
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(t("checklistLocalNote"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f))
          TextButton(onClick = { editing = !editing }) { Text(t(if (editing) "checklistFinish" else "checklistEdit")) }
        }
      }
      for ((title, all) in sections) {
        val shown = if (editing) all else all.filter { !it.hidden }
        if (shown.isEmpty()) continue
        item { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
        items(shown, key = { it.id }) { objective ->
          if (editing) {
            EditRow(
              objective,
              onShow = { show -> settings.updateObjectives(objectiveSetHidden(settings.objectives, objective.id, !show)) },
              onDelete = { settings.updateObjectives(objectiveRemove(settings.objectives, objective.id)) },
            )
          } else {
            CheckRow(objective) { done -> settings.updateObjectives(objectiveSetDone(settings.objectives, objective.id, done, now())) }
          }
        }
      }
      if (editing && list.canAdd) {
        item {
          Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = newTitle,
              onValueChange = { newTitle = it },
              label = { Text(t("checklistNewObjective")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { add() }),
              modifier = Modifier.fillMaxWidth(),
            )
            SegmentedControl(listOf("daily" to t("daily"), "weekly" to t("weekly")), if (weekly) "weekly" else "daily") { weekly = it == "weekly" }
            Button(onClick = { add() }, enabled = newTitle.isNotBlank()) { Text(t("checklistAdd")) }
          }
        }
      }
    }
  }
}

@Composable
private fun CheckRow(objective: Objective, onDone: (Boolean) -> Unit) {
  WFCard(padding = 0.dp) {
    Row(
      Modifier.toggleable(value = objective.done, role = Role.Checkbox, onValueChange = onDone).padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Checkbox(checked = objective.done, onCheckedChange = null)
      Text(
        objective.title,
        textDecoration = if (objective.done) TextDecoration.LineThrough else null,
        color = if (objective.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      Countdown(objective.resetsAt, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun EditRow(objective: Objective, onShow: (Boolean) -> Unit, onDelete: () -> Unit) {
  WFCard(padding = 0.dp) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(objective.title, modifier = Modifier.weight(1f))
      if (objective.custom) {
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "${t("checklistDelete")}: ${objective.title}") }
      } else {
        Switch(checked = !objective.hidden, onCheckedChange = onShow)
      }
    }
  }
}
