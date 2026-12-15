package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.compose.runtime.Immutable
import com.example.model.AccelCurveEvaluator
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GpsSignalStatus {
    PERMISSION_REQUIRED,
    PROVIDER_DISABLED,
    SEARCHING,
    LOCKED
}

@Immutable
data class GpsTelemetryState(
    val speedMetersPerSecond: Float = 0f,
    val accelerationG: Float = 0f,
    val speedAccuracyMps: Float? = null,
    val horizontalAccuracyMeters: Float? = null,
    val hasSpeedReading: Boolean = false,
    val status: GpsSignalStatus = GpsSignalStatus.PERMISSION_REQUIRED,
    val lastUpdateTimestampMs: Long = 0L
)

/**
 * Streams real-time vehicle speed and longitudinal acceleration (in g's)
 * from Google Play Services FusedLocationProviderClient.
 */
class GpsSpeedTracker(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _state = MutableStateFlow(GpsTelemetryState())
    val state: StateFlow<GpsTelemetryState> = _state.asStateFlow()

    private var active = false
    private var prevSpeedMps: Float? = null
    private var prevElapsedNanos: Long? = null
    private var smoothedAccelG: Float = 0f

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            val speedMps = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else 0f
            val nowNanos = location.elapsedRealtimeNanos

            val prevV = prevSpeedMps
            val prevT = prevElapsedNanos
            if (location.hasSpeed() && prevV != null && prevT != null) {
                val dtSeconds = (nowNanos - prevT) / 1_000_000_000f
                if (dtSeconds in 0.1f..5.0f) {
                    val rawAccelG = ((speedMps - prevV) / dtSeconds) / AccelCurveEvaluator.STANDARD_GRAVITY_MPS2
                    smoothedAccelG += 0.45f * (rawAccelG - smoothedAccelG)
                } else if (dtSeconds > 5.0f) {
                    smoothedAccelG = 0f
                }
            } else {
                smoothedAccelG = 0f
            }

            if (location.hasSpeed()) {
                prevSpeedMps = speedMps
                prevElapsedNanos = nowNanos
            }

            val speedAcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasSpeedAccuracy()) {
                location.speedAccuracyMetersPerSecond
            } else {
                null
            }
            _state.value = GpsTelemetryState(
                speedMetersPerSecond = speedMps,
                accelerationG = smoothedAccelG,
                speedAccuracyMps = speedAcc,
                horizontalAccuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                hasSpeedReading = location.hasSpeed(),
                status = GpsSignalStatus.LOCKED,
                lastUpdateTimestampMs = System.currentTimeMillis()
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun start(hasLocationPermission: Boolean) {
        if (!hasLocationPermission) {
            active = false
            _state.value = _state.value.copy(status = GpsSignalStatus.PERMISSION_REQUIRED)
            return
        }

        val gpsEnabled = runCatching {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(true)

        if (!gpsEnabled) {
            _state.value = _state.value.copy(status = GpsSignalStatus.PROVIDER_DISABLED)
        } else if (_state.value.status != GpsSignalStatus.LOCKED) {
            _state.value = _state.value.copy(status = GpsSignalStatus.SEARCHING)
        }

        if (active) return
        active = true

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 300L)
            .setMinUpdateIntervalMillis(150L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }
    }

    fun stop() {
        if (!active) return
        active = false
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
    }
}
