package com.wfhub.cagatayldzz.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.wfhub.cagatayldzz.MainActivity
import com.wfhub.cagatayldzz.R
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.ui.colorThemes
import uniffi.wfhub_core.countdown
import uniffi.wfhub_core.cycleRoutes
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.objectiveList
import uniffi.wfhub_core.parseCycle
import uniffi.wfhub_core.translate
import uniffi.wfhub_core.translateData
import uniffi.wfhub_core.widgetTrader

/** The last answers of the game state the widgets drew, kept so a redraw needs no network and a failed refresh keeps what is there. */
internal class WidgetCache(context: Context) {
  private val prefs = context.getSharedPreferences("wfhub_widgets", Context.MODE_PRIVATE)

  fun read(platform: String, endpoint: String): String? = prefs.getString("$platform.$endpoint", null)
  fun write(platform: String, endpoint: String, body: String) = prefs.edit().putString("$platform.$endpoint", body).apply()
}

/** The first four cycles of the Cycles screen: Cetus, Orb Vallis, Cambion Drift and the Zariman. */
internal fun widgetCycles() = cycleRoutes().take(4)

/** What one widget needs to draw itself. */
internal class Draw(val context: Context) {
  val settings = Settings(context)
  val cache = WidgetCache(context)
  val language = settings.languageCode
  val now = System.currentTimeMillis() / 1000

  /** The accent of the chosen theme, for the light or dark look of the home screen. */
  val accent: Int = (colorThemes.firstOrNull { it.id == settings.colorTheme } ?: colorThemes.first()).let { theme ->
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    (if (night) theme.dark else theme.light).toArgb()
  }

  fun text(key: String): String = translate(language, key)
  fun data(text: String): String = translateData(language, text)
  fun body(endpoint: String): String? = cache.read(settings.platform, endpoint)
  fun views(layout: Int) = RemoteViews(context.packageName, layout)

  /** A tap opens the app on [screen]. */
  fun open(views: RemoteViews, screen: String) {
    val intent = Intent(context, MainActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      .putExtra(MainActivity.EXTRA_WIDGET, screen)
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, screen.hashCode(), intent, flags))
  }

  /**
   * The time left until [end]: within a day a clock that ticks by itself ([clock]), before that days and hours ([text]). Both are hidden
   * and [text] shows a dash when [end] is not known or over.
   */
  fun remaining(views: RemoteViews, clock: Int, text: Int, end: Long?) {
    val left = end?.let { it - now } ?: 0
    val ticking = left in 1 until 86_400
    views.setViewVisibility(clock, if (ticking) View.VISIBLE else View.GONE)
    views.setViewVisibility(text, if (ticking) View.GONE else View.VISIBLE)
    if (ticking) {
      views.setChronometerCountDown(clock, true)
      views.setChronometer(clock, SystemClock.elapsedRealtime() + left * 1000, null, true)
    } else {
      // "6d 4h 12m" without the minutes, which would stand still between two refreshes.
      val days = if (left > 0) countdown(java.time.Instant.ofEpochSecond(end!!).toString(), now)?.substringBeforeLast(' ') else null
      views.setTextViewText(text, days ?: "–")
    }
  }
}

/** The common part of the three widgets: each one draws from [Draw], and fresh game state is asked for by [WidgetRefreshService]. */
abstract class WFWidget : AppWidgetProvider() {
  internal abstract fun render(draw: Draw, options: Bundle): RemoteViews

  override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
    draw(Draw(context), manager, ids)
    WidgetRefreshService.now(context)
  }

  override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
    draw(Draw(context), manager, intArrayOf(id))
  }

  private fun draw(draw: Draw, manager: AppWidgetManager, ids: IntArray) {
    ids.forEach { manager.updateAppWidget(it, render(draw, manager.getAppWidgetOptions(it))) }
  }

  companion object {
    private val all get() = listOf(CyclesWidget(), BaroWidget(), ChecklistWidget())

    private fun ids(context: Context, manager: AppWidgetManager, widget: WFWidget): IntArray =
      manager.getAppWidgetIds(ComponentName(context, widget.javaClass))

    /** The kinds of widget that are on the home screen. */
    internal fun placed(context: Context): List<WFWidget> {
      val manager = AppWidgetManager.getInstance(context) ?: return emptyList()
      return all.filter { ids(context, manager, it).isNotEmpty() }
    }

    internal fun redraw(context: Context) {
      val manager = AppWidgetManager.getInstance(context) ?: return
      val draw = Draw(context)
      all.forEach { it.draw(draw, manager, ids(context, manager, it)) }
    }

    /** The player leaves the app: the theme, the language, the platform or the checklist may have changed. */
    fun appLeft(context: Context) {
      if (placed(context).isEmpty()) return
      redraw(context)
      WidgetRefreshService.now(context)
    }
  }
}

