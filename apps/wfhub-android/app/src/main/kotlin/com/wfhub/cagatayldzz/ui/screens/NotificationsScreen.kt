package com.wfhub.cagatayldzz.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.notify.Notifications
import com.wfhub.cagatayldzz.ui.t
import com.wfhub.cagatayldzz.ui.tf
import uniffi.wfhub_core.NotifyPrefs
import uniffi.wfhub_core.notifyLeadChoices

/** Which local notifications the player wants. All are off at first; the permission is asked when one is turned on. */
@Composable
fun NotificationsScreen(nav: NavController) {
  val context = LocalContext.current
  var prefs by remember { mutableStateOf(Notifications.read(context)) }
  var enabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
  var exact by remember { mutableStateOf(Notifications.canBeExact(context)) }
  var denied by remember { mutableStateOf(false) }
  /** What is turned on once the permission is given. */
  var pending by remember { mutableStateOf<NotifyPrefs?>(null) }

  fun save(value: NotifyPrefs) {
    prefs = value
    Notifications.write(context, value)
    Notifications.refresh(context)
  }

  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    if (granted) pending?.let(::save)
    denied = !granted
    pending = null
  }

  fun toggle(on: Boolean, value: NotifyPrefs) {
    if (!on) return save(value)
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      pending = value
      permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
      save(value)
    } else {
      denied = true
    }
  }

  // Also after coming back from the system settings.
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    if (enabled) denied = false
    exact = Notifications.canBeExact(context)
    Notifications.refresh(context)
  }

  val anyOn = prefs.baro || prefs.cetus || prefs.vallis || prefs.daily || prefs.weekly

  DetailScreen(nav, t("notifications")) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
      if (denied || (anyOn && !enabled)) {
        Card {
          Text(t("notifyDenied"), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
          LinkText(t("notifyOpenSettings")) {
            context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
          }
        }
      }
      Card {
        SwitchRow(t("notifyBaro"), prefs.baro) { toggle(it, prefs.copy(baro = it)) }
      }
      Card {
        SwitchRow(t("notifyCetus"), prefs.cetus) { toggle(it, prefs.copy(cetus = it)) }
        SwitchRow(t("notifyVallis"), prefs.vallis) { toggle(it, prefs.copy(vallis = it)) }
        LeadRow(prefs.leadMinutes) { save(prefs.copy(leadMinutes = it)) }
        // Without this permission Android may ring a few minutes late.
        if (Build.VERSION.SDK_INT >= 31 && !exact && anyOn) {
          LinkText(t("notifyPrecise")) {
            context.startActivity(Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
          }
        }
      }
      Card {
        SwitchRow(t("notifyDaily"), prefs.daily) { toggle(it, prefs.copy(daily = it)) }
        SwitchRow(t("notifyWeekly"), prefs.weekly) { toggle(it, prefs.copy(weekly = it)) }
      }
    }
  }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) { Column(content = content) }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp)
      .padding(horizontal = 16.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(title, Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = null)
  }
}

@Composable
private fun LeadRow(selected: UInt, onPick: (UInt) -> Unit) {
  var open by remember { mutableStateOf(false) }
  val accent = MaterialTheme.colorScheme.primary
  Box {
    Row(
      Modifier.fillMaxWidth().clickable { open = true }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(t("notifyLead"), Modifier.weight(1f))
      Text(tf("notifyMinutes", selected), color = accent)
      Icon(Icons.Filled.UnfoldMore, null, Modifier.size(18.dp), tint = accent)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      notifyLeadChoices().forEach { minutes ->
        DropdownMenuItem(
          text = { Text(tf("notifyMinutes", minutes)) },
          trailingIcon = if (minutes == selected) { { Icon(Icons.Outlined.Check, null) } } else null,
          onClick = { onPick(minutes); open = false },
        )
      }
    }
  }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
  Text(text, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), color = MaterialTheme.colorScheme.primary)
}
