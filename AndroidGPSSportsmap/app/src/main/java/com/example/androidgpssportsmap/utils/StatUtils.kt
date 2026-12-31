package com.example.androidgpssportsmap.utils

import android.content.Context
import android.location.Location
import android.view.View
import android.widget.TextView
import com.example.androidgpssportsmap.R
import com.example.androidgpssportsmap.db.PointDbHelper
import com.example.androidgpssportsmap.model.Point
import java.util.Locale

private lateinit var statDb: PointDbHelper

fun initStatUtils(context: Context) {
    statDb = PointDbHelper(context.applicationContext)
}

private data class DistanceStats(
    val traveled: Float,
    val straight: Float
)

private fun distanceBetween(
    first: Point,
    second: Point
): Float {
    val result = FloatArray(1)

    Location.distanceBetween(
        first.latitude,
        first.longitude,
        second.latitude,
        second.longitude,
        result
    )

    return result[0]
}

/**
 * Calculates total traveled and straight-line distance.
 */
private fun calculateDistance(
    points: List<Point>
): DistanceStats {

    val locations = points.filter { it.type == "LOC" }

    if (locations.isEmpty()) {
        return DistanceStats(0f, 0f)
    }

    var traveled = 0f

    for (i in 1 until locations.size) {
        traveled += distanceBetween(
            locations[i - 1],
            locations[i]
        )
    }

    val straight = if (locations.size > 1) {
        distanceBetween(
            locations.first(),
            locations.last()
        )
    } else {
        0f
    }

    return DistanceStats(traveled, straight)
}

/**
 * Formats distance in metres or kilometres.
 */
private fun formatDistance(meters: Float): String {
    return if (meters >= 1000f) {
        String.format(Locale.US, "%.2f km", meters / 1000f)
    } else {
        String.format(Locale.US, "%.0f m", meters)
    }
}

/**
 * Formats elapsed milliseconds as HH:MM:SS.
 */
private fun formatTime(milliseconds: Long): String {

    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)

    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return String.format(
        Locale.US,
        "%02d:%02d:%02d",
        hours,
        minutes,
        seconds
    )
}

/**
 * Calculates average pace in minutes per kilometre.
 */
private fun formatPace(
    distanceMeters: Float,
    elapsedMillis: Long
): String {

    if (distanceMeters <= 0f) return "--"

    val kilometers = distanceMeters / 1000f
    val totalMinutes = elapsedMillis / 60000f

    val pace = totalMinutes / kilometers

    if (!pace.isFinite() || pace < 0f) return "--"

    val totalSeconds = (pace * 60).toInt()

    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return String.format(
        Locale.US,
        "%d:%02d min/km",
        minutes,
        seconds
    )
}

/**
 * Finds the most recent checkpoint or waypoint.
 */
private fun getLastReference(
    points: List<Point>,
    type: String
): Point? {
    return points.lastOrNull { it.type == type }
}

/**
 * Calculates statistics starting from a reference point.
 */
private fun calculateReferenceStats(
    points: List<Point>,
    reference: Point
): DistanceStats {

    val locations = points.filter {
        it.type == "LOC" && it.id > reference.id
    }

    val traveledPoints = listOf(reference) + locations

    val traveled = calculateDistance(traveledPoints).traveled

    val straight = if (locations.isNotEmpty()) {
        distanceBetween(reference, locations.last())
    } else {
        0f
    }

    return DistanceStats(traveled, straight)
}

/**
 * Updates all statistics displayed in the XML.
 *
 * sessionStartTimeMillis should be the timestamp recorded
 * when the session started, using System.currentTimeMillis().
 */
