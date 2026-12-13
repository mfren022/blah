package com.trophytracker.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.ui.components.GradeIcon
import com.trophytracker.app.data.DemoData
import com.trophytracker.app.data.SyncStatus
import com.trophytracker.app.data.ThemeMode
import com.trophytracker.app.stats.StatsEngine
import com.trophytracker.app.stats.StatsRange
import com.trophytracker.app.ui.game.GameScreen
import com.trophytracker.app.ui.games.GamesScreen
import com.trophytracker.app.ui.home.HomeScreen
import com.trophytracker.app.ui.login.LoginScreen
import com.trophytracker.app.ui.settings.SettingsScreen
import com.trophytracker.app.ui.stats.StatsScreen
import com.trophytracker.app.ui.theme.TrophyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId

/**
 * Renders each screen with the demo account. Run `./gradlew :app:recordRoborazziDebug` to write the
 * images to app/screenshots; a plain test run just checks every screen composes without crashing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h2400dp-xhdpi", application = Application::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_796_536_800_000L // 2026-12-06
    private val bundle = DemoData.generate(now)
    private val snap = bundle.snapshot
    private val defs = bundle.definitions.associateBy { it.titleId }

    private fun shot(
        name: String,
        mode: ThemeMode = ThemeMode.DARK,
        scrollTo: String? = null,
        click: String? = null,
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            TrophyTheme(mode) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
        }
        compose.waitForIdle()
        if (scrollTo != null) compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(scrollTo))
        if (click != null) compose.onNode(hasText(click) or hasContentDescription(click)).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Composable
    private fun Home() = HomeScreen(
        snapshot = snap, earnings = bundle.earnings, definitions = defs, status = SyncStatus.Idle, revealHidden = false,
        onRefresh = {}, onOpenGame = {}, onOpenSettings = {}, onSignIn = {}, onDismissError = {}, onNeedNames = {}, now = now,
    )

    @Test fun home_dark() = shot("home_dark") { Home() }

    @Test fun home_light() = shot("home_light", ThemeMode.LIGHT) { Home() }

    @Test fun game_dark() {
        val game = snap.titles.first { it.id == snap.nowPlaying!!.gameId }
        shot("game_dark") {
            GameScreen(
                game = game, snapshot = snap, progress = bundle.earnings[game.id], defs = defs[game.id],
                revealHidden = false, isPinned = false, onBack = {}, onTogglePin = {}, onRefresh = {}, now = now,
            )
        }
    }

    @Test fun games_dark() = shot("games_dark") { GamesScreen(snap.titles, onOpenGame = {}) }

    @Test fun games_filters_dark() = shot("games_filters_dark", click = "Filters") { GamesScreen(snap.titles, onOpenGame = {}) }

    private fun stats(
        range: StatsRange,
        name: String,
        mode: ThemeMode = ThemeMode.DARK,
        scrollTo: String? = null,
        click: String? = null,
    ) {
        val report = StatsEngine.compute(snap.summary, snap.titles, bundle.earnings, snap.played, range, now, ZoneId.of("UTC"))
        shot(name, mode, scrollTo, click) {
            StatsScreen(
                report = report, snapshot = snap, earnings = bundle.earnings, definitions = defs, range = range,
                revealHidden = false, onRange = {}, onOpenGame = {}, onNeedNames = {},
            )
        }
    }

    @Test fun stats_dark() = stats(StatsRange.MONTHS_12, "stats_dark")

    @Test fun stats_rarest_dark() = stats(StatsRange.MONTHS_12, "stats_rarest_dark", click = "Rarest")

    @Test fun stats_activity_dark() = stats(StatsRange.MONTHS_12, "stats_activity_dark", scrollTo = "Activity")

    @Test fun stats_activity_30days_light() =
        stats(StatsRange.DAYS_30, "stats_activity_30days_light", ThemeMode.LIGHT, scrollTo = "Activity")

    @Test fun stats_activity_alltime_dark() = stats(StatsRange.ALL, "stats_activity_alltime_dark", scrollTo = "Activity")

    /** Every grade icon, earned then unearned, on the dark and light card colours. */
    @Test fun grade_icons() {
        compose.setContent {
            Column(Modifier.testTag("icons")) {
                listOf(ThemeMode.DARK, ThemeMode.LIGHT).forEach { mode ->
                    TrophyTheme(mode) {
                        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(true, false).forEach { earned ->
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Grade.entries.reversed().forEach { GradeIcon(it, size = 56.dp, earned = earned) }
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("icons").captureRoboImage("screenshots/grade_icons.png")
    }

    @Test fun login_dark() = shot("login_dark") {
        LoginScreen(state = LoginState.Idle, onSignInWithBrowser = {}, onNpsso = {}, onDemo = {}, onCancel = null)
    }

    @Test fun settings_dark() = shot("settings_dark") {
        SettingsScreen(
            snapshot = snap, theme = ThemeMode.SYSTEM, revealHidden = false, backgroundSync = true, pinnedGameName = null,
            onBack = {}, onTheme = {}, onRevealHidden = {}, onBackgroundSync = {}, onUnpin = {}, onFullResync = {},
            onSignIn = {}, onSignOut = {},
        )
    }
}
