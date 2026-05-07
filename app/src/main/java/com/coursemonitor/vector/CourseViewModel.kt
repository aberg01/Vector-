package com.coursemonitor.vector

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.cos
import kotlin.math.sin

data class MonitorUiState(
    val locationPermissionGranted: Boolean = false,
    val isMonitoring: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val speedMps: Float? = null,
    /** Bearing of movement over ground (GPS), degrees. */
    val bearingDegrees: Float? = null,
    /** Local tangent-plane velocity (m/s): north and east components from speed + bearing. */
    val velocityNorthMps: Float? = null,
    val velocityEastMps: Float? = null,
    val targetAltitudeMeters: Double? = null,
    val targetSpeedKmh: Float? = null,
    val targetBearingDegrees: Float? = null,
    /** Signed shortest angle from current heading to target bearing (°). Positive → target is to the right. */
    val courseErrorDegrees: Float? = null,
    val altitudeErrorMeters: Double? = null,
    val speedErrorKmh: Float? = null,
    val onCourse: Boolean = false,
    val hint: String? = null,
)

class CourseViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val fusedClient = LocationServices.getFusedLocationProviderClient(app)
    private val haptics = HapticController(app)

    private val _uiState = MutableStateFlow(MonitorUiState())
    val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

    private var lastCourseFeedbackAt = 0L
    private var lastAuxFeedbackAt = 0L
    private var lastHeartbeatAt = 0L

    init {
        refreshPermissionState()
    }

    fun refreshPermissionState() {
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val granted = fine || coarse
        _uiState.update { it.copy(locationPermissionGranted = granted) }
        if (granted) {
            startLocationUpdates()
        } else {
            stopLocationUpdates()
        }
    }

    fun toggleMonitoring() {
        val next = !_uiState.value.isMonitoring
        _uiState.update { it.copy(isMonitoring = next, hint = if (next) null else it.hint) }
        if (!next) {
            haptics.cancel()
        }
    }

    fun setTargetAltitudeMeters(value: Double?) {
        _uiState.update { it.copy(targetAltitudeMeters = value) }
    }

    fun setTargetSpeedKmh(value: Float?) {
        _uiState.update { it.copy(targetSpeedKmh = value) }
    }

    fun setTargetBearingDegrees(value: Float?) {
        _uiState.update {
            it.copy(targetBearingDegrees = value?.let { v -> CourseMath.normalizeDegrees(v) })
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!_uiState.value.locationPermissionGranted) {
            _uiState.update { it.copy(hint = "Standortberechtigung fehlt.") }
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 450L)
            .setMinUpdateIntervalMillis(200L)
            .setMaxUpdateDelayMillis(1200L)
            .build()

        fusedClient.removeLocationUpdates(locationCallback)
        fusedClient.requestLocationUpdates(request, locationCallback, app.mainLooper)
    }

    private fun stopLocationUpdates() {
        fusedClient.removeLocationUpdates(locationCallback)
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            handleLocation(loc)
        }
    }

    private fun handleLocation(loc: Location) {
        val speed = loc.speed.coerceAtLeast(0f)
        val bearing = when {
            loc.hasBearing() && speed >= MIN_SPEED_FOR_BEARING -> loc.bearing
            else -> null
        }
        val bearingRad = bearing?.let { Math.toRadians(it.toDouble()).toFloat() }
        val vn = if (bearingRad != null) speed * cos(bearingRad.toDouble()).toFloat() else null
        val ve = if (bearingRad != null) speed * sin(bearingRad.toDouble()).toFloat() else null

        val targetBearing = _uiState.value.targetBearingDegrees
        val courseErr = if (bearing != null && targetBearing != null) {
            CourseMath.shortestSignedAngleDegrees(bearing, targetBearing)
        } else null

        val onCourse = courseErr?.let { kotlin.math.abs(it) <= COURSE_DEADBAND_DEG } ?: false

        val altTarget = _uiState.value.targetAltitudeMeters
        val altErr = if (loc.hasAltitude() && altTarget != null) loc.altitude - altTarget else null

        val speedKmh = speed * 3.6f
        val spdTarget = _uiState.value.targetSpeedKmh
        val spdErr = if (spdTarget != null) speedKmh - spdTarget else null

        var hint: String? = null
        if (_uiState.value.isMonitoring && targetBearing != null && bearing == null) {
            hint = "Für Kursanzeige bitte etwas schneller bewegen (GPS-Richtung)."
        }

        _uiState.update {
            it.copy(
                latitude = loc.latitude,
                longitude = loc.longitude,
                altitudeMeters = if (loc.hasAltitude()) loc.altitude else null,
                speedMps = speed,
                bearingDegrees = bearing,
                velocityNorthMps = vn,
                velocityEastMps = ve,
                courseErrorDegrees = courseErr,
                altitudeErrorMeters = altErr,
                speedErrorKmh = spdErr,
                onCourse = onCourse,
                hint = hint,
            )
        }

        if (_uiState.value.isMonitoring) {
            applyHaptics(
                bearingAvailable = bearing != null,
                courseErr = courseErr,
                onCourse = onCourse,
                altErr = altErr,
                spdErr = spdErr,
            )
        }
    }

    private fun applyHaptics(
        bearingAvailable: Boolean,
        courseErr: Float?,
        onCourse: Boolean,
        altErr: Double?,
        spdErr: Float?,
    ) {
        val now = System.currentTimeMillis()
        val targetBearing = _uiState.value.targetBearingDegrees

        // Course feedback (primary)
        if (targetBearing != null && bearingAvailable && courseErr != null) {
            val errMag = kotlin.math.abs(courseErr)
            if (errMag <= COURSE_DEADBAND_DEG) {
                if (now - lastHeartbeatAt >= HEARTBEAT_INTERVAL_MS) {
                    lastHeartbeatAt = now
                    haptics.onCourseHeartbeat()
                }
                lastCourseFeedbackAt = now
            } else {
                val interval = (OFF_COURSE_BASE_INTERVAL_MS + errMag * 12f).toLong().coerceIn(450L, 1400L)
                if (now - lastCourseFeedbackAt >= interval) {
                    lastCourseFeedbackAt = now
                    if (courseErr > 0f) haptics.courseBiasRight() else haptics.courseBiasLeft()
                }
                lastHeartbeatAt = 0L
            }
        }

        // Secondary: altitude / speed (lighter cadence, distinct pattern)
        val altBad = altErr != null && kotlin.math.abs(altErr) > ALT_WARN_M
        val spdBad = spdErr != null && kotlin.math.abs(spdErr) > SPEED_WARN_KMH
        if (altBad || spdBad) {
            if (now - lastAuxFeedbackAt >= AUX_INTERVAL_MS) {
                lastAuxFeedbackAt = now
                haptics.auxiliaryWarning()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLocationUpdates()
        haptics.cancel()
    }

    companion object {
        private const val MIN_SPEED_FOR_BEARING = 0.45f
        private const val COURSE_DEADBAND_DEG = 6f
        private const val ALT_WARN_M = 12.0
        private const val SPEED_WARN_KMH = 4f
        private const val HEARTBEAT_INTERVAL_MS = 2800L
        private const val OFF_COURSE_BASE_INTERVAL_MS = 520L
        private const val AUX_INTERVAL_MS = 4200L
    }
}