/** From this width, in dp, the four cycles and the open objectives fit. */
private const val WIDE = 230

private fun isWide(options: Bundle) = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= WIDE

class CyclesWidget : WFWidget() {
  private class Row(val layout: Int, val title: Int, val state: Int, val clock: Int, val text: Int)

  override fun render(draw: Draw, options: Bundle): RemoteViews {
    val wide = isWide(options)
    val views = draw.views(R.layout.widget_cycles)
    draw.open(views, "cycles")
    views.setViewVisibility(R.id.widget_single, if (wide) View.GONE else View.VISIBLE)
    views.setViewVisibility(R.id.widget_rows, if (wide) View.VISIBLE else View.GONE)
    val rows = listOf(
      Row(R.id.widget_row1, R.id.widget_title1, R.id.widget_state1, R.id.widget_clock1, R.id.widget_text1),
      Row(R.id.widget_row2, R.id.widget_title2, R.id.widget_state2, R.id.widget_clock2, R.id.widget_text2),
      Row(R.id.widget_row3, R.id.widget_title3, R.id.widget_state3, R.id.widget_clock3, R.id.widget_text3),
      Row(R.id.widget_row4, R.id.widget_title4, R.id.widget_state4, R.id.widget_clock4, R.id.widget_text4),
    )
    widgetCycles().forEachIndexed { index, route ->
      val cycle = draw.body(route.endpoint)?.let { runCatching { parseCycle(it) }.getOrNull() }
      val end = cycle?.expiry?.let { expiryUnix(it) }?.takeIf { it > draw.now }
      val state = if (end == null) null else draw.data(cycle.state)
      val row = rows[index]
      views.setTextViewText(row.title, draw.data(route.title))
      views.setTextViewText(row.state, state ?: "")
      views.setTextColor(row.state, draw.accent)
      draw.remaining(views, row.clock, row.text, end)
      if (index == 0) {
        views.setTextViewText(R.id.widget_single_title, draw.data(route.title))
        views.setTextColor(R.id.widget_single_title, draw.accent)
        views.setTextViewText(R.id.widget_single_state, state ?: draw.text("widgetOpenToUpdate"))
        views.setTextViewTextSize(R.id.widget_single_state, android.util.TypedValue.COMPLEX_UNIT_SP, if (state == null) 14f else 28f)
        draw.remaining(views, R.id.widget_single_clock, R.id.widget_single_text, end)
      }
    }
    return views
  }
}

class BaroWidget : WFWidget() {
  override fun render(draw: Draw, options: Bundle): RemoteViews {
    val views = draw.views(R.layout.widget_baro)
    draw.open(views, "baro")
    views.setTextColor(R.id.widget_title1, draw.accent)
    val trader = draw.body("voidTrader")?.let { runCatching { widgetTrader(it, draw.now) }.getOrNull() }
    val until = trader?.untilUnix
    val label = when {
      until == null -> "widgetOpenToUpdate"
      trader.here -> "widgetBaroLeaves"
      else -> "widgetBaroArrives"
    }
    views.setTextViewText(R.id.widget_state1, draw.text(label))
    draw.remaining(views, R.id.widget_clock1, R.id.widget_text1, until)
    views.setTextViewText(R.id.widget_place, if (until == null) "" else trader.location.orEmpty())
    return views
  }
}

class ChecklistWidget : WFWidget() {
  override fun render(draw: Draw, options: Bundle): RemoteViews {
    val views = draw.views(R.layout.widget_checklist)
    draw.open(views, "checklist")
    val list = objectiveList(draw.settings.objectives, draw.language, draw.now)
    views.setTextViewText(R.id.widget_title1, draw.text("dailyChecklist"))
    views.setTextViewText(R.id.widget_state1, "${list.done}/${list.total}")
    views.setTextColor(R.id.widget_state1, draw.accent)
    views.setProgressBar(R.id.widget_progress, maxOf(list.total.toInt(), 1), list.done.toInt(), false)
    views.setViewVisibility(R.id.widget_rows, if (isWide(options)) View.VISIBLE else View.GONE)
    val open = list.items.filter { !it.hidden && !it.done }
    val lines = listOf(R.id.widget_text1, R.id.widget_text2, R.id.widget_text3, R.id.widget_text4)
    lines.forEachIndexed { index, line ->
      val item = open.getOrNull(index)
      views.setViewVisibility(line, if (item == null) View.GONE else View.VISIBLE)
      views.setTextViewText(line, item?.let { "○  ${it.title}" }.orEmpty())
    }
    val more = when {
      open.isEmpty() -> "✓  ${draw.text("widgetAllDone")}"
      open.size > lines.size -> "+${open.size - lines.size}"
      else -> null
    }
    views.setViewVisibility(R.id.widget_text_more, if (more == null) View.GONE else View.VISIBLE)
    views.setTextViewText(R.id.widget_text_more, more.orEmpty())
    return views
  }
}
