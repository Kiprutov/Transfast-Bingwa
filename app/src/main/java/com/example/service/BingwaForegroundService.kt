package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.BingwaApplication
import com.example.data.LogLevel
import com.example.engine.AutomationNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BingwaForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watchdogJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as BingwaApplication
        app.notifier.createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as BingwaApplication

        if (intent?.action == AutomationNotifier.ACTION_STOP_SERVICE) {
            serviceScope.launch {
                app.settingsRepository.setServiceEnabled(false)
                app.engine.updateServiceRunning(false, "Paused by user")
                app.repository.log(LogLevel.INFO, "SERVICE", "Uptime service paused from notification.")
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = app.notifier.buildServiceNotification(
            statusLine = "Listening for M-Pesa confirmations • Queue ready",
            isDryRun = false
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                AutomationNotifier.SERVICE_NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(AutomationNotifier.SERVICE_NOTIFICATION_ID, initialNotification)
        }

        app.engine.updateServiceRunning(true, "Monitoring M-Pesa")

        if (watchdogJob?.isActive != true) {
            watchdogJob = serviceScope.launch {
                app.settingsRepository.setServiceEnabled(true)
                app.engine.initializeOnBootOrStart()
                app.repository.log(LogLevel.INFO, "SERVICE", "24/7 Uptime foreground service started.")

                while (isActive) {
                    val settings = app.settingsRepository.getCurrentSettings()
                    if (!settings.serviceEnabled) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        break
                    }
                    app.engine.recordHeartbeat()
                    app.engine.triggerQueueProcessing()
                    val health = app.engine.health.value
                    app.notifier.updateServiceNotification(
                        statusLine = health.statusHeadline,
                        isDryRun = settings.dryRunMode
                    )
                    delay(20_000L)
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as BingwaApplication
        app.engine.updateServiceRunning(false, "Stopped")
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, BingwaForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BingwaForegroundService::class.java).apply {
                action = AutomationNotifier.ACTION_STOP_SERVICE
            }
            context.startService(intent)
        }
    }
}
