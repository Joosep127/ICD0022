package com.example.androidgpssportsmap.utils

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.androidgpssportsmap.api.Connection
import com.example.androidgpssportsmap.model.SessionRequest
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import org.json.JSONArray
import org.json.JSONObject

lateinit var sessionPrefs: SharedPreferences
fun initSessionPrefs(context: Context) {
    sessionPrefs = context.getSharedPreferences(
        "session",
        Context.MODE_PRIVATE
    )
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
            Log.d("API", readToken("access_token"))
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
    if (sessionPrefs.getString("sessionId", null) != null) {
        return true
    }

    val accessToken = readToken("access_token")

    val response = Connection.api.getCurrentRecording(
        authorization = "Bearer $accessToken"
    )

    Log.d("SUPERSECRET", "Current recording status: ${response.code()}")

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
    val sessionId = sessionPrefs.getString("sessionId", null)
        ?: return null

    val accessToken = readToken("access_token")

    return Connection.api.getRecording(
        authorization = "Bearer $accessToken",
        id = sessionId
    ).asJsonObject
}

@OptIn(ExperimentalUuidApi::class)
suspend fun startSession(name: String, sessionTypeId: Int, fpace: Int, space: Int): String? {
    if (!getLocTypes()) {
        return "Can't connect to server"
    } else if (hasCurrent()) {
        return "Has Current"
    }
    val sessionId = Uuid.random().toString()
    sessionPrefs.edit()
        .putString("sessionId", sessionId)
        .apply()

    Log.d("SUPERSECRET", sessionId)
    val res = Connection.api.startRecording(
        authorization = "Bearer ${readToken("access_token")}",
        body = SessionRequest(
            seesionTypeId = sessionTypeId,
            name = name,
            fastPaceSecondsPerKilometer = fpace,
            slowPaceSecondsPerKilometer = space,
            clientEventId = sessionId
        )
    )

    Log.d("SUPERSECRET", res.toString())

    return null
}

fun forgetSession() {}