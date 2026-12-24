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
import com.ridevolume.app.data.ActiveRideSnapshot
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.data.maintenance.MaintenanceBikeId
import com.ridevolume.app.data.trimTrailingStop
import com.ridevolume.app.engine.AccelSensorReader
import com.ridevolume.app.engine.RideTrackRecorder
import com.ridevolume.app.engine.VolumeController
import com.ridevolume.app.engine.VolumeHoldController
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
    private val volumeHold = VolumeHoldController()
    private lateinit var mediaVolume: MediaVolumeController
    private lateinit var accelReader: AccelSensorReader
    private lateinit var fusedClient: com.google.android.gms.location.FusedLocationProviderClient

    private var settings: RideSettings = RideSettings()
    private var presetName: String = "Honda Smart 125"
    private var presetId: String = "preset_moped"
    private var rideStartedAtMs: Long = 0L
    private var preRideVolumePercent: Int = 50
    private var settingsJob: Job? = null
    private var locationActive = false
    private var rideActive = false
    private var stoppingIntentionally = false
    private var persistCounter = 0
    private var lastGpsStatus: GpsFixStatus = GpsFixStatus.Waiting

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
            ACTION_PAUSE_AUTO -> {
                volumeHold.setPaused(true)
                RideRuntimeState.setAutoVolumePaused(true)
                return START_STICKY
            }
            ACTION_RESUME_AUTO -> {
                volumeHold.setPaused(false)
                RideRuntimeState.setAutoVolumePaused(false)
                return START_STICKY
            }
            ACTION_START -> startRide(resume = false)
            else -> {
                // Sticky restart or process restore: resume the persisted ride if present.
                val snapshot = (application as RideVolumeApplication).activeRideStore.load()
                if (snapshot != null) {
                    startRide(resume = true, snapshot = snapshot)
                } else if (!rideActive) {
                    startRide(resume = false)
                }
            }
        }
        return START_STICKY
    }

    private fun startRide(resume: Boolean, snapshot: ActiveRideSnapshot? = null) {
        if (rideActive && locationActive && !resume) {
            // Already running — do not reset the track.
            return
        }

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

        stoppingIntentionally = false
        rideActive = true

        if (resume && snapshot != null) {
            trackRecorder.restore(snapshot.points, snapshot.startedAtMs, snapshot.stats)
            rideStartedAtMs = snapshot.startedAtMs
            preRideVolumePercent = snapshot.preRideVolumePercent
            presetName = snapshot.presetName.ifBlank { presetName }
            presetId = snapshot.presetId.ifBlank { presetId }
            volumeController.reset(settings)
            RideRuntimeState.restoreRunning(presetName, snapshot.points, snapshot.stats)
        } else if (!resume || trackRecorder.snapshotPoints().isEmpty()) {
            trackRecorder.reset()
            volumeController.reset(settings)
            rideStartedAtMs = System.currentTimeMillis()
            preRideVolumePercent = mediaVolume.currentPercent()
            volumeHold.reset()
        }

        accelReader.start()

        settingsJob?.cancel()
        val app = application as RideVolumeApplication
        settingsJob = scope.launch {
            val initial = app.settingsRepository.presetState.first()
            settings = initial.settings
            presetName = initial.active.name
            presetId = initial.active.id
            if (!resume) {
                volumeController.reset(settings)
                RideRuntimeState.beginRide(presetName, resume = false)
            } else {
                RideRuntimeState.beginRide(presetName, resume = true)
            }

            app.settingsRepository.presetState.collectLatest { state ->
                val intervalChanged = state.settings.updateIntervalMs != settings.updateIntervalMs
                settings = state.settings
                presetName = state.active.name
                presetId = state.active.id
                RideRuntimeState.setActivePresetName(presetName)
                if (intervalChanged && locationActive) {
                    restartLocationUpdates()
                }
            }
        }

        persistActiveRide()

        if (!locationActive) {
            startLocationUpdates()
        }
    }

    private fun stopRide() {
        stoppingIntentionally = true
        rideActive = false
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
        app.activeRideStore.clear()

        scope.launch(Dispatchers.IO) {
            val saved = app.rideHistoryRepository.saveRide(
                startedAtMs = startedAt,
                endedAtMs = endedAt,
                presetName = presetName,
                stats = trimmedStats,
                points = trimmedPoints,
            )
            val prefs = app.appPreferences.prefs.first()
            if (saved != null && prefs.autoAddRideKm) {
                val bike = MaintenanceBikeId.fromPresetId(presetId)
                if (bike != null) {
                    val km = saved.stats.distanceKm.toInt()
                    if (km > 0) {
                        app.maintenanceRepository.addRideDistance(bike.name, saved.stats.distanceKm)
                        RideRuntimeState.setLastRideKmAdded(km)
                    }
                }
            }
            if (prefs.restorePreRideVolume) {
                withContext(Dispatchers.Main) {
                    mediaVolume.setPercent(preRideVolumePercent)
                }
            }
            val bikes = app.maintenanceRepository.bikes.first()
            MaintenanceNotifier.notifyIfParkedDue(this@SpeedVolumeService, bikes, rideRunning = false)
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

    private fun gpsStatusFor(location: Location): GpsFixStatus {
        if (!location.hasAccuracy()) return GpsFixStatus.Weak
        return when {
            location.accuracy <= 20f -> GpsFixStatus.Ok
            location.accuracy <= 40f -> GpsFixStatus.Weak
            else -> GpsFixStatus.Weak
        }
    }

    private fun handleLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val rawKmh = if (location.hasSpeed()) {
            location.speed * 3.6f
        } else {
            0f
        }.coerceAtLeast(0f)

        val paused = RideRuntimeState.state.value.autoVolumePaused
        if (paused != volumeHold.paused) {
            volumeHold.setPaused(paused)
        }

        val decision = volumeController.onSample(
            rawSpeedKmh = rawKmh,
            forwardAccelMs2 = accelReader.currentForwardAccelMs2(),
            nowMs = nowMs,
            settings = settings,
        )

        volumeHold.onObservedIndex(mediaVolume.currentIndex(), decision.smoothedSpeedKmh, nowMs)
        val applyAuto = volumeHold.shouldApplyAutoVolume(decision.smoothedSpeedKmh, nowMs)
        val shownVolume = if (applyAuto) {
            val index = mediaVolume.setPercent(decision.targetVolumePercent)
            volumeHold.markApplied(index)
            decision.targetVolumePercent
        } else {
            mediaVolume.rememberCurrentAsWritten()
            mediaVolume.currentPercent()
        }

        trackRecorder.onLocation(
            location = location,
            speedKmh = decision.smoothedSpeedKmh,
            nowMs = nowMs,
            settings = settings,
        )
        val stats = trackRecorder.stats(nowMs)
        val points = trackRecorder.snapshotPoints()
        lastGpsStatus = gpsStatusFor(location)

        RideRuntimeState.updateTelemetry(
            rawSpeedKmh = decision.rawSpeedKmh,
            smoothedSpeedKmh = decision.smoothedSpeedKmh,
            volumePercent = shownVolume,
            gpsVolumePercent = decision.gpsVolumePercent,
            forwardAccelMs2 = decision.forwardAccelMs2,
            memsBoostActive = decision.memsBoostActive,
            waitingForStopDelay = decision.waitingForStopDelay,
            trackPoints = points,
            stats = stats,
            gpsStatus = lastGpsStatus,
            gpsAccuracyM = if (location.hasAccuracy()) location.accuracy else null,
            autoVolumePaused = volumeHold.paused,
            volumeHoldActive = volumeHold.isHolding(nowMs),
            musicPlaying = mediaVolume.isMusicActive(),
        )

        persistCounter += 1
        if (persistCounter % 5 == 0) {
            persistActiveRide()
        }

        val gpsLabel = when (lastGpsStatus) {
            GpsFixStatus.Waiting -> "Waiting for GPS…"
            GpsFixStatus.Weak -> "GPS weak · %.0f km/h".format(decision.smoothedSpeedKmh)
            GpsFixStatus.Ok -> "%.0f km/h".format(decision.smoothedSpeedKmh)
        }
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NOTIFICATION_ID,
            buildNotification(
                speedText = gpsLabel,
                volumeText = when {
                    volumeHold.paused -> "Vol $shownVolume% · PAUSED"
                    volumeHold.isHolding(nowMs) -> "Vol $shownVolume% · HOLD"
                    decision.memsBoostActive -> "Vol $shownVolume% · BOOST"
                    else -> "Vol $shownVolume%"
                },
                distanceText = "%.1f km".format(stats.distanceKm),
            ),
        )
    }

    private fun persistActiveRide() {
        if (!rideActive) return
        val app = application as RideVolumeApplication
        app.activeRideStore.save(
            ActiveRideSnapshot(
                startedAtMs = if (trackRecorder.startedAt() > 0L) trackRecorder.startedAt() else rideStartedAtMs,
                presetName = presetName,
                presetId = presetId,
                preRideVolumePercent = preRideVolumePercent,
                points = trackRecorder.snapshotPoints(),
                stats = trackRecorder.stats(),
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
        MaintenanceNotifier.ensureChannel(this)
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
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationUpdates()
        accelReader.stop()
        settingsJob?.cancel()
        if (rideActive && !stoppingIntentionally) {
            persistActiveRide()
            // Leave UI running state; sticky restart will resume the trail.
        } else if (RideRuntimeState.state.value.isRunning && stoppingIntentionally) {
            val (trimmedPoints, trimmedStats) = trimTrailingStop(
                trackRecorder.snapshotPoints(),
                settings.stopSpeedKmh,
                settings.minStopDurationSeconds,
            )
            RideRuntimeState.markStopped(trimmedStats, trimmedPoints)
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.ridevolume.app.action.START"
        const val ACTION_STOP = "com.ridevolume.app.action.STOP"
        const val ACTION_PAUSE_AUTO = "com.ridevolume.app.action.PAUSE_AUTO"
        const val ACTION_RESUME_AUTO = "com.ridevolume.app.action.RESUME_AUTO"
        private const val CHANNEL_ID = "ride_volume_running"
        private const val NOTIFICATION_ID = 42

        fun start(context: Context) {
            val intent = Intent(context, SpeedVolumeService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun resumeIfNeeded(context: Context) {
            val app = context.applicationContext as RideVolumeApplication
            if (!app.activeRideStore.exists()) return
            val snapshot = app.activeRideStore.load()
            if (snapshot != null) {
                RideRuntimeState.restoreRunning(snapshot.presetName, snapshot.points, snapshot.stats)
            }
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

        fun pauseAuto(context: Context) {
            RideRuntimeState.setAutoVolumePaused(true)
            context.startService(Intent(context, SpeedVolumeService::class.java).setAction(ACTION_PAUSE_AUTO))
        }

        fun resumeAuto(context: Context) {
            RideRuntimeState.setAutoVolumePaused(false)
            context.startService(Intent(context, SpeedVolumeService::class.java).setAction(ACTION_RESUME_AUTO))
        }
    }
}
