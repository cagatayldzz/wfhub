package com.wfhub.cagatayldzz.notify

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wfhub.cagatayldzz.MainActivity
import com.wfhub.cagatayldzz.R
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.data.WorldState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import uniffi.wfhub_core.NotifyPrefs
import uniffi.wfhub_core.notifyEndpoints
import uniffi.wfhub_core.notifyPlan
import uniffi.wfhub_core.translate

/**
 * Local notifications, no server: what comes next is decided by the Rust core (`notify_plan`). Only one alarm is set, for the soonest; when
 * it rings the notification is shown and the next alarm is set from the answers kept here, so it goes on while the app is closed.
 */
object Notifications {
  private const val CHANNEL = "wfhub"
  private const val ACTION_DELIVER = "com.wfhub.cagatayldzz.NOTIFY"
  /** Events this close together ring at once (seconds). */
  private const val TOGETHER = 30L
  /** An alarm this late (the phone was off) is not worth showing. */
  private const val TOO_LATE = 60 * 60L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  private fun store(context: Context) = context.getSharedPreferences("wfhub_notifications", Context.MODE_PRIVATE)

  fun read(context: Context): NotifyPrefs {
    val prefs = store(context)
    return NotifyPrefs(
      baro = prefs.getBoolean("baro", false),
      cetus = prefs.getBoolean("cetus", false),
      vallis = prefs.getBoolean("vallis", false),
      daily = prefs.getBoolean("daily", false),
      weekly = prefs.getBoolean("weekly", false),
      leadMinutes = prefs.getInt("lead", 5).toUInt(),
    )
  }

  fun write(context: Context, value: NotifyPrefs) {
    store(context).edit()
      .putBoolean("baro", value.baro).putBoolean("cetus", value.cetus).putBoolean("vallis", value.vallis)
      .putBoolean("daily", value.daily).putBoolean("weekly", value.weekly).putInt("lead", value.leadMinutes.toInt())
      .apply()
  }

  /** Gets the game state the choices need and books the next alarm. Outlives the screen that asked. */
  fun refresh(context: Context) {
    val app = context.applicationContext
    scope.launch {
      val platform = Settings(app).platform
      for (endpoint in notifyEndpoints(read(app))) {
        // The last answer stays when there is no network.
        val answer = WorldState.getOrNull(platform, endpoint) ?: continue
        store(app).edit().putString("body.$platform.$endpoint", answer.body).apply()
      }
      book(app)
    }
  }

  fun canBeExact(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

  /** Sets the alarm for the first notification after [now] (Unix seconds), or none. */
  @Synchronized
  fun book(context: Context, now: Long = System.currentTimeMillis() / 1000) {
    val prefs = read(context)
    val settings = Settings(context)
    val bodies = notifyEndpoints(prefs)
      .mapNotNull { endpoint -> store(context).getString("body.${settings.platform}.$endpoint", null)?.let { endpoint to it } }
      .toMap()
    val plan = notifyPlan(prefs, bodies, settings.languageCode, now, 20u)
    val first = plan.firstOrNull()
    val alarms = context.getSystemService(AlarmManager::class.java)
    val intent = Intent(context, NotificationReceiver::class.java).setAction(ACTION_DELIVER)
    val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (first == null) {
      alarms.cancel(pending)
      store(context).edit().remove("due").apply()
      return
    }
    val due = JSONArray()
    plan.filter { it.atUnix <= first.atUnix + TOGETHER }.forEach {
      due.put(JSONObject().put("id", it.id).put("at", it.atUnix).put("title", it.title).put("body", it.body).put("screen", it.screen))
    }
    store(context).edit().putString("due", due.toString()).apply()
    val at = first.atUnix * 1000
    if (canBeExact(context)) {
      alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    } else {
      alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }
  }

  /** The alarm rang: shows what is due and books the next. */
  @Synchronized
  internal fun receive(context: Context, action: String?) {
    val now = System.currentTimeMillis() / 1000
    if (action != ACTION_DELIVER) return book(context, now)
    val due = JSONArray(store(context).getString("due", null) ?: "[]")
    var next = now
    for (index in 0 until due.length()) {
      val entry = due.getJSONObject(index)
      val at = entry.getLong("at")
      if (now - at > TOO_LATE) continue
      show(context, entry)
      // From what was shown, not from now: a late alarm must not skip what came due meanwhile.
      next = at + TOGETHER
    }
    book(context, next)
  }

  @SuppressLint("MissingPermission")
  private fun show(context: Context, entry: JSONObject) {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return
    val name = translate(Settings(context).languageCode, "notifications")
    manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
    val id = entry.getString("id").substringBefore('-').hashCode()
    val screen = entry.getString("screen")
    val open = Intent(context, MainActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      .putExtra(MainActivity.EXTRA_WIDGET, screen)
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(entry.getString("title"))
      .setContentText(entry.getString("body").ifEmpty { null })
      .setContentIntent(PendingIntent.getActivity(context, screen.hashCode(), open, flags))
      .setAutoCancel(true)
      .build()
    manager.notify(id, notification)
  }
}

/** The alarm, and what drops alarms or changes how they may be set: a restart, an update of the app, the exact alarm permission. */
class NotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) = Notifications.receive(context.applicationContext, intent.action)
}
