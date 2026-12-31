package com.example.androidgpssportsmap.utils

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng

private const val FOLLOW_INTERVAL_MS = 1_000L
private const val DEFAULT_ZOOM = 17f

/** Handles the map camera: my-location dot, compass and follow mode. */
class MapController(
    private val context: Context,
    private val map: GoogleMap,
    private val locationClient: FusedLocationProviderClient,
    private val onFollowChanged: (Boolean) -> Unit
) {
    private var isFollowing = false

    private val followCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            if (!isFollowing) return
            for (location in locationResult.locations) {
                val position = LatLng(location.latitude, location.longitude)
                map.animateCamera(CameraUpdateFactory.newLatLng(position))
            }
        }
    }

    init {
        map.uiSettings.isCompassEnabled = false
        map.uiSettings.isMyLocationButtonEnabled = false

        // Dragging the map by hand turns follow mode off
        map.setOnCameraMoveStartedListener { reason ->
            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                setFollowing(false)
            }
        }
    }

    /** Rotates the button with the map, and resets to north when tapped. */
    fun bindCompass(compassButton: View) {
        map.setOnCameraMoveListener {
            compassButton.rotation = -map.cameraPosition.bearing
        }

        compassButton.setOnClickListener {
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(map.cameraPosition)
                        .bearing(0f)
                        .tilt(0f)
                        .build()
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun showMyLocation() {
        if (!context.hasLocationPermission()) return

        map.isMyLocationEnabled = true

        locationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                val position = LatLng(location.latitude, location.longitude)
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(position, DEFAULT_ZOOM))
            }
        }
    }

    fun toggleFollow() = setFollowing(!isFollowing)

    /** Call from onStart to re-request updates if follow mode is on. */
    fun resumeFollowing() {
        if (isFollowing) startUpdates()
    }

    private fun setFollowing(enabled: Boolean) {
        isFollowing = enabled
        if (enabled) startUpdates() else locationClient.removeLocationUpdates(followCallback)
        onFollowChanged(enabled)
    }

    @SuppressLint("MissingPermission")
    private fun startUpdates() {
        if (!context.hasLocationPermission()) return

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            FOLLOW_INTERVAL_MS
        ).build()

        locationClient.requestLocationUpdates(request, followCallback, context.mainLooper)
    }
}
