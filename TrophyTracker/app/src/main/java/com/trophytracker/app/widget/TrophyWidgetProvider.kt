package com.trophytracker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.trophytracker.app.MainActivity
import com.trophytracker.app.R
import com.trophytracker.app.container
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.work.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Home-screen widget: level, trophy counts and the current game's completion. */
class TrophyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val repo = context.container.repository
                repo.loadCache()
                render(context, manager, ids, repo.snapshot.value)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("trophy-sync-now", ExistingWorkPolicy.KEEP, request)
        }
    }

    companion object {
        private const val ACTION_REFRESH = "com.trophytracker.app.widget.REFRESH"

        fun updateAll(context: Context, snapshot: Snapshot?) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TrophyWidgetProvider::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids, snapshot)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray, snapshot: Snapshot?) {
            val views = RemoteViews(context.packageName, R.layout.widget_trophy)
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val refresh = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, TrophyWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setOnClickPendingIntent(R.id.widget_refresh, refresh)

            if (snapshot != null) {
                val nf = NumberFormat.getIntegerInstance()
                val s = snapshot.summary
                views.setTextViewText(R.id.widget_level, "Level ${nf.format(s.level)}")
                views.setProgressBar(R.id.widget_level_bar, 100, s.progress, false)
                views.setTextViewText(R.id.widget_level_pct, "${s.progress}%")
                views.setTextViewText(R.id.widget_platinum, nf.format(s.earned.platinum))
                views.setTextViewText(R.id.widget_gold, nf.format(s.earned.gold))
                views.setTextViewText(R.id.widget_silver, nf.format(s.earned.silver))
                views.setTextViewText(R.id.widget_bronze, nf.format(s.earned.bronze))

                val np = snapshot.nowPlaying
                val game = np?.let { snapshot.title(it.gameId) }
                if (game != null) {
                    val label = when (np.source) {
                        NowPlayingSource.PLAYING_NOW -> "Playing now"
                        NowPlayingSource.PINNED -> "Pinned game"
                        NowPlayingSource.LAST_PLAYED -> "Last played"
                        NowPlayingSource.LATEST_TROPHY -> "Latest trophy activity"
                    }
                    val updated = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                        .format(Instant.ofEpochMilli(snapshot.syncedAt).atZone(ZoneId.systemDefault()))
                    views.setTextViewText(R.id.widget_game_label, "$label · updated $updated")
                    views.setTextViewText(R.id.widget_game, game.name)
                    views.setTextViewText(R.id.widget_game_pct, "${game.progress}% · ${game.earned.total}/${game.defined.total}")
                    views.setProgressBar(R.id.widget_game_bar, 100, game.progress, false)
                }
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
