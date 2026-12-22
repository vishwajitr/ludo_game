package com.example.ludo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ludo.Music
import com.example.ludo.SoundFx
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ludo.AdBanner
import com.example.ludo.BuildConfig
import com.example.ludo.Ads
import com.example.ludo.AppViewModel
import com.example.ludo.Screen

@Composable
fun LudoApp(vm: AppViewModel, ads: Ads) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val screen by vm.screen.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val game by vm.game.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val snakesHistory by vm.snakesHistory.collectAsStateWithLifecycle()
    val snakes by vm.snakes.collectAsStateWithLifecycle()
    val adPrivacy by ads.privacyOptionsRequired.collectAsStateWithLifecycle()

    val ctx = LocalContext.current
    val fx = remember { SoundFx(ctx) }.also { it.enabled = settings.sound }
    val music = remember { Music(ctx) }
    LaunchedEffect(settings.musicVolume) { music.volume = settings.musicVolume }
    DisposableEffect(Unit) { onDispose { fx.release(); music.release() } }
    val started by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(settings.music, settings.track, started.isAtLeast(Lifecycle.State.STARTED)) {
        if (settings.music && started.isAtLeast(Lifecycle.State.STARTED)) music.start(settings.track) else music.pause()
    }

    // status/navigation bar icons must contrast with the theme's background
    val view = LocalView.current
    val lightBars = !Ludo.colors.isDark
    SideEffect {
        (view.context as? android.app.Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).run { isAppearanceLightStatusBars = lightBars; isAppearanceLightNavigationBars = lightBars }
        }
    }

    LudoTheme {
        Surface(Modifier.fillMaxSize().ludoBackground(), color = androidx.compose.ui.graphics.Color.Transparent, contentColor = Ludo.colors.text) {
          Column(Modifier.fillMaxSize().safeDrawingPadding()) {
           Box(Modifier.weight(1f)) {
            if (screen != Screen.Home && screen != Screen.Game) BackHandler { vm.go(if (screen == Screen.SnakesLeaderboard) Screen.Snakes else Screen.Home) }
            when (val s = screen) {
                Screen.Home -> HomeScreen(saved != null, { ads.showInterstitial(vm::continueGame) }, vm::openSetup, { vm.updateSetup { it.copy(count = 6) }; vm.openSetup() }, { vm.go(Screen.Snakes) }, { vm.go(Screen.HowTo) }, { ads.showInterstitial { vm.go(Screen.Leaderboard) } }, { vm.go(Screen.Settings) })
                Screen.Setup -> SetupScreen(setup, { c -> vm.updateSetup { c } }, vm::startGame) { vm.go(Screen.Home) }
                Screen.Settings -> SettingsScreen(settings, vm::updateSettings, if (adPrivacy) ads::showPrivacyOptions else null) { vm.go(Screen.Home) }
                Screen.Leaderboard -> LeaderboardScreen(history, vm::clearHistory, onOther = { vm.go(Screen.SnakesLeaderboard) }) { vm.go(Screen.Home) }
                Screen.HowTo -> HowToPlayScreen { vm.go(Screen.Home) }
                Screen.Snakes -> SnakesScreen(snakes, vm::updateSnakes, fx, settings.haptics, vm::addSnakesRecord, { vm.go(Screen.SnakesLeaderboard) }) { vm.go(Screen.Home) }
                Screen.SnakesLeaderboard -> LeaderboardScreen(snakesHistory, vm::clearSnakesHistory, "Snakes & Ladders", botLevels = false, onOther = { vm.go(Screen.Leaderboard) }) { vm.go(Screen.Snakes) }
                Screen.Game -> game?.let { GameScreen(it, settings.haptics, vm::quit, vm::restart, { ads.showInterstitial(vm::finish) }, fx = fx, colorblind = settings.colorblind,
                        sound = settings.sound, music = settings.music,
                        onSoundChange = { v -> vm.updateSettings { it.copy(sound = v) } },
                        onMusicChange = { v -> vm.updateSettings { it.copy(music = v) } }) }
                    ?: LaunchedEffect(Unit) { vm.go(Screen.Home) }
                is Screen.Results -> ResultsScreen(s.ranking, vm::restart, { vm.quit(); ads.showInterstitial { vm.go(Screen.Leaderboard) } }) { vm.quit() }
            }
           }
           // banners below the content, never over the board; gap on the game screen keeps it away from the tappable cards
           when (screen) {
               Screen.Home, Screen.Setup, Screen.Leaderboard -> AdBanner(ads)
               Screen.Game -> AdBanner(ads, Modifier.padding(top = 8.dp))
               Screen.SnakesLeaderboard -> AdBanner(ads, unitId = BuildConfig.ADMOB_SNAKES_BANNER_ID)
               Screen.Snakes -> AdBanner(ads, Modifier.padding(top = 8.dp), BuildConfig.ADMOB_SNAKES_BANNER_ID)
               else -> {}
           }
          }
        }
    }
}
