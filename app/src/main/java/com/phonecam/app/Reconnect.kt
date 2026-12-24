package com.phonecam.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.util.Log

/**
 * "Religar sozinho": traz a vigia de volta quando ela cai sem o usuário ter desligado.
 *
 * O Android não deixa abrir a câmera a partir do segundo plano. Por isso a volta passa pela
 * [MainActivity]: com a permissão de sobrepor apps ela se abre sozinha; sem a permissão, uma
 * notificação pede o toque.
 */
object Reconnect {
    const val EXTRA_RESUME = "com.phonecam.app.RESUME"

    private const val TAG = "Reconnect"
    private const val CHANNEL = "reconnect"
    private const val NOTIFICATION = 2
    private const val KEY_ENABLED = "enabled"

    /** A vigia deveria estar no ar: ligada pelo usuário e ainda não desligada por ele. */
    private const val KEY_WANTED = "wanted"
    private const val KEY_ATTEMPTS = "attempts"
    private const val CHECK_EVERY_MS = 5 * 60_000L

    const val MAX_ATTEMPTS = 3
    const val ATTEMPT_WINDOW_MS = 10 * 60_000L

    private fun prefs(context: Context) = context.getSharedPreferences("reconnect", Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).remove(KEY_ATTEMPTS).apply()
        if (enabled) schedule(context) else cancel(context)
    }

    private fun isWanted(context: Context) = prefs(context).getBoolean(KEY_WANTED, false)

    fun setWanted(context: Context, wanted: Boolean) {
        prefs(context).edit().putBoolean(KEY_WANTED, wanted).apply()
        if (wanted) {
            context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
            schedule(context)
        } else {
            cancel(context)
        }
    }

    /** Se a vigia deveria estar no ar e não está, traz de volta. */
    fun bringBack(context: Context) {
        if (!isEnabled(context) || !isWanted(context) || ServerService.serving) return
        if (!Settings.canDrawOverlays(context) || !countAttempt(context)) {
            notifyStopped(context)
            return
        }
        runCatching { context.startActivity(resumeIntent(context)) }.onFailure {
            Log.w(TAG, "Não deu para abrir o app", it)
            notifyStopped(context)
        }
    }

    /** Tentativas ainda dentro da janela, já contando a de agora; null se passou do limite. */
    fun nextAttempts(previous: List<Long>, now: Long): List<Long>? {
        val recent = previous.filter { now - it in 0 until ATTEMPT_WINDOW_MS }
        return if (recent.size >= MAX_ATTEMPTS) null else recent + now
    }

    /** Freia o vai e volta caso o app esteja caindo logo depois de abrir. */
    private fun countAttempt(context: Context): Boolean {
        val previous = prefs(context).getString(KEY_ATTEMPTS, "").orEmpty()
            .split(',').mapNotNull { it.toLongOrNull() }
        val next = nextAttempts(previous, System.currentTimeMillis()) ?: return false
        prefs(context).edit().putString(KEY_ATTEMPTS, next.joinToString(",")).apply()
        return true
    }

    private fun resumeIntent(context: Context) = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(EXTRA_RESUME, true)

    private fun notifyStopped(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Vigia parada", NotificationManager.IMPORTANCE_HIGH),
        )
        val resume = PendingIntent.getActivity(
            context, 2, resumeIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            NOTIFICATION,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(context.getColor(R.color.blue_600))
                .setContentTitle("A vigia parou")
                .setContentText("Toque para religar")
                .setContentIntent(resume)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 3, Intent(context, ReconnectReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Ronda periódica, para quando o sistema mata o app e não o recria. */
    fun schedule(context: Context) {
        if (!isEnabled(context) || !isWanted(context)) return
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + CHECK_EVERY_MS,
            alarm(context),
        )
    }

    private fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarm(context))
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
    }
}

/** Ronda do alarme, celular reiniciado e app atualizado. */
class ReconnectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reconnect.bringBack(context)
        Reconnect.schedule(context)
    }
}
