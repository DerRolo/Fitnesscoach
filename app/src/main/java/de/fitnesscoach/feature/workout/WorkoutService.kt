package de.fitnesscoach.feature.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import de.fitnesscoach.FitnessApp
import de.fitnesscoach.MainActivity
import de.fitnesscoach.R
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.Level
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.SessionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Läuft während eines Trainings im Vordergrund: Benachrichtigung mit Trainingszeit bzw. Pausen-Countdown,
 * Ton + Vibration am Pausenende – auch bei gesperrtem Bildschirm (SPEC 5.7).
 */
class WorkoutService : LifecycleService() {

    private val container by lazy { (application as FitnessApp).container }
    /** Bereits gespielte Signale je Timer (key + Endzeit), damit jeder Timer seinen eigenen Ton bekommt. */
    private val getReadyPlayed = HashSet<String>()
    private val endPlayed = HashSet<String>()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val key = intent?.getStringExtra(EXTRA_KEY)
        if (key != null) when (intent.action) {
            ACTION_ADD -> container.restTimer.add(key, 15)
            ACTION_SKIP -> container.restTimer.skip(key)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun action(act: String, req: Int, key: String): PendingIntent = PendingIntent.getService(
        this, req, Intent(this, WorkoutService::class.java).setAction(act).putExtra(EXTRA_KEY, key),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(getString(R.string.notif_workout_running), null, now()),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        lifecycleScope.launch {
            combine(container.repo.dao.activeSession(), container.restTimer.state) { s, r -> s to r }.collect { (session, rest) ->
                if (session == null || session.status != SessionStatus.RUNNING) {
                    stopSelf()
                    return@collect
                }
                val nm = getSystemService(NotificationManager::class.java)
                val next = rest.soonest
                val n = if (next != null) {
                    val more = rest.timers.size - 1
                    buildNotification(
                        getString(R.string.notif_rest) + " · " + next.label, next.endAt, null, next.key,
                        if (more > 0) getString(R.string.notif_more_timers, more) else null,
                    )
                } else buildNotification(session.planName, null, now() - session.elapsed(now()))
                runCatching { nm.notify(NOTIF_ID, n) }
            }
        }
        lifecycleScope.launch {
            while (true) {
                tick()
                delay(250)
            }
        }
    }

    private suspend fun tick() {
        val timers = container.restTimer.state.value.timers.values
        if (timers.isEmpty()) return
        val t = now()
        val settings = container.settings.current()
        timers.forEach { e ->
            val id = e.key + "@" + e.endAt
            if (t >= e.endAt - 10_000 && t < e.endAt && id !in getReadyPlayed && e.totalSec > 15) {
                getReadyPlayed += id
                playTone(settings.level(Level.GET_READY_VOLUME), ToneGenerator.TONE_PROP_BEEP, 150)
            }
            if (t >= e.endAt && id !in endPlayed) {
                endPlayed += id
                playTone(settings.level(Level.REST_END_VOLUME), ToneGenerator.TONE_PROP_BEEP2, 600)
                if (settings.on(Feature.VIBRATE_REST)) vibrate()
                postRestEnd(e.label)
                container.restTimer.skip(e.key)
            }
        }
    }

    private fun playTone(volume: Int, tone: Int, ms: Int) {
        if (volume <= 0) return
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, volume.coerceIn(1, 100))
            tg.startTone(tone, ms)
            lifecycleScope.launch { delay(ms + 300L); tg.release() }
        }
    }

    private fun vibrate() {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
        runCatching { v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1)) }
    }

    private fun postRestEnd(label: String) {
        val n = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_rest_over))
            .setContentText(label.ifBlank { getString(R.string.notif_rest_over_text) })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent())
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(NOTIF_ALERT_ID, n) }
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 1, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** countdownTo: Pausenende (Countdown). countUpFrom: Trainingsbeginn (hochzählen). */
    private fun buildNotification(title: String, countdownTo: Long?, countUpFrom: Long?, key: String? = null, text: String? = null): Notification {
        val b = NotificationCompat.Builder(this, CHANNEL_WORKOUT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openIntent())
        if (text != null) b.setContentText(text)
        if (countdownTo != null && key != null) {
            b.setUsesChronometer(true).setChronometerCountDown(true).setWhen(countdownTo).setShowWhen(true)
                .addAction(0, "+15 s", action(ACTION_ADD, 11, key))
                .addAction(0, getString(R.string.skip), action(ACTION_SKIP, 12, key))
        } else if (countUpFrom != null) {
            b.setUsesChronometer(true).setWhen(countUpFrom).setShowWhen(true)
        }
        return b.build()
    }

    companion object {
        private const val NOTIF_ID = 1001
        private const val NOTIF_ALERT_ID = 1002
        const val CHANNEL_WORKOUT = "workout"
        const val CHANNEL_ALERT = "rest_end"
        const val ACTION_ADD = "de.fitnesscoach.REST_ADD"
        const val ACTION_SKIP = "de.fitnesscoach.REST_SKIP"
        const val EXTRA_KEY = "key"

        fun createChannels(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL_WORKOUT, ctx.getString(R.string.channel_workout), NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERT, ctx.getString(R.string.channel_rest_end), NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null) // Ton spielt die App selbst (Lautstärke aus den Optionen)
                    enableVibration(false)
                }
            )
        }

        fun start(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, WorkoutService::class.java)) }
        }
    }
}
