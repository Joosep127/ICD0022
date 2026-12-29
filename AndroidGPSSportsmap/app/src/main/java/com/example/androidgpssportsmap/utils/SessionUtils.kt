package com.example.androidgpssportsmap.utils

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.androidgpssportsmap.api.Connection
import com.example.androidgpssportsmap.model.SessionRequest
import com.google.gson.JsonObject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

lateinit var sessionPrefs: SharedPreferences
fun initSessionPrefs(context: Context) {
    sessionPrefs = context.getSharedPreferences(
        "session",
        Context.MODE_PRIVATE
    )
}

suspend fun getSessionTypes(): JsonObject? {
    try {
        val response = Connection.api.getRecordingTypes(authorization = readToken("access_token"))

        if (response.isSuccessful) {
            return response.body()!!.asJsonObject
        } else {
            Log.e("API", "getRecordingTypes failed: HTTP ${response.code()} - ${response}")
        }
    } catch (e: Exception) {
        Log.e("API", "getRecordingTypes error: ${e.message}", e)
    }
    return null
}

suspend fun getLocTypes(): Boolean {
    sessionPrefs.edit()
        .putString("LOC", "00000000-0000-0000-0000-000000000001")
        .putString("WP", "00000000-0000-0000-0000-000000000002")
        .putString("CP", "00000000-0000-0000-0000-000000000003")
    return true
}

suspend fun hasCurrent(): Boolean {
    if (sessionPrefs.getString("sessionId", null) != null) {
        return true
    }
    val json = Connection.api.getCurrentRecording(authorization = readToken("access_token")).asJsonObject
    if (json.size() == 0) {
        return false
    }
    return true
}

@OptIn(ExperimentalUuidApi::class)
suspend fun startSession(name: String, sessionTypeId: Int, fpace: Int, space: Int): String? {
    if (!getLocTypes()) {
        return "Can't connect to server"
    } else if (hasCurrent()) {
        return null
    }
    renew()
    val sessionId = Uuid.random().toString()
    sessionPrefs.edit().putString("sessionId", sessionId)

    Connection.api.startRecording(
        authorization = readToken("access_token"),
        body = SessionRequest(
            seesionTypeId = sessionTypeId,
            name = name,
            fastPaceSecondsPerKilometer = fpace,
            slowPaceSecondsPerKilometer = space,
            clientEventId = sessionId
        )
    )

    return null
}

fun forgetSession() {}