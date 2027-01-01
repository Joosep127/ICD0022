package com.example.androidgpssportsmap.utils

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import com.example.androidgpssportsmap.api.Connection
import com.example.androidgpssportsmap.db.PointDbHelper
import com.example.androidgpssportsmap.model.Point
import com.example.androidgpssportsmap.model.SessionRequest
import com.google.gson.JsonObject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import org.json.JSONArray
import java.time.Instant
import kotlin.time.Clock
import kotlin.time.ExperimentalTime


private lateinit var pointDb: PointDbHelper
lateinit var sessionPrefs: SharedPreferences
fun initSessionPrefs(context: Context) {
    sessionPrefs = context.getSharedPreferences(
        "session",
        Context.MODE_PRIVATE
    )
    pointDb = PointDbHelper(context)
    QueueManager.init(context)
}

suspend fun getSessionTypes(): JSONArray? {
    try {
        val accessToken = readToken("access_token")
        val response = Connection.api.getRecordingTypes(
            authorization = "Bearer $accessToken"
        )

        if (response.isSuccessful) {
            return JSONArray(response.body()!!.toString())
        } else {
            Log.e("API", "getRecordingTypes failed: HTTP ${response.code()} - ${response}")
        }
    } catch (e: Exception) {
        Log.e("API", "getRecordingTypes error: ${e.message}", e)
    }
    return null
}

fun getLocTypes(): Boolean {
    sessionPrefs.edit()
        .putString("LOC", "00000000-0000-0000-0000-000000000001")
        .putString("WP", "00000000-0000-0000-0000-000000000002")
        .putString("CP", "00000000-0000-0000-0000-000000000003").apply()
    return true
}

suspend fun hasCurrent(): Boolean {
    val accessToken = readToken("access_token")

    val response = Connection.api.getCurrentRecording(
        authorization = "Bearer $accessToken"
    )


    return when (response.code()) {
        200 -> true
        204 -> false
        else -> {
            Log.e(
                "SUPERSECRET",
                "getCurrentRecording failed: ${response.code()}"
            )
            false
        }
    }
}

suspend fun getCurrent(): JsonObject? {
    val accessToken = readToken("access_token")

    val res = Connection.api.getCurrentRecording(
        authorization = "Bearer $accessToken"
    )
    val body = res.body() ?: return null
    return body.asJsonObject
}

@OptIn(ExperimentalUuidApi::class)
suspend fun startSession(name: String, sessionTypeId: Int, fpace: Int, space: Int): String? {
    if (!getLocTypes()) {
        return "Can't connect to server"
    } else if (hasCurrent()) {
        return "Has Current"
    }
    val sessionId = Uuid.random().toString()

    val res = Connection.api.startRecording(
        authorization = "Bearer ${readToken("access_token")}",
        body = SessionRequest(
            sessionTypeId = sessionTypeId,
            name = name,
            fastPaceSecondsPerKilometer = fpace,
            slowPaceSecondsPerKilometer = space,
            clientEventId = sessionId
        )
    )
    if (res.isSuccessful) {
        val body = res.body() ?: return null
        val json = body.asJsonObject
        sessionPrefs.edit()
            .putString("sessionId", json.get("id").toString())
            .putString("concurrencyToken", json.get("concurrencyToken").toString())
            .apply()
    }
    return null
}

@OptIn(ExperimentalTime::class)
suspend fun stopSession() {
    val json = getCurrent() ?: return
    val id = json.get("id")?.asString ?: return
    val body = JsonObject().apply {
        addProperty(
            "confirmedAt",
            Clock.System.now().toString()
        )
    }

    val res = Connection.api.stopRecording(
        authorization = "Bearer ${readToken("access_token")}",
        id = id.toString(),
        body = body
    )
}

fun forgetSession() {
    sessionPrefs.edit().clear().apply()
}


fun addPoint(point: Point): Long {
    return pointDb.insertPoint(point)
}

fun getPointsUpTo(id: Long): List<Point> {
    val sesId = sessionPrefs.getString("sessionId", null)
    if (sesId == null) {
        Log.d("ERROR", "Tried to save a point with no sessionId?")
    } else{
        return pointDb.getPointsAfter(sesId, id)
    }
    return emptyList()
}

@RequiresApi(Build.VERSION_CODES.O)
suspend fun get_time(): Long? {
    return try {
        val current = getCurrent() ?: return null

        val startedAt = current.get("startedAt")
            ?.asString ?: return null

        Instant.parse(startedAt).toEpochMilli()

    } catch (e: Exception) {
        Log.e("SESSION", "Failed to get session start time", e)
        null
    }
}

@RequiresApi(Build.VERSION_CODES.O)
fun recordPosition(
    name: String,
    latitude: Double? = null,
    longitude: Double? = null,
    accuracy: Float = 0.toFloat(),
    context: Context
): Long {

    if (name !in listOf("LOC", "WP", "CP")) {
        Log.e("ERROR", "Invalid point type: $name")
        return -1L
    }

    val sesId = sessionPrefs.getString("sessionId", null)

    if (sesId == null) {
        Log.e("ERROR", "Tried to save a point with no sessionId")
        return -1L
    }

    if (latitude == null || longitude == null) {
        if (
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e("ERROR", "Location permission not granted")
            return -1L
        }

        Log.e("ERROR", "Current location must be retrieved asynchronously")
        return -1L
    }

    val point = Point(
        latitude = latitude,
        longitude = longitude,
        recordedAt = java.time.Instant.now().toString(),
        type = name,
        accuracy = accuracy,
        sessionId = sesId,
        breakBefore = false
    )

    if (sessionPrefs.getBoolean("shouldBreak", false)) {
        sessionPrefs.edit().putBoolean("shouldBreak", false)
        point.breakBefore = true
    }
    if (filter(point)) {
        val rowId = addPoint(point)
        QueueManager.add(sesId, name, latitude, longitude, accuracy, point.breakBefore)
        return rowId
    }

    Log.e("ALERT", "Didn't pass the filter")
    return -1L
}
private const val MIN_DISTANCE_M = 5f   // smaller moves are treated as GPS jitter
private const val MAX_SPEED_MPS = 12f   // faster than this is treated as a GPS jump

private var lastAccepted: Point? = null
private var lastAcceptedTime = 0L

fun filter(point: Point): Boolean {
    if (point.latitude !in -90.0..90.0 ||
        point.longitude !in -180.0..180.0
    ) return false

    if (point.latitude == 0.0 && point.longitude == 0.0) return false

    if (point.type != "LOC") return true

    val now = SystemClock.elapsedRealtime()
    val previous = lastAccepted

    if (previous != null && previous.sessionId == point.sessionId) {
        val result = FloatArray(1)

        Location.distanceBetween(
            previous.latitude, previous.longitude,
            point.latitude, point.longitude,
            result
        )

        val distance = result[0]
        val seconds = (now - lastAcceptedTime) / 1000f

        if (distance < MIN_DISTANCE_M) return false

        if (seconds > 0f && distance / seconds > MAX_SPEED_MPS) {
            sessionPrefs.edit()
                .putBoolean("shouldBreak", true)
                .apply()

            return false
        }
    }

    lastAccepted = point
    lastAcceptedTime = now

    return true
}
