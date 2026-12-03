package de.fitnesscoach.feature.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.fitnesscoach.MainActivity
import de.fitnesscoach.R

/** Ergebnis der Installation: Bestätigung von Android zeigen bzw. Fehler melden (nie still scheitern). */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm ?: return
                // Ist der Update-Dialog offen, startet er die Bestätigung aus dem Vordergrund (sicherer ab Android 14)
                if (UpdateState.dialogVisible) UpdateState.confirm.value = confirm
                else runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android beendet die App; danach kommt „Update installiert“
            else -> {
                val result = when (status) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> InstallResult.CANCELLED
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> InstallResult.SIGNATURE
                    PackageInstaller.STATUS_FAILURE_STORAGE -> InstallResult.STORAGE
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> InstallResult.BLOCKED
                    else -> InstallResult.FAILED
                }
                UpdateState.result.value = result to message
                if (!UpdateState.dialogVisible) notifyFailure(context, result)
            }
        }
    }

    private fun notifyFailure(context: Context, r: InstallResult) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(PackageReplacedReceiver.CHANNEL, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, PackageReplacedReceiver.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.update_not_installed))
            .setContentText(context.getString(r.text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(r.text)))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(context).notify(4712, n) }
    }
}

/** Warum ein Update nicht installiert wurde – als verständlicher Satz. */
enum class InstallResult(val text: Int) {
    SIGNATURE(R.string.update_err_signature),
    NOT_NEWER(R.string.update_err_not_newer),
    CANCELLED(R.string.update_err_cancelled),
    STORAGE(R.string.update_err_storage),
    BLOCKED(R.string.update_err_blocked),
    FAILED(R.string.update_err_failed),
}

/** Nach dem Update: Benachrichtigung „Update installiert – Öffnen“ (Android startet die App nicht selbst neu). */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.update_installed_title))
            .setContentText(context.getString(R.string.update_installed_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(4711, n) }
    }

    companion object { const val CHANNEL = "updates" }
}
