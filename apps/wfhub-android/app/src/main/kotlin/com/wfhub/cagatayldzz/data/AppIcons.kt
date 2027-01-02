package com.wfhub.cagatayldzz.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.wfhub.cagatayldzz.R

/**
 * One launcher icon: its `activity-alias` in the manifest (`.Launcher` and [id]) and its two layers. The pictures are made by
 * `scripts/app/app-icons.py`.
 */
internal class AppIcon(val id: String, val nameKey: String, val foreground: Int, val background: Int)

/**
 * The icons the app can wear on the home screen. Only the aliases are switched on and off: `MainActivity` itself stays enabled, so
 * the widgets keep opening it.
 */
internal object AppIcons {
  val all = listOf(
    AppIcon("Default", "themeDefault", R.drawable.ic_launcher_foreground, R.color.ic_launcher_background),
    AppIcon("Tau", "themeTau", R.drawable.ic_launcher_foreground_tau, R.color.ic_launcher_background_tau),
    AppIcon("Corpus", "themeCorpus", R.drawable.ic_launcher_foreground_corpus, R.color.ic_launcher_background_corpus),
    AppIcon("Infested", "themeInfested", R.drawable.ic_launcher_foreground_infested, R.color.ic_launcher_background_infested),
    AppIcon("Void", "themeVoid", R.drawable.ic_launcher_foreground_void, R.color.ic_launcher_background_void),
    AppIcon("Stalker", "themeStalker", R.drawable.ic_launcher_foreground_stalker, R.color.ic_launcher_background_stalker),
  )

  private const val CHOICE = "choice"

  private fun prefs(context: Context) = context.getSharedPreferences("wfhub_app_icon", Context.MODE_PRIVATE)

  private fun component(context: Context, icon: AppIcon) = ComponentName(context.packageName, "com.wfhub.cagatayldzz.Launcher${icon.id}")

  private fun isEnabled(context: Context, icon: AppIcon): Boolean =
    when (context.packageManager.getComponentEnabledSetting(component(context, icon))) {
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
      // As the manifest says: only the usual one.
      PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon.id == "Default"
      else -> false
    }

  /** The picked icon, also while [apply] has not run yet. */
  fun selected(context: Context): String =
    prefs(context).getString(CHOICE, null) ?: all.firstOrNull { isEnabled(context, it) }?.id ?: "Default"

  fun choose(context: Context, id: String) = prefs(context).edit().putString(CHOICE, id).apply()

  /**
   * Switches to the picked icon. Called when the player leaves the app: Android may close the task that was started from the icon
   * which is switched off, so this must not happen while the app is in front.
   */
  fun apply(context: Context) {
    val id = prefs(context).getString(CHOICE, null) ?: return
    val target = all.firstOrNull { it.id == id } ?: return
    fun set(icon: AppIcon, state: Int) =
      context.packageManager.setComponentEnabledSetting(component(context, icon), state, PackageManager.DONT_KILL_APP)
    // The new one first, so there is no moment without an icon in the launcher.
    if (!isEnabled(context, target)) set(target, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    all.filter { it !== target && isEnabled(context, it) }.forEach { set(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED) }
    prefs(context).edit().remove(CHOICE).apply()
  }
}
