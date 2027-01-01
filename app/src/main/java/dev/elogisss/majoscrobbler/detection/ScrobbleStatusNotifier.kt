package dev.elogisss.majoscrobbler.detection

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.elogisss.majoscrobbler.MainActivity
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Notificación fija opcional con el estado del scrobbler. */
object ScrobbleStatusNotifier {
    private const val CHANNEL_ID = "scrobbler_status"
    private const val NOTIFICATION_ID = 1001
    private var started = false
    private val resumes = MutableStateFlow(0)

    fun refresh(context: Context) {
        start(context)
        resumes.value++
    }

    /** Idempotente; llamar solo desde el hilo principal. */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext as MajoScrobblerApp
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(
                app.container.settingsRepository.statusNotificationEnabled,
                ScrobblerRuntime.connected,
                ScrobblerRuntime.nowPlaying,
                resumes,
            ) { enabled, connected, playing, resume ->
                listOf(enabled, connected, playing.values.lastOrNull(), resume)
            }.distinctUntilChanged().collect { (enabled, connected, track) ->
                update(app, enabled as Boolean, connected as Boolean, track as String?)
            }
        }
    }

    @SuppressLint("MissingPermission", "NotificationPermission")
    private fun update(context: Context, enabled: Boolean, connected: Boolean, track: String?) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!enabled || !manager.areNotificationsEnabled()) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.status_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val (title, text) = when {
            !connected -> R.string.status_inactive to
                context.getString(R.string.status_notification_inactive)
            track != null -> R.string.status_notification_playing to track
            else -> R.string.status_active to context.getString(R.string.status_notification_idle)
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_scrobble)
                .setContentTitle(context.getString(title))
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .build(),
        )
    }
}
