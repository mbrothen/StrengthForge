package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicLong

sealed interface RestTimerNotificationAction {
    data class Extend(val addedSeconds: Int = 15, val newRemainingSeconds: Int) : RestTimerNotificationAction
    data object Skip : RestTimerNotificationAction
    data class Completed(val sessionId: Long) : RestTimerNotificationAction
}

object RestTimerNotificationHelper {

    const val CHANNEL_ID = "rest_timer_alerts"
    const val CHANNEL_ACTIVE_ID = "rest_timer_active"

    const val NOTIFICATION_ID_REST_ACTIVE = 4100
    const val REQUEST_CODE_REST_TIMER = 4101
    const val REQUEST_CODE_HOLD_TIMER = 4102
    const val REQUEST_CODE_ACTION_EXTEND = 4103
    const val REQUEST_CODE_ACTION_SKIP = 4104

    const val ACTION_EXTEND_REST_15S = "com.example.action.EXTEND_REST_15S"
    const val ACTION_SKIP_REST = "com.example.action.SKIP_REST"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_SESSION_ID = "extra_session_id"
    const val EXTRA_END_ELAPSED_MS = "extra_end_elapsed_ms"
    const val EXTRA_END_WALL_MS = "extra_end_wall_ms"
    const val EXTRA_WORKOUT_NAME = "extra_workout_name"

    private const val PREFS_NAME = "strengthforge_rest_timer_prefs"
    private const val KEY_END_ELAPSED_MS = "rest_end_elapsed_ms"
    private const val KEY_END_WALL_MS = "rest_end_wall_ms"
    private const val KEY_WORKOUT_NAME = "rest_workout_name"
    private const val KEY_WAS_SKIPPED = "rest_was_skipped"
    private const val KEY_ACTIVE_SESSION_ID = "rest_active_session_id"
    private const val KEY_LAST_COMPLETED_SESSION_ID = "rest_last_completed_session_id"

    private val sessionSequence = AtomicLong(1L)
    private val completionLock = Any()

