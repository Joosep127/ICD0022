package com.example.androidgpssportsmap.utils

import android.graphics.Color
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions

/** Draws the recorded route, checkpoints and waypoints on the map. */
class RouteRenderer(private val map: GoogleMap) {

    private var routePolyline: Polyline? = null
    private val routeCoordinates = mutableListOf<LatLng>()
    private val checkpointMarkers = mutableListOf<Marker>()
    private val waypointMarkers = mutableListOf<Marker>()
    private var latestWaypoint: Marker? = null
    private var lastDrawnId = -1L

    fun reset() {
        routePolyline?.remove()
        routePolyline = null

        checkpointMarkers.forEach { it.remove() }
        checkpointMarkers.clear()

        waypointMarkers.forEach { it.remove() }
        waypointMarkers.clear()

        latestWaypoint?.remove()
        latestWaypoint = null

        routeCoordinates.clear()
        lastDrawnId = 0L
    }

    /** Draws only the points added since the last call. */
    fun update(showAllWps: Boolean = false) {
        val drawPoints = getPointsUpTo(lastDrawnId)
        if (drawPoints.isEmpty()) return

        val polyline = routePolyline ?: map.addPolyline(
            PolylineOptions()
                .color(Color.BLUE)
                .width(8f)
                .geodesic(false)
        ).also { routePolyline = it }

        for (point in drawPoints) {
            val position = LatLng(point.latitude, point.longitude)

            when (point.type) {
                "LOC" -> {
                    routeCoordinates.add(position)
                    polyline.points = routeCoordinates
                }

                "CP" -> addMarker(position, "Checkpoint", BitmapDescriptorFactory.HUE_RED)
                    ?.let { checkpointMarkers.add(it) }

                "WP" -> if (showAllWps) {
                    addMarker(position, "Waypoint", BitmapDescriptorFactory.HUE_GREEN)
                        ?.let { waypointMarkers.add(it) }
                } else {
                    latestWaypoint?.remove()
                    latestWaypoint =
                        addMarker(position, "Latest waypoint", BitmapDescriptorFactory.HUE_GREEN)
                }
            }

            lastDrawnId = point.id
        }
    }

    private fun addMarker(position: LatLng, title: String, hue: Float): Marker? =
        map.addMarker(
            MarkerOptions()
                .position(position)
                .title(title)
                .icon(BitmapDescriptorFactory.defaultMarker(hue))
        )
}
