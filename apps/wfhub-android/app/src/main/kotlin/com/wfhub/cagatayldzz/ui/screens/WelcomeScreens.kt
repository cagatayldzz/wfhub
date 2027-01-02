package com.wfhub.cagatayldzz.ui.screens

import android.app.Activity
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.R
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.data.WorldState
import kotlinx.coroutines.launch
import com.wfhub.cagatayldzz.ui.*
import uniffi.wfhub_core.Choice
import uniffi.wfhub_core.languages
import uniffi.wfhub_core.platforms

private val WelcomeGold: Color @Composable get() = MaterialTheme.colorScheme.primary
private val WelcomeSurface: Color @Composable get() = MaterialTheme.colorScheme.surfaceVariant

@Composable
fun OnboardingScreen(settings: Settings, replay: Boolean = false, onComplete: () -> Unit) {
  // Watching the tour again has no profile page and changes nothing.
  val pages = if (replay) 2 else 3
  val pager = rememberPagerState(pageCount = { pages })
  val scope = rememberCoroutineScope()
  val focus = LocalFocusManager.current
  var name by rememberSaveable { mutableStateOf(settings.tennoName.takeUnless { it == "Tenno" }.orEmpty()) }
  var platform by rememberSaveable { mutableStateOf(settings.platform) }
  var provider by rememberSaveable { mutableStateOf(settings.worldStateProvider) }
  BackHandler(replay || pager.currentPage > 0) {
    focus.clearFocus()
    if (pager.currentPage == 0) return@BackHandler onComplete()
    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
  }

  // Always the default look, whatever theme was saved (as iOS).
  val standard = colorThemes.first()
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val accent = if (dark) standard.dark else standard.light
  MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent, onPrimary = if (dark) Color.Black else Color.White), typography = MaterialTheme.typography) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
      Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        HorizontalPager(pager, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f)) { page ->
          BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
              Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              when (page) {
                0 -> {
                  Image(
                    painterResource(R.drawable.wfhub_logo), contentDescription = null,
                    modifier = Modifier.size(120.dp).clip(RoundedCornerShape(27.dp)),
                  )
                  Spacer(Modifier.height(28.dp))
                  WelcomeTitle(t("onboardingWelcome"))
                  Spacer(Modifier.height(32.dp))
                  val choices = languages()
                  val languageLabel = t("onboardingLanguage")
                  WelcomeChoice(settings.languageCode, choices, settings::updateLanguage) { open ->
                    Row(
                      Modifier.clip(RoundedCornerShape(12.dp)).background(WelcomeSurface)
                        .semantics { contentDescription = languageLabel }
                        .clickable(onClick = open).heightIn(min = 44.dp).padding(horizontal = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(Icons.Outlined.Language, null, Modifier.size(18.dp), tint = WelcomeGold)
                      Text(choices.firstOrNull { it.code == settings.languageCode }?.title ?: "English", fontWeight = FontWeight.SemiBold)
                      Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = WelcomeGold)
                    }
                  }
                }
                1 -> {
                  WelcomeTitle(t("onboardingFeaturesTitle"))
                  Spacer(Modifier.height(28.dp))
                  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val features = listOf(
                      Icons.Outlined.Schedule to "onboardingCycles",
                      Icons.Outlined.Bolt to "onboardingActivities",
                      Icons.Outlined.ShoppingBag to "onboardingMarket",
                      Icons.AutoMirrored.Outlined.MenuBook to "onboardingCodex",
                    )
                    for ((icon, key) in features) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(WelcomeGold.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                          Icon(icon, null, tint = WelcomeGold)
                        }
                        Text(t(key), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                      }
                    }
                  }
                }
                2 -> {
                  WelcomeTitle(t("onboardingProfileTitle"))
                  Spacer(Modifier.height(20.dp))
                  Column(Modifier.clip(RoundedCornerShape(14.dp)).background(WelcomeSurface).padding(12.dp)) {
                    TextField(
                      value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(),
                      placeholder = { Text("Tenno") }, singleLine = true,
                      leadingIcon = { Icon(Icons.Outlined.AccountCircle, null, tint = WelcomeGold) },
                      colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                      ),
                    )
                    HorizontalDivider(Modifier.padding(start = 48.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    val choices = platforms()
                    WelcomeChoice(platform, choices, { platform = it }) { open ->
                      Row(
                        Modifier.fillMaxWidth().clickable(onClick = open).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        Icon(Icons.Outlined.SportsEsports, null, tint = WelcomeGold)
                        Text(t("platform"), modifier = Modifier.weight(1f))
                        Text(choices.firstOrNull { it.code == platform }?.title ?: "PC")
                        Icon(Icons.Outlined.ExpandMore, null)
                      }
                    }
                  }
                  Spacer(Modifier.height(20.dp))
                  Text(t("dataSource"), fontWeight = FontWeight.SemiBold)
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (option in WorldState.providers) {
                      FilterChip(selected = provider == option, onClick = { provider = option }, label = { Text(WorldState.name(option)) })
                    }
                  }
                  Text(
                    t("dataSourceHint"), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                  )
                }
              }
            }
          }
        }
        Row(Modifier.padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          repeat(pages) { step ->
            val selected = step == pager.currentPage
            Box(
              Modifier.size(width = if (selected) 22.dp else 8.dp, height = 8.dp)
                .background(if (selected) WelcomeGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), CircleShape),
            )
          }
        }
        Button(
          onClick = {
            focus.clearFocus()
            if (pager.currentPage == pages - 1) {
              if (!replay) {
                settings.finishOnboarding(name, platform)
                settings.updateWorldStateProvider(provider)
              }
              onComplete()
            } else {
              scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
          },
          modifier = Modifier.padding(horizontal = 32.dp).widthIn(max = 280.dp).fillMaxWidth().heightIn(min = 52.dp),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Text(t(if (pager.currentPage != pages - 1) "onboardingNext" else if (replay) "onboardingDone" else "onboardingStart"), fontWeight = FontWeight.SemiBold) }
      }
    }
  }
}

