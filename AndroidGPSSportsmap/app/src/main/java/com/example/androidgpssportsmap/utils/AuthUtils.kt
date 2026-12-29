package com.example.androidgpssportsmap.utils

import android.content.Context
import com.example.androidgpssportsmap.model.RenewRefreshTokenRequest
import android.content.SharedPreferences
import android.util.Log
import com.example.androidgpssportsmap.api.Connection
import com.example.androidgpssportsmap.model.CredentialRequest
import com.google.gson.JsonElement
import com.google.gson.JsonObject


val JWTEXPIRE = 3600
val REFRESHEXPIRE = 86400

private lateinit var authPrefs: SharedPreferences
fun initAuthPrefs(context: Context) {
    authPrefs = context.getSharedPreferences(
        "auth",
        Context.MODE_PRIVATE
    )
}

fun isAuthenticated(): Boolean {
    return readToken("access_token") != ""
}

suspend fun renew(): Boolean {
    val accessToken = readToken("access_token")
    val refreshToken = readToken("refresh_token")

    if (accessToken.isEmpty() || refreshToken.isEmpty()) {
        return false
    }

    return try {
        Log.e("AUTH", "RENEW INTPROGRESS")
        val response = Connection.api.renewRefreshToken(
            authorization = "Bearer $accessToken",
            jwtExpiresInSeconds = JWTEXPIRE,
            refreshTokenExpiresInSeconds = REFRESHEXPIRE,
            body = RenewRefreshTokenRequest(
                jwt = accessToken,
                refreshToken = refreshToken
            )
        )
        Log.e("AUTH", "RENEW STILL")

        if (!response.isSuccessful) {
            false
        } else {
            val body = response.body() ?: return false
            saveTokens(body)
            true
        }
    } catch (e: Exception) {
        Log.e("AUTH", "Token renewal failed", e)
        true
    }
}
suspend fun register(email: String, password: String) {
    val response = Connection.api.register(
        jwtExpiresInSeconds = JWTEXPIRE,
        refreshTokenExpiresInSeconds = REFRESHEXPIRE,
        body = CredentialRequest(
            email = email,
            password = password
        )
    )

    saveTokens(response)
}

suspend fun login(email: String, password: String) {
    val response = Connection.api.login(
        jwtExpiresInSeconds = JWTEXPIRE,
        refreshTokenExpiresInSeconds = REFRESHEXPIRE,
        body = CredentialRequest(
            email = email,
            password = password
        )
    )
    saveTokens(response)
}

suspend fun logout() {
    if (readToken("access_token") == "") {
        authPrefs.edit().clear().apply()
        return
    }

    val body = JsonObject().apply {
        addProperty("refreshToken", readToken("refresh_token"))
    }

    Log.d("SUPERSECRET", "2")

    try {
        Log.d("SUPERSECRET", "3")

        val response = Connection.api.logout("Bearer ${readToken("access_token")}", body)

        Log.d("SUPERSECRET", "Logout status: ${response.code()}")
        Log.d("SUPERSECRET", "Logout successful: ${response.isSuccessful}")

    } catch (e: Exception) {
        Log.e("AUTH", "Server logout failed", e)
    } finally {
        Log.d("SUPERSECRET", "4")
        authPrefs.edit().clear().apply()
    }
}

private fun saveTokens(response: JsonElement) {
    val json = response.asJsonObject
    val access = checkNotNull(json.get("jwt")) { "No 'token' in reply" }
    val refresh = checkNotNull(json.get("refreshToken")) { "No 'refreshToken' in reply" }
    authPrefs.edit()
        .putString("access_token", access.asString)
        .putString("refresh_token", refresh.asString)
        .putLong("last_used", System.currentTimeMillis())
        .apply()
}

fun readToken(key: String): String {
    val value = authPrefs.getString(key, null) ?: return ""
    val now = System.currentTimeMillis()
    authPrefs.edit().putLong("last_used", now).apply()
    return value
}