    private val _actionFlow = MutableSharedFlow<RestTimerNotificationAction>(extraBufferCapacity = 16)
    val actionFlow: SharedFlow<RestTimerNotificationAction> = _actionFlow.asSharedFlow()

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.rest_timer_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.rest_timer_channel_description)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 220L, 140L, 280L)
                setSound(soundUri, audioAttributes)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        if (manager.getNotificationChannel(CHANNEL_ACTIVE_ID) == null) {
            val activeChannel = NotificationChannel(
                CHANNEL_ACTIVE_ID,
                context.getString(R.string.rest_timer_active_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.rest_timer_active_channel_description)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(activeChannel)
        }
    }

    private fun nextSessionId(): Long {
        val candidate = System.currentTimeMillis().coerceAtLeast(1L)
        val seq = sessionSequence.getAndIncrement()
        return (candidate shl 10) or (seq and 0x3FFL)
    }

    fun scheduleRestAlarm(
        context: Context,
        delaySeconds: Int,
        title: String = "Rest Complete",
        body: String = "Time to hit your next working set!",
        workoutName: String = "Workout",
        showLockscreenControls: Boolean = true
    ): Long {
        cancelRestFinishedNotification(context)
        val clamped = delaySeconds.coerceIn(1, 900)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val durationMs = clamped * 1000L
        val endElapsedMs = nowElapsed + durationMs
        val endWallMs = nowWall + durationMs
        val sessionId = nextSessionId()

        synchronized(completionLock) {
            saveActiveRestState(
                context = context,
                endElapsedMs = endElapsedMs,
                endWallMs = endWallMs,
                workoutName = workoutName,
                skipped = false,
                sessionId = sessionId
            )
        }

        scheduleAlarm(
            context = context,
            requestCode = REQUEST_CODE_REST_TIMER,
            delaySeconds = clamped,
            endElapsedMs = endElapsedMs,
            endWallMs = endWallMs,
            sessionId = sessionId,
            title = title,
            body = body
        )

        if (showLockscreenControls) {
            showActiveRestNotification(
                context = context,
                remainingSeconds = clamped,
                endWallTimeMs = endWallMs,
                workoutName = workoutName
            )
            startRestTimerService(
                context = context,
                sessionId = sessionId,
                endElapsedMs = endElapsedMs,
                endWallMs = endWallMs,
                workoutName = workoutName,
                title = title,
                body = body
            )
        }

        return sessionId
    }

    private fun startRestTimerService(
        context: Context,
        sessionId: Long,
        endElapsedMs: Long,
        endWallMs: Long,
        workoutName: String,
        title: String,
        body: String
    ) {
        runCatching {
            val serviceIntent = Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_START_OR_UPDATE
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_END_ELAPSED_MS, endElapsedMs)
                putExtra(EXTRA_END_WALL_MS, endWallMs)
                putExtra(EXTRA_WORKOUT_NAME, workoutName)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }
    }

    private fun stopRestTimerService(context: Context) {
        runCatching {
            val stopIntent = Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_STOP
            }
            context.startService(stopIntent)
        }
    }

    fun buildActiveRestNotification(
        context: Context,
        remainingSeconds: Int,
        endWallTimeMs: Long = System.currentTimeMillis() + remainingSeconds.coerceAtLeast(1) * 1000L,
        workoutName: String = "Workout",
        timeoutAfterMs: Long = remainingSeconds.coerceAtLeast(1) * 1000L
    ): Notification {
        ensureNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_REST_ACTIVE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendIntent = Intent(context, RestTimerActionReceiver::class.java).apply {
            action = ACTION_EXTEND_REST_15S
        }
        val extendPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ACTION_EXTEND,
            extendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val skipIntent = Intent(context, RestTimerActionReceiver::class.java).apply {
            action = ACTION_SKIP_REST
        }
        val skipPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ACTION_SKIP,
            skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clampedTimeoutMs = timeoutAfterMs.coerceAtLeast(1000L)
        val builder = NotificationCompat.Builder(context, CHANNEL_ACTIVE_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Rest Timer · ${workoutName.ifBlank { "Workout" }}")
            .setContentText("Resting between sets (${remainingSeconds.coerceAtLeast(1)}s)")
            .setWhen(endWallTimeMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setTimeoutAfter(clampedTimeoutMs)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent)
            .addAction(0, "+15s", extendPendingIntent)
            .addAction(0, "Skip", skipPendingIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setChronometerCountDown(true)
        }

        return builder.build()
    }

    fun showActiveRestNotification(
        context: Context,
        remainingSeconds: Int,
        endWallTimeMs: Long = System.currentTimeMillis() + remainingSeconds.coerceAtLeast(1) * 1000L,
        workoutName: String = "Workout"
    ) {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context) || remainingSeconds <= 0) return

        val remainingMs = (endWallTimeMs - System.currentTimeMillis()).coerceAtLeast(remainingSeconds * 1000L)
        val notification = buildActiveRestNotification(
            context = context,
            remainingSeconds = remainingSeconds,
            endWallTimeMs = endWallTimeMs,
            workoutName = workoutName,
            timeoutAfterMs = remainingMs
        )

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REST_ACTIVE, notification)
        } catch (_: SecurityException) {
        }
    }

    fun cancelActiveRestNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_REST_ACTIVE)
        }
    }

    fun cancelRestFinishedNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(REQUEST_CODE_REST_TIMER)
        }
    }

    fun cancelHoldFinishedNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(REQUEST_CODE_HOLD_TIMER)
        }
    }

    fun handleLockscreenAction(context: Context, action: String?) {
        when (action) {
            ACTION_EXTEND_REST_15S -> {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val currentEnd = prefs.getLong(KEY_END_ELAPSED_MS, 0L)
                val workoutName = prefs.getString(KEY_WORKOUT_NAME, "Workout").orEmpty().ifBlank { "Workout" }
                val remainingBefore = if (currentEnd > SystemClock.elapsedRealtime()) {
                    ((currentEnd - SystemClock.elapsedRealtime() + 999L) / 1000L).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                val newRemaining = (remainingBefore + 15).coerceIn(5, 900)
                scheduleRestAlarm(
                    context = context,
                    delaySeconds = newRemaining,
                    title = "Rest Complete",
                    body = "Your ${newRemaining}s rest for $workoutName is done — time for your next set!",
                    workoutName = workoutName,
                    showLockscreenControls = true
                )
                _actionFlow.tryEmit(
                    RestTimerNotificationAction.Extend(
                        addedSeconds = 15,
                        newRemainingSeconds = newRemaining
                    )
                )
            }

            ACTION_SKIP_REST -> {
                cancelRestAlarm(context, markSkipped = true)
                _actionFlow.tryEmit(RestTimerNotificationAction.Skip)
            }
        }
    }

    fun completeRestTimerIfPending(
        context: Context,
        sessionId: Long,
        title: String = "Rest Complete",
        body: String = "Time to hit your next working set!",
        postFinishedNotification: Boolean = true,
        silentFinishedNotification: Boolean = true
    ): Boolean {
        synchronized(completionLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val activeSessionId = prefs.getLong(KEY_ACTIVE_SESSION_ID, 0L)
            val lastCompletedId = prefs.getLong(KEY_LAST_COMPLETED_SESSION_ID, 0L)
            val wasSkipped = prefs.getBoolean(KEY_WAS_SKIPPED, false)

            if (sessionId > 0L) {
                if (wasSkipped || lastCompletedId == sessionId) {
                    return false
                }
                if (activeSessionId > 0L && activeSessionId != sessionId) {
                    return false
                }
            }

            prefs.edit()
                .putLong(KEY_END_ELAPSED_MS, 0L)
                .putLong(KEY_END_WALL_MS, 0L)
                .putString(KEY_WORKOUT_NAME, "")
                .putBoolean(KEY_WAS_SKIPPED, false)
                .putLong(KEY_ACTIVE_SESSION_ID, 0L)
                .apply {
                    if (sessionId > 0L) {
                        putLong(KEY_LAST_COMPLETED_SESSION_ID, sessionId)
                    }
                }
                .apply()
        }

        cancelAlarm(context, REQUEST_CODE_REST_TIMER)
        cancelActiveRestNotification(context)
        stopRestTimerService(context)

        if (sessionId > 0L) {
            _actionFlow.tryEmit(RestTimerNotificationAction.Completed(sessionId))
        }

        if (postFinishedNotification) {
            showTimerFinishedNotification(
                context = context,
                notificationId = REQUEST_CODE_REST_TIMER,
                title = title,
                body = body,
                silent = silentFinishedNotification
            )
        }
        return true
    }

    fun readPersistedEndElapsedMs(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_END_ELAPSED_MS, 0L)
    }

    fun readActiveSessionId(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_ACTIVE_SESSION_ID, 0L)
    }

    fun wasPersistedRestSkipped(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WAS_SKIPPED, false)
    }

    private fun saveActiveRestState(
        context: Context,
        endElapsedMs: Long,
        endWallMs: Long,
        workoutName: String,
        skipped: Boolean,
        sessionId: Long
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_END_ELAPSED_MS, endElapsedMs)
            .putLong(KEY_END_WALL_MS, endWallMs)
            .putString(KEY_WORKOUT_NAME, workoutName)
            .putBoolean(KEY_WAS_SKIPPED, skipped)
            .putLong(KEY_ACTIVE_SESSION_ID, sessionId)
            .apply()
    }

    fun scheduleHoldAlarm(
        context: Context,
        delaySeconds: Int,
        title: String = "Timed Hold Complete",
        body: String = "Hold target reached — set marked complete!"
    ) {
        cancelHoldFinishedNotification(context)
        val clamped = delaySeconds.coerceAtLeast(1)
        val durationMs = clamped * 1000L
        scheduleAlarm(
            context = context,
            requestCode = REQUEST_CODE_HOLD_TIMER,
            delaySeconds = clamped,
            endElapsedMs = SystemClock.elapsedRealtime() + durationMs,
            endWallMs = System.currentTimeMillis() + durationMs,
            sessionId = 0L,
            title = title,
            body = body
        )
    }

    fun cancelRestAlarm(context: Context, markSkipped: Boolean = false) {
        synchronized(completionLock) {
            saveActiveRestState(
                context = context,
                endElapsedMs = 0L,
                endWallMs = 0L,
                workoutName = "",
                skipped = markSkipped,
                sessionId = 0L
            )
        }
        cancelAlarm(context, REQUEST_CODE_REST_TIMER)
        cancelActiveRestNotification(context)
        cancelRestFinishedNotification(context)
        stopRestTimerService(context)
    }

    fun cancelHoldAlarm(context: Context) {
        cancelAlarm(context, REQUEST_CODE_HOLD_TIMER)
        cancelHoldFinishedNotification(context)
    }

    private fun scheduleAlarm(
        context: Context,
        requestCode: Int,
        delaySeconds: Int,
        endElapsedMs: Long,
        endWallMs: Long,
        sessionId: Long,
        title: String,
        body: String
    ) {
        if (delaySeconds <= 0) return
        runCatching {
            ensureNotificationChannel(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildAlarmPendingIntent(
                context = context,
                requestCode = requestCode,
                sessionId = sessionId,
                title = title,
                body = body
            )

            if (canScheduleExactAlarms(context)) {
                val showAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val showPendingIntent = PendingIntent.getActivity(
                    context,
                    requestCode + 100,
                    showAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(endWallMs, showPendingIntent),
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    endElapsedMs,
                    pendingIntent
                )
            }
        }
    }

    private fun cancelAlarm(context: Context, requestCode: Int) {
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, RestTimerAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        requestCode: Int,
        sessionId: Long,
        title: String,
        body: String
    ): PendingIntent {
        val intent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(EXTRA_SESSION_ID, sessionId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showTimerFinishedNotification(
        context: Context,
        notificationId: Int = REQUEST_CODE_REST_TIMER,
        title: String = "Rest Complete",
        body: String = "Time to hit your next working set!",
        silent: Boolean = false
    ) {
        ensureNotificationChannel(context)
        if (notificationId == REQUEST_CODE_REST_TIMER) {
            cancelActiveRestNotification(context)
        }
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (silent) {
            builder.setSilent(true)
        } else {
            builder.setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
