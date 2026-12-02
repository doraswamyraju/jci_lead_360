package com.jci2027.lead360.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.jci2027.lead360.network.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Live Location Tracking & Distance Service
 * Mirrors iOS LocationTrackingService.swift:
 * - Tracks current user GPS coordinates via FusedLocationProviderClient
 * - Persists opt-in live sharing toggle in SharedPreferences ("is_location_sharing_active")
 * - Syncs PUT /api/members/{id} when sharing is toggled or location updates
 * - Formats geodesic distance ("350 m away" / "1.4 km away")
 */
object LocationTrackingService {
    private const val PREFS_NAME = "lead360_auth_prefs"
    private const val KEY_LOCATION_SHARING = "is_location_sharing_active"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentUserLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val currentUserLocation: StateFlow<Pair<Double, Double>?> = _currentUserLocation.asStateFlow()

    private val _isLocationSharingActive = MutableStateFlow(false)
    val isLocationSharingActive: StateFlow<Boolean> = _isLocationSharingActive.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private var fusedClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private var activeToken: String? = null
    private var activeMemberId: String? = null
    private var lastSyncedAtMs: Long = 0L

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _isLocationSharingActive.value = prefs.getBoolean(KEY_LOCATION_SHARING, false)
        _hasLocationPermission.value = checkPermission(context)
    }

    fun checkPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val granted = fine || coarse
        _hasLocationPermission.value = granted
        return granted
    }

    @SuppressLint("MissingPermission")
    fun startTracking(context: Context, token: String? = null, memberId: String? = null) {
        if (token != null) activeToken = token
        if (memberId != null) activeMemberId = memberId
        if (!checkPermission(context)) return

        val client = fusedClient ?: LocationServices.getFusedLocationProviderClient(context.applicationContext).also {
            fusedClient = it
        }

        // Immediately grab last known location for fast UI distance badges
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onNewLocation(loc)
            }
        }

        if (locationCallback != null) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
            .setMinUpdateIntervalMillis(8_000L)
            .setMinUpdateDistanceMeters(25f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { onNewLocation(it) }
            }
        }
        locationCallback = callback
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    private fun onNewLocation(loc: Location) {
        _currentUserLocation.value = loc.latitude to loc.longitude
        val now = System.currentTimeMillis()
        if (_isLocationSharingActive.value && now - lastSyncedAtMs > 15_000L) {
            val t = activeToken
            val mId = activeMemberId
            if (!t.isNullOrBlank() && !mId.isNullOrBlank()) {
                lastSyncedAtMs = now
                syncLocationToServer(t, mId, loc.latitude, loc.longitude, isSharing = true)
            }
        }
    }

    fun stopTracking() {
        locationCallback?.let { cb ->
            fusedClient?.removeLocationUpdates(cb)
        }
        locationCallback = null
    }

    fun toggleLocationSharing(
        context: Context,
        token: String,
        currentMemberId: String?,
        enabled: Boolean,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _isLocationSharingActive.value = enabled
        prefs.edit().putBoolean(KEY_LOCATION_SHARING, enabled).apply()
        activeToken = token
        activeMemberId = currentMemberId

        if (enabled) {
            startTracking(context, token, currentMemberId)
            val loc = _currentUserLocation.value
            if (loc != null && !currentMemberId.isNullOrBlank()) {
                syncLocationToServer(token, currentMemberId, loc.first, loc.second, true, onComplete)
            } else {
                onComplete?.invoke(true)
            }
        } else {
            stopTracking()
            if (!currentMemberId.isNullOrBlank()) {
                syncLocationToServer(token, currentMemberId, 0.0, 0.0, false, onComplete)
            } else {
                onComplete?.invoke(false)
            }
        }
    }

    private fun syncLocationToServer(
        token: String,
        memberId: String,
        lat: Double,
        lng: Double,
        isSharing: Boolean,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        scope.launch {
            try {
                val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date())
                val payload = mapOf<String, Any>(
                    "lat" to lat,
                    "lng" to lng,
                    "isLocationSharingEnabled" to isSharing,
                    "lastLocationUpdated" to iso
                )
                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                ApiClient.service.updateMemberLocation(auth, memberId, payload)
                onComplete?.invoke(isSharing)
            } catch (_: Exception) {
                onComplete?.invoke(isSharing)
            }
        }
    }

    fun distanceFormatted(targetLat: Double?, targetLng: Double?): String? {
        if (targetLat == null || targetLng == null || (targetLat == 0.0 && targetLng == 0.0)) return null
        val userLoc = _currentUserLocation.value ?: return null
        val results = FloatArray(1)
        Location.distanceBetween(userLoc.first, userLoc.second, targetLat, targetLng, results)
        val meters = results[0]
        return if (meters < 1000f) {
            "${meters.toInt()} m away"
        } else {
            String.format(Locale.US, "%.1f km away", meters / 1000f)
        }
    }
}
