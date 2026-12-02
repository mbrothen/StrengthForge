package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RestTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var countdownJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTimerService()
            return START_NOT_STICKY
        }

        val sessionId = intent?.getLongExtra(RestTimerNotificationHelper.EXTRA_SESSION_ID, 0L) ?: 0L
        val endElapsedMs = intent?.getLongExtra(RestTimerNotificationHelper.EXTRA_END_ELAPSED_MS, 0L) ?: 0L
        val endWallMs = intent?.getLongExtra(RestTimerNotificationHelper.EXTRA_END_WALL_MS, 0L) ?: 0L
        val workoutName = intent?.getStringExtra(RestTimerNotificationHelper.EXTRA_WORKOUT_NAME)
            ?.takeIf { it.isNotBlank() } ?: "Workout"
        val title = intent?.getStringExtra(RestTimerNotificationHelper.EXTRA_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "Rest Complete"
        val body = intent?.getStringExtra(RestTimerNotificationHelper.EXTRA_BODY)
            ?.takeIf { it.isNotBlank() } ?: "Time to hit your next working set!"

        val nowElapsed = SystemClock.elapsedRealtime()
        val remainingMs = endElapsedMs - nowElapsed
        if (endElapsedMs <= 0L || remainingMs <= 0L) {
            val dummyNotification = RestTimerNotificationHelper.buildActiveRestNotification(
                context = applicationContext,
                remainingSeconds = 1,
                endWallTimeMs = System.currentTimeMillis() + 1000L,
                workoutName = workoutName
            )
            startAsForeground(dummyNotification)
            if (sessionId > 0L) {
                serviceScope.launch {
                    val claimed = RestTimerNotificationHelper.completeRestTimerIfPending(
                        context = applicationContext,
                        sessionId = sessionId,
                        title = title,
                        body = body,
                        postFinishedNotification = true,
                        silentFinishedNotification = true
                    )
                    if (claimed) {
                        RestTimerAlertPlayer.triggerRestEndAlert(applicationContext)
                    }
                    stopTimerService()
                }
            } else {
                stopTimerService()
            }
            return START_NOT_STICKY
        }

        val remainingSeconds = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
        val resolvedEndWallMs = if (endWallMs > System.currentTimeMillis()) {
            endWallMs
        } else {
            System.currentTimeMillis() + remainingMs
        }

        val notification = RestTimerNotificationHelper.buildActiveRestNotification(
            context = applicationContext,
            remainingSeconds = remainingSeconds,
            endWallTimeMs = resolvedEndWallMs,
            workoutName = workoutName,
            timeoutAfterMs = remainingMs
        )
        startAsForeground(notification)

        acquireOrRefreshWakeLock(timeoutMs = remainingMs + 15_000L)

        countdownJob?.cancel()
        countdownJob = serviceScope.launch {
            while (isActive) {
                val leftMs = endElapsedMs - SystemClock.elapsedRealtime()
                if (leftMs <= 0L) break
                delay(minOf(leftMs, 1000L).coerceAtLeast(1L))
            }

            if (isActive) {
                val claimed = RestTimerNotificationHelper.completeRestTimerIfPending(
                    context = applicationContext,
                    sessionId = sessionId,
                    title = title,
                    body = body,
                    postFinishedNotification = true,
                    silentFinishedNotification = true
                )
                if (claimed) {
                    RestTimerAlertPlayer.triggerRestEndAlert(applicationContext)
                }
                stopTimerService()
            }
        }

        return START_NOT_STICKY
    }

    private fun startAsForeground(notification: android.app.Notification) {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            RestTimerNotificationHelper.NOTIFICATION_ID_REST_ACTIVE,
            notification,
            serviceType
        )
    }

    private fun acquireOrRefreshWakeLock(timeoutMs: Long) {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StrengthForge:RestTimerWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock?.acquire(timeoutMs.coerceIn(5_000L, 920_000L))
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    private fun stopTimerService() {
        countdownJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        RestTimerNotificationHelper.cancelActiveRestNotification(applicationContext)
        releaseWakeLock()
        stopSelf()
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.notifications.ACTION_START_OR_UPDATE_REST_TIMER"
        const val ACTION_STOP = "com.example.notifications.ACTION_STOP_REST_TIMER"
    }
}