@Composable
private fun WelcomeTitle(title: String) {
  Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
private fun WelcomeChoice(selected: String, choices: List<Choice>, onPick: (String) -> Unit, trigger: @Composable (() -> Unit) -> Unit) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    trigger { expanded = true }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      for (choice in choices) {
        DropdownMenuItem(
          text = { Text(choice.title) },
          trailingIcon = if (choice.code == selected) { { Icon(Icons.Outlined.Check, null, tint = WelcomeGold) } } else null,
          onClick = { onPick(choice.code); expanded = false },
        )
      }
    }
  }
}

/** The icon of each theme in the picker (iOS uses SF Symbols). */
private fun themeIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector = when (id) {
  "tau" -> Icons.Filled.Casino
  "winter" -> Icons.Filled.AcUnit
  "newYear" -> Icons.Filled.CardGiftcard
  "grineer" -> Icons.Filled.LocalFireDepartment
  "corpus" -> Icons.Filled.Memory
  "infested" -> Icons.Filled.BugReport
  "orokin" -> Icons.Filled.AutoAwesome
  "sentient" -> Icons.Filled.Visibility
  "void" -> Icons.Filled.NightsStay
  "duviri" -> Icons.Filled.Air
  "hex" -> Icons.Filled.Headphones
  "cetus" -> Icons.Filled.WbTwilight
  "stalker" -> Icons.Filled.CenterFocusStrong
  "narmer" -> Icons.Filled.WorkspacePremium
  "murmur" -> Icons.Filled.Landscape
  "scaldra" -> Icons.Filled.Shield
  "techrot" -> Icons.Filled.Tv
  "anarchs" -> Icons.Filled.Flag
  "halloween" -> Icons.Filled.TheaterComedy
  "valentine" -> Icons.Filled.Favorite
  "ramadan" -> Icons.Filled.Bedtime
  else -> Icons.Filled.Brush
}

@Composable
fun ThemeScreen(nav: NavController) {
  val settings = LocalSettings.current
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  DetailScreen(nav, "") {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      Text(t("theme"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      for ((group, themes) in colorThemes.groupBy { it.group }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (group.isNotEmpty()) Text(
            t(group).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
          )
          Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            themes.forEachIndexed { index, theme ->
              if (index > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant)
              Row(
                Modifier.fillMaxWidth().clickable { settings.updateColorTheme(theme.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(theme.face), contentAlignment = Alignment.Center) {
                  Icon(themeIcon(theme.id), null, Modifier.size(22.dp), tint = theme.onFace)
                }
                Text(t(theme.title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (settings.colorTheme == theme.id) Icon(Icons.Outlined.Check, null, tint = if (dark) theme.dark else theme.light)
              }
            }
          }
        }
      }
    }
  }
}
