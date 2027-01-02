package com.wfhub.cagatayldzz.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.wfhub.cagatayldzz.data.WorldState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import uniffi.wfhub_core.expiryUnix
import uniffi.wfhub_core.objectiveList
import uniffi.wfhub_core.parseCycle
import uniffi.wfhub_core.widgetRefreshUnix
import uniffi.wfhub_core.widgetTrader

/**
 * Gets the game state the placed widgets show, draws them and books the next run just after the first countdown or reset ends (the core
 * says when). Runs as a job, so it waits for a network and is not cut off like a broadcast. After a restart of the phone the widgets'
 * own update period books it again.
 */
class WidgetRefreshService : JobService() {
  private var work: Job? = null

  override fun onStartJob(params: JobParameters): Boolean {
    work = CoroutineScope(Dispatchers.Default).launch {
      val ends = refresh(applicationContext)
      if (ends != null) later(applicationContext, widgetRefreshUnix(ends, System.currentTimeMillis() / 1000))
      jobFinished(params, false)
    }
    return true
  }

  override fun onStopJob(params: JobParameters): Boolean {
    work?.cancel()
    return true
  }

  /** The moments at which what is drawn stops being true; `null` when no widget is placed. */
  private suspend fun refresh(context: Context): List<Long>? {
    val placed = WFWidget.placed(context)
    if (placed.isEmpty()) return null
    val draw = Draw(context)
    val cycles = if (placed.any { it is CyclesWidget }) widgetCycles().map { it.endpoint } else emptyList()
    val trader = if (placed.any { it is BaroWidget }) listOf("voidTrader") else emptyList()
    val platform = draw.settings.platform
    coroutineScope {
      (cycles + trader).map { endpoint ->
        async { WorldState.getOrNull(platform, endpoint)?.let { draw.cache.write(platform, endpoint, it.body) } }
      }.awaitAll()
    }
    WFWidget.redraw(context)
    val now = System.currentTimeMillis() / 1000
    val cycleEnds = cycles.mapNotNull { draw.body(it) }.mapNotNull { runCatching { parseCycle(it).expiry }.getOrNull()?.let(::expiryUnix) }
    val traderEnds = trader.mapNotNull { draw.body(it) }.mapNotNull { runCatching { widgetTrader(it, now).untilUnix }.getOrNull() }
    val resets =
      if (placed.any { it is ChecklistWidget }) {
        objectiveList(draw.settings.objectives, draw.language, now).items.mapNotNull { expiryUnix(it.resetsAt) }
      } else {
        emptyList()
      }
    return cycleEnds + traderEnds + resets
  }

  companion object {
    private const val NOW = 71_001
    private const val LATER = 71_002

    private fun job(context: Context, id: Int) = JobInfo.Builder(id, ComponentName(context, WidgetRefreshService::class.java))

    fun now(context: Context) {
      // No network condition: without one the widgets are still redrawn from what is kept.
      context.getSystemService(JobScheduler::class.java).schedule(job(context, NOW).setOverrideDeadline(0).build())
    }

    private fun later(context: Context, atUnix: Long) {
      val wait = (atUnix * 1000 - System.currentTimeMillis()).coerceAtLeast(0)
      // A little slack for the system to batch it, but not for long: an ended countdown is on screen until then.
      context.getSystemService(JobScheduler::class.java)
        .schedule(job(context, LATER).setMinimumLatency(wait).setOverrideDeadline(wait + 10 * 60_000).build())
    }
  }
}