fun updateStats(
    root: View,
    sessionStartTimeMillis: Long
) {

    val context = root.context

    if (!::statDb.isInitialized) {
        initStatUtils(context)
    }

    val sessionId = sessionPrefs.getString("sessionId", null)

    if (sessionId == null) return

    val points = statDb.getAllPoints(sessionId)

    val overall = calculateDistance(points)

    val elapsed = (
            System.currentTimeMillis() - sessionStartTimeMillis
            ).coerceAtLeast(0)

    // Overall statistics

    val view = root.findViewById<TextView>(R.id.elapsed_time)

    checkNotNull(view) {
        "Missing TextView: elapsed_time"
    }

    view.text = formatTime(elapsed)

    root.findViewById<TextView>(
        R.id.distance_traveled
    ).text = "Distance: ${formatDistance(overall.traveled)}"

    root.findViewById<TextView>(
        R.id.straight_line_distance
    ).text = "Straight-line: ${formatDistance(overall.straight)}"

    root.findViewById<TextView>(
        R.id.current_pace
    ).text = "Average pace: ${formatPace(overall.traveled, elapsed)}"


    // Last checkpoint statistics

    val lastCP = getLastReference(points, "CP")

    if (lastCP != null) {

        val cpStats = calculateReferenceStats(points, lastCP)

        root.findViewById<TextView>(
            R.id.cp_distance_traveled
        ).text = "Traveled: ${formatDistance(cpStats.traveled)}"

        root.findViewById<TextView>(
            R.id.cp_straight_distance
        ).text = "Straight: ${formatDistance(cpStats.straight)}"

        root.findViewById<TextView>(
            R.id.cp_time
        ).text = "Time: --"

        root.findViewById<TextView>(
            R.id.cp_pace
        ).text = "Pace: --"

    } else {
        root.findViewById<TextView>(
            R.id.cp_distance_traveled
        ).text = "Traveled: --"

        root.findViewById<TextView>(
            R.id.cp_straight_distance
        ).text = "Straight: --"

        root.findViewById<TextView>(
            R.id.cp_time
        ).text = "Time: --"

        root.findViewById<TextView>(
            R.id.cp_pace
        ).text = "Pace: --"
    }


    // Last waypoint statistics

    val lastWP = getLastReference(points, "WP")

    if (lastWP != null) {

        val wpStats = calculateReferenceStats(points, lastWP)

        root.findViewById<TextView>(
            R.id.wp_distance_traveled
        ).text = "Traveled: ${formatDistance(wpStats.traveled)}"

        root.findViewById<TextView>(
            R.id.wp_straight_distance
        ).text = "Straight: ${formatDistance(wpStats.straight)}"

        root.findViewById<TextView>(
            R.id.wp_time
        ).text = "Time: --"

        root.findViewById<TextView>(
            R.id.wp_pace
        ).text = "Pace: --"

    } else {
        root.findViewById<TextView>(
            R.id.wp_distance_traveled
        ).text = "Traveled: --"

        root.findViewById<TextView>(
            R.id.wp_straight_distance
        ).text = "Straight: --"

        root.findViewById<TextView>(
            R.id.wp_time
        ).text = "Time: --"

        root.findViewById<TextView>(
            R.id.wp_pace
        ).text = "Pace: --"
    }
}

fun resetStats(root: View) {

    root.findViewById<TextView>(R.id.elapsed_time)?.text = "00:00:00"

    // Overall statistics
    root.findViewById<TextView>(R.id.distance_traveled)?.text = "Distance: --"
    root.findViewById<TextView>(R.id.straight_line_distance)?.text = "Straight-line: --"
    root.findViewById<TextView>(R.id.current_pace)?.text = "Average pace: --"

    // Checkpoint statistics
    root.findViewById<TextView>(R.id.cp_distance_traveled)?.text = "Traveled: --"
    root.findViewById<TextView>(R.id.cp_straight_distance)?.text = "Straight: --"
    root.findViewById<TextView>(R.id.cp_time)?.text = "Time: --"
    root.findViewById<TextView>(R.id.cp_pace)?.text = "Pace: --"

    // Waypoint statistics
    root.findViewById<TextView>(R.id.wp_distance_traveled)?.text = "Traveled: --"
    root.findViewById<TextView>(R.id.wp_straight_distance)?.text = "Straight: --"
    root.findViewById<TextView>(R.id.wp_time)?.text = "Time: --"
    root.findViewById<TextView>(R.id.wp_pace)?.text = "Pace: --"
}