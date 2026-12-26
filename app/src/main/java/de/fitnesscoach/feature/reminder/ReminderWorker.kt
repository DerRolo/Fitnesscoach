package de.fitnesscoach.feature.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.fitnesscoach.AppContainer
import de.fitnesscoach.FitnessApp
import de.fitnesscoach.MainActivity
import de.fitnesscoach.R
import de.fitnesscoach.core.settings.AppSettings
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.Level
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.domain.Recap
import de.fitnesscoach.domain.RecapPeriod
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.feature.recap.RecapLink
import de.fitnesscoach.feature.recap.recapTitle
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/** Erinnerungen – laufen komplett lokal, auch bei geschlossener App und nach Neustart (SPEC 12.1). */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val c = (applicationContext as FitnessApp).container
        val s = c.settings.current()
        if (!s.setupDone) return Result.success()
        val ctx = applicationContext
        if (s.on(Feature.RECAP_NOTIFY)) runCatching { notifyRecap(ctx, c, s.language) }
        if (!s.on(Feature.REMINDERS)) return Result.success()
        val dao = c.repo.dao

        // 1) pausiertes Training älter als 1 Tag
        val active = dao.activeSessionOnce()
        if (s.on(Feature.REMINDER_PAUSED) && active != null && active.status == SessionStatus.PAUSED &&
            now() - active.updatedAt > TimeUnit.DAYS.toMillis(1)
        ) {
            notify(ctx, 2001, ctx.getString(R.string.rem_paused_title), ctx.getString(R.string.rem_paused_text, active.planName))
            return Result.success()
        }
        val times = dao.finishedSessionsOnce().map { it.startedAt }
        val today = LocalDate.now()
        // 2) Streak in Gefahr: Sa/So, diese Woche noch kein Training
        val streak = Streak.compute(times, today)
        if (s.on(Feature.REMINDER_STREAK) && !streak.currentWeekDone && streak.weeks > 0 &&
            (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY)
        ) {
            notify(ctx, 2002, ctx.getString(R.string.rem_streak_title, streak.weeks), ctx.getString(R.string.rem_streak_text))
            return Result.success()
        }
        // 3) lange Pause: ab 7 Tagen, danach höchstens alle 3 Tage
        val days = c.repo.daysSinceLastTraining()
        if (s.on(Feature.REMINDER_BREAK) && days != null && days >= 7 && now() - s.lastBreakReminder > TimeUnit.DAYS.toMillis(3) - 3_600_000) {
            notify(ctx, 2003, ctx.getString(R.string.rem_break_title, days), ctx.getString(R.string.rem_break_text))
            c.settings.setLastBreakReminder(now())
        }
        return Result.success()
    }

    /** Meldet einen gerade beendeten Zeitraum (Monat, Quartal, Halbjahr, Jahr) – höchstens 7 Tage nach Ende, nur einmal. */
    private suspend fun notifyRecap(ctx: Context, c: AppContainer, lang: String) {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val sessions = c.repo.dao.finishedSessionsOnce()
        val prefs = ctx.getSharedPreferences("recap_notify", Context.MODE_PRIVATE)
        for (p in RecapPeriod.entries) {
            val current = Recap.range(p, today)
            val ended = Recap.range(p, current.start.minusDays(1))
            val daysSince = ChronoUnit.DAYS.between(ended.endExclusive, today)
            if (daysSince !in 0..6) continue
            val key = "${p.name}-${ended.start}"
            if (prefs.getBoolean(key, false)) continue
            val trainings = sessions.count { s ->
                val d = Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate()
                !d.isBefore(ended.start) && d.isBefore(ended.endExclusive)
            }
            if (trainings == 0) continue
            prefs.edit().putBoolean(key, true).apply()
            val title = recapTitle(ctx, p, ended, lang)
            notify(
                ctx, 2100 + p.ordinal, ctx.getString(R.string.rem_recap_title),
                ctx.getString(R.string.rem_recap_text, title, trainings),
                route = "recap/${p.name}/${ended.start}",
            )
        }
    }

    companion object {
        private const val WORK = "reminders"
        const val CHANNEL = "reminders"

        fun createChannel(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        /** Täglich zur eingestellten Uhrzeit (UPDATE = Uhrzeit-Änderungen werden übernommen). */
        fun schedule(ctx: Context, s: AppSettings) {
            val wm = WorkManager.getInstance(ctx)
            if (!s.on(Feature.REMINDERS) && !s.on(Feature.RECAP_NOTIFY)) { wm.cancelUniqueWork(WORK); return }
            val hour = s.level(Level.REMINDER_HOUR)
            val nowDt = LocalDateTime.now()
            var next = nowDt.toLocalDate().atTime(hour, 0)
            if (!next.isAfter(nowDt)) next = next.plusDays(1)
            val delayMin = ChronoUnit.MINUTES.between(nowDt, next).coerceAtLeast(1)
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayMin, TimeUnit.MINUTES).build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        private fun notify(ctx: Context, id: Int, title: String, text: String, route: String? = null) {
            val open = PendingIntent.getActivity(
                ctx, id,
                Intent(ctx, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .apply { route?.let { putExtra(RecapLink.EXTRA, it) } },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true)
                .build()
            runCatching { ctx.getSystemService(NotificationManager::class.java).notify(id, n) }
        }

        @Suppress("unused") private val zone: ZoneId = ZoneId.systemDefault()
    }
}
