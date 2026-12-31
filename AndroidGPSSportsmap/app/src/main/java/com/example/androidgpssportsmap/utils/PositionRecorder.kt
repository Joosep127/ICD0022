package com.example.androidgpssportsmap.utils

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority

private const val RECORDING_INTERVAL_MS = 10_000L

/** Saves a "LOC" point every few seconds while a movement is active. */
class PositionRecorder(
    private val context: Context,
    private val locationClient: FusedLocationProviderClient,
    private val onPointSaved: () -> Unit
) {
    private var isRecording = false
    private var lastRecordingTime = 0L

    private val request = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        RECORDING_INTERVAL_MS
    )
        .setMinUpdateIntervalMillis(RECORDING_INTERVAL_MS)
        .build()

    private val callback = object : LocationCallback() {
        @RequiresApi(Build.VERSION_CODES.O)
        override fun onLocationResult(locationResult: LocationResult) {
            Log.d("Recording", "AAAAAAAa")
            if (!isRecording) return
            val location = locationResult.lastLocation ?: return
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - lastRecordingTime < RECORDING_INTERVAL_MS) return
            lastRecordingTime = currentTime
            try {
                val id = recordPosition(
                    name = "LOC",
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy.toInt(),
                    context = context
                )
                if (id != -1L) onPointSaved()
            } catch (e: Exception) {
                Log.e("GPS", "Position recording failed", e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRecording || !context.hasLocationPermission()) return

        lastRecordingTime = 0L
        isRecording = true
        locationClient.requestLocationUpdates(request, callback, context.mainLooper)
    }

    fun stop() {
        if (!isRecording) return

        locationClient.removeLocationUpdates(callback)
        isRecording = false
    }
}
