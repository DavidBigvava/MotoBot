package com.ridevolume.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.ridevolume.app.R
import com.ridevolume.app.RideVolumeApplication
import com.ridevolume.app.audio.MediaVolumeController
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.data.trimTrailingStop
import com.ridevolume.app.engine.AccelSensorReader
import com.ridevolume.app.engine.RideTrackRecorder
import com.ridevolume.app.engine.VolumeController
import com.ridevolume.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SpeedVolumeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val volumeController = VolumeController()
    private val trackRecorder = RideTrackRecorder()
    private lateinit var mediaVolume: MediaVolumeController
    private lateinit var accelReader: AccelSensorReader
    private lateinit var fusedClient: com.google.android.gms.location.FusedLocationProviderClient

    private var settings: RideSettings = RideSettings()
    private var presetName: String = "Moped"
    private var rideStartedAtMs: Long = 0L
    private var settingsJob: Job? = null
    private var locationActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        mediaVolume = MediaVolumeController(this)
        accelReader = AccelSensorReader(this)
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRide()
                return START_NOT_STICKY
            }
            else -> startRide()
        }
        return START_STICKY
    }

    private fun startRide() {
        val notification = buildNotification(
            speedText = "Waiting for GPS…",
            volumeText = "",
            distanceText = "",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        trackRecorder.reset()
        volumeController.reset(settings)
        rideStartedAtMs = System.currentTimeMillis()
        accelReader.start()

        settingsJob?.cancel()
        val app = application as RideVolumeApplication
        settingsJob = scope.launch {
            val initial = app.settingsRepository.presetState.first()
            settings = initial.settings
            presetName = initial.active.name
            volumeController.reset(settings)
            RideRuntimeState.beginRide(presetName)

            app.settingsRepository.presetState.collectLatest { state ->
                val intervalChanged = state.settings.updateIntervalMs != settings.updateIntervalMs
                settings = state.settings
                presetName = state.active.name
                RideRuntimeState.setActivePresetName(presetName)
                if (intervalChanged && locationActive) {
                    restartLocationUpdates()
                }
            }
        }

        if (!locationActive) {
            startLocationUpdates()
        }
    }

    private fun stopRide() {
        stopLocationUpdates()
        accelReader.stop()
        settingsJob?.cancel()
        settingsJob = null

        val rawPoints = trackRecorder.snapshotPoints()
        val (trimmedPoints, trimmedStats) = trimTrailingStop(
            points = rawPoints,
            stopSpeedKmh = settings.stopSpeedKmh,
            minStopDurationSeconds = settings.minStopDurationSeconds,
        )
        val endedAt = System.currentTimeMillis()
        val startedAt = if (trimmedPoints.isNotEmpty()) {
            trimmedPoints.first().timestampMs
        } else {
            rideStartedAtMs
        }

        RideRuntimeState.markStopped(trimmedStats, trimmedPoints)

        val app = application as RideVolumeApplication
        scope.launch(Dispatchers.IO) {
            app.rideHistoryRepository.saveRide(
                startedAtMs = startedAt,
                endedAtMs = endedAt,
                presetName = presetName,
                stats = trimmedStats,
                points = trimmedPoints,
            )
            withContext(Dispatchers.Main) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun startLocationUpdates() {
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            settings.updateIntervalMs,
        )
            .setMinUpdateIntervalMillis((settings.updateIntervalMs / 2).coerceAtLeast(250L))
            .setMinUpdateDistanceMeters(0f)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper(),
            )
            locationActive = true
        } catch (_: SecurityException) {
            RideRuntimeState.setError("Location permission missing")
            stopRide()
        }
    }

    private fun restartLocationUpdates() {
        stopLocationUpdates()
        startLocationUpdates()
    }

    private fun stopLocationUpdates() {
        if (!locationActive) return
        fusedClient.removeLocationUpdates(locationCallback)
        locationActive = false
    }

    private fun handleLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val rawKmh = if (location.hasSpeed()) {
            location.speed * 3.6f
        } else {
            0f
        }.coerceAtLeast(0f)

        val decision = volumeController.onSample(
            rawSpeedKmh = rawKmh,
            forwardAccelMs2 = accelReader.currentForwardAccelMs2(),
            nowMs = nowMs,
            settings = settings,
        )

        mediaVolume.setPercent(decision.targetVolumePercent)

        trackRecorder.onLocation(
            location = location,
            speedKmh = decision.smoothedSpeedKmh,
            nowMs = nowMs,
            settings = settings,
        )
        val stats = trackRecorder.stats(nowMs)
        val points = trackRecorder.snapshotPoints()

        RideRuntimeState.updateTelemetry(
            rawSpeedKmh = decision.rawSpeedKmh,
            smoothedSpeedKmh = decision.smoothedSpeedKmh,
            volumePercent = decision.targetVolumePercent,
            gpsVolumePercent = decision.gpsVolumePercent,
            forwardAccelMs2 = decision.forwardAccelMs2,
            memsBoostActive = decision.memsBoostActive,
            waitingForStopDelay = decision.waitingForStopDelay,
            trackPoints = points,
            stats = stats,
        )

        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NOTIFICATION_ID,
            buildNotification(
                speedText = "%.0f km/h".format(decision.smoothedSpeedKmh),
                volumeText = if (decision.memsBoostActive) {
                    "Vol ${decision.targetVolumePercent}% · BOOST"
                } else {
                    "Vol ${decision.targetVolumePercent}%"
                },
                distanceText = "%.1f km".format(stats.distanceKm),
            ),
        )
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(
        speedText: String,
        volumeText: String,
        distanceText: String,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SpeedVolumeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val content = listOf(speedText, distanceText, volumeText)
            .filter { it.isNotBlank() }
            .joinToString(" · ")

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(content.ifBlank { "Controlling media volume from speed" })
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(R.string.notification_stop), stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationUpdates()
        accelReader.stop()
        settingsJob?.cancel()
        scope.cancel()
        if (RideRuntimeState.state.value.isRunning) {
            val (trimmedPoints, trimmedStats) = trimTrailingStop(
                trackRecorder.snapshotPoints(),
                settings.stopSpeedKmh,
                settings.minStopDurationSeconds,
            )
            RideRuntimeState.markStopped(trimmedStats, trimmedPoints)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.ridevolume.app.action.STOP"
        private const val CHANNEL_ID = "ride_volume_running"
        private const val NOTIFICATION_ID = 42

        fun start(context: Context) {
            val intent = Intent(context, SpeedVolumeService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, SpeedVolumeService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
