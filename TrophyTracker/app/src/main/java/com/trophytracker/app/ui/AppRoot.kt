package com.trophytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.trophytracker.app.data.SyncStatus
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.ui.game.GameScreen
import com.trophytracker.app.ui.games.GamesScreen
import com.trophytracker.app.ui.home.HomeScreen
import com.trophytracker.app.ui.login.LoginScreen
import com.trophytracker.app.ui.login.WebSignInScreen
import com.trophytracker.app.ui.settings.SettingsScreen
import com.trophytracker.app.ui.stats.StatsScreen

@Composable
fun AppRoot(vm: AppViewModel) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val signedIn by vm.signedIn.collectAsStateWithLifecycle()
    val reauth by vm.reauth.collectAsStateWithLifecycle()
    val login by vm.login.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    var webSignIn by rememberSaveable { mutableStateOf(false) }
    val snap = snapshot

    when {
        webSignIn -> WebSignInScreen(
            onCode = { webSignIn = false; vm.signInWithCode(it) },
            onError = { webSignIn = false; vm.loginError(it) },
            onCancel = { webSignIn = false },
        )
        reauth || (snap == null && !signedIn) -> LoginScreen(
            state = login,
            onSignInWithBrowser = { vm.clearLoginError(); webSignIn = true },
            onNpsso = vm::signInWithNpsso,
            onDemo = vm::startDemo,
            onCancel = if (reauth && snap != null) vm::cancelSignIn else null,
        )
        snap == null -> FirstSync(status, onRetry = { vm.refresh() }, onSignOut = vm::signOut)
        else -> MainNav(vm, snap)
    }
}

@Composable
private fun FirstSync(status: SyncStatus, onRetry: () -> Unit, onSignOut: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (status) {
            is SyncStatus.Failed -> {
                Text(status.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRetry) { Text("Try again") }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }
            else -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    (status as? SyncStatus.Running)?.message ?: "Loading your trophies…",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Home),
    GAMES("games", "Games", Icons.Outlined.SportsEsports),
    STATS("stats", "Stats", Icons.Outlined.Insights),
}

@Composable
private fun MainNav(vm: AppViewModel, snapshot: Snapshot) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == route }
    val earnings by vm.earnings.collectAsStateWithLifecycle()
    val definitions by vm.definitions.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val revealHidden by vm.revealHidden.collectAsStateWithLifecycle()
    val pinned by vm.pinnedGame.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.HOME.route) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    snapshot = snapshot,
                    earnings = earnings,
                    definitions = definitions,
                    status = status,
                    revealHidden = revealHidden,
                    onRefresh = { vm.refresh() },
                    onOpenGame = { nav.navigate("game/$it") },
                    onOpenSettings = { nav.navigate("settings") },
                    onSignIn = vm::requestSignIn,
                    onDismissError = vm::dismissError,
                    onNeedNames = vm::ensureNames,
                    contentPadding = padding,
                )
            }
            composable(Tab.GAMES.route) {
                GamesScreen(snapshot.titles, onOpenGame = { nav.navigate("game/$it") }, contentPadding = padding)
            }
            composable(Tab.STATS.route) {
                val report by vm.stats.collectAsStateWithLifecycle()
                val range by vm.range.collectAsStateWithLifecycle()
                StatsScreen(
                    report = report,
                    snapshot = snapshot,
                    earnings = earnings,
                    definitions = definitions,
                    range = range,
                    revealHidden = revealHidden,
                    onRange = vm::setRange,
                    onOpenGame = { nav.navigate("game/$it") },
                    onNeedNames = vm::ensureNames,
                    contentPadding = padding,
                )
            }
            composable("game/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                val game = snapshot.title(id)
                LaunchedEffect(id) {
                    vm.openGame(id)
                    vm.loadDefinitions(id)
                }
                if (game == null) {
                    Text("Game not found", Modifier.padding(32.dp))
                } else {
                    GameScreen(
                        game = game,
                        snapshot = snapshot,
                        progress = earnings[id],
                        defs = definitions[id],
                        revealHidden = revealHidden,
                        isPinned = pinned == id,
                        onBack = { nav.popBackStack() },
                        onTogglePin = { vm.setPinned(if (pinned == id) null else id) },
                        onRefresh = { vm.openGame(id) },
                    )
                }
            }
            composable("settings") {
                val theme by vm.theme.collectAsStateWithLifecycle()
                val backgroundSync by vm.backgroundSync.collectAsStateWithLifecycle()
                SettingsScreen(
                    snapshot = snapshot,
                    theme = theme,
                    revealHidden = revealHidden,
                    backgroundSync = backgroundSync,
                    pinnedGameName = pinned?.let { snapshot.title(it)?.name },
                    onBack = { nav.popBackStack() },
                    onTheme = vm::setTheme,
                    onRevealHidden = vm::setRevealHidden,
                    onBackgroundSync = vm::setBackgroundSync,
                    onUnpin = { vm.setPinned(null) },
                    onFullResync = { vm.fullResync(); nav.popBackStack() },
                    onSignIn = vm::requestSignIn,
                    onSignOut = vm::signOut,
                )
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
