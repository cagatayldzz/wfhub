package com.wfhub.cagatayldzz.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.ui.screens.ActivitiesScreen
import com.wfhub.cagatayldzz.ui.screens.ActivityScreen
import com.wfhub.cagatayldzz.ui.screens.CategoryScreen
import com.wfhub.cagatayldzz.ui.screens.ChecklistScreen
import com.wfhub.cagatayldzz.ui.screens.CodexScreen
import com.wfhub.cagatayldzz.ui.screens.CyclesScreen
import com.wfhub.cagatayldzz.ui.screens.EditHomeScreen
import com.wfhub.cagatayldzz.ui.screens.FeedbackScreen
import com.wfhub.cagatayldzz.ui.screens.HomeScreen
import com.wfhub.cagatayldzz.ui.screens.ItemScreen
import com.wfhub.cagatayldzz.ui.screens.MarketItemScreen
import com.wfhub.cagatayldzz.ui.screens.MarketScreen
import com.wfhub.cagatayldzz.ui.screens.SearchScreen
import com.wfhub.cagatayldzz.ui.screens.SettingsScreen
import com.wfhub.cagatayldzz.ui.screens.MasteryScreen
import com.wfhub.cagatayldzz.ui.screens.MasteryCategoryScreen
import com.wfhub.cagatayldzz.ui.screens.NotificationsScreen
import com.wfhub.cagatayldzz.notify.Notifications
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wfhub.cagatayldzz.ui.screens.OnboardingScreen
import com.wfhub.cagatayldzz.ui.screens.ThemeScreen
import com.wfhub.cagatayldzz.ui.screens.AppIconScreen
import com.wfhub.cagatayldzz.ui.screens.WidgetHelpScreen
import com.wfhub.cagatayldzz.ui.screens.WhatsNewScreen

private class Tab(val route: String, val titleKey: String, val icon: ImageVector)

private val tabs = listOf(
  Tab("home", "home", Icons.Outlined.Home),
  Tab("activities", "activities", Icons.Outlined.Bolt),
  Tab("market", "market", Icons.Outlined.ShoppingBag),
  Tab("codex", "codex", Icons.AutoMirrored.Outlined.MenuBook),
  Tab("settings", "settings", Icons.Outlined.Settings),
)

/** Screens of the app; arguments are part of the path. */
object Routes {
  fun activity(endpoint: String) = "activity/$endpoint"
  fun category(category: String) = "category/$category"
  fun item(category: String, slug: String) = "item/$category/$slug"
  fun marketItem(slug: String) = "market/$slug"
}

@Composable
fun WFHubApp(
  settings: Settings,
  previewOnboarding: Boolean = false,
  widgetScreen: String? = null,
  onWidgetScreenShown: () -> Unit = {},
) {
  var showPreview by rememberSaveable { mutableStateOf(previewOnboarding) }
  WFHubTheme(settings) {
    if (showPreview || !settings.onboarded) {
      OnboardingScreen(settings) { showPreview = false }
      return@WFHubTheme
    }
    // The pending notifications follow the app coming to the front, the platform, the data source and the language.
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Notifications.refresh(context) }
    LaunchedEffect(settings.platform, settings.worldStateProvider, settings.languageCode) { Notifications.refresh(context) }
    val nav = rememberNavController()
    val route by nav.currentBackStackEntryAsState()
    val current = route?.destination?.route
    // The tab the app opened on, kept: changing the preference only counts from the next launch.
    val startTab = rememberSaveable { settings.startTab }
    // A few seconds into a launch, still on that tab: the stars window when it is time.
    LaunchedEffect(Unit) {
      settings.rating.countLaunch()
      kotlinx.coroutines.delay(4000)
      if (nav.currentDestination?.route == startTab) settings.rating.askIfDue()
    }
    if (settings.rating.open) RatingDialog { rated -> settings.rating.close(rated) }
    // The welcome tour, asked for again in the settings; over the app, which stays where it was.
    var replayingTour by rememberSaveable { mutableStateOf(false) }
    Scaffold(
      bottomBar = {
        // The tab bar shows on the five main screens; detail screens bring their own back button.
        if (tabs.any { it.route == current }) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
            tabs.forEach { tab ->
              NavigationBarItem(
                selected = tab.route == current,
                onClick = { nav.openTab(tab.route) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(t(tab.titleKey), style = MaterialTheme.typography.labelMedium) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
              )
            }
          }
        }
      },
      containerColor = androidx.compose.ui.graphics.Color.Transparent,
      contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
      AppNavHost(nav, startTab, padding) { replayingTour = true }
      // After the graph above exists: opens what a tapped widget asked for.
      LaunchedEffect(widgetScreen) {
        val target = when (widgetScreen) {
          "cycles" -> "cycles"
          "checklist" -> "checklist"
          "baro" -> Routes.activity("voidTrader")
          else -> return@LaunchedEffect
        }
        nav.navigate(target) { launchSingleTop = true }
        onWidgetScreenShown()
      }
    }
    if (replayingTour) OnboardingScreen(settings, replay = true) { replayingTour = false }
  }
}

internal fun NavController.openTab(route: String) {
  navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
  }
}

@Composable
private fun AppNavHost(nav: NavHostController, startTab: String, padding: PaddingValues, onReplayTour: () -> Unit) {
  val text = NavType.StringType
  NavHost(nav, startDestination = startTab, modifier = Modifier.padding(padding)) {
    composable("whatsNew") { WhatsNewScreen(nav) }
    composable("home") { HomeScreen(nav) }
    composable("checklist") { ChecklistScreen(nav) }
    composable("activities") { ActivitiesScreen(nav) }
    composable("market") { MarketScreen(nav) }
    composable("market/{slug}", listOf(navArgument("slug") { type = text })) {
      MarketItemScreen(nav, it.arguments?.getString("slug").orEmpty())
    }
    composable("codex") { CodexScreen(nav) }
    composable("settings") { SettingsScreen(nav, onReplayTour) }
    composable("search") { SearchScreen(nav) }
    composable("cycles") { CyclesScreen(nav) }
    composable("feedback") { FeedbackScreen(nav) }
    composable("notifications") { NotificationsScreen(nav) }
    composable("themes") { ThemeScreen(nav) }
    composable("app-icon") { AppIconScreen(nav) }
    composable("widget-help") { WidgetHelpScreen(nav) }
    composable("editHome") { EditHomeScreen(nav) }
    composable("mastery") { MasteryScreen(nav) }
    composable("mastery/{category}", listOf(navArgument("category") { type = text })) {
      MasteryCategoryScreen(nav, it.arguments?.getString("category").orEmpty())
    }
    composable("activity/{endpoint}", listOf(navArgument("endpoint") { type = text })) {
      ActivityScreen(nav, it.arguments?.getString("endpoint").orEmpty())
    }
    composable("category/{category}", listOf(navArgument("category") { type = text })) {
      CategoryScreen(nav, it.arguments?.getString("category").orEmpty())
    }
    composable("item/{category}/{slug}", listOf(navArgument("category") { type = text }, navArgument("slug") { type = text })) {
      ItemScreen(nav, it.arguments?.getString("category").orEmpty(), it.arguments?.getString("slug").orEmpty())
    }
  }
}
