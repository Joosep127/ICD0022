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


    val response = Connection.api.renewRefreshToken(
        authorization = "Bearer $accessToken",
        jwtExpiresInSeconds = JWTEXPIRE,
        refreshTokenExpiresInSeconds = REFRESHEXPIRE,
        body = RenewRefreshTokenRequest(
            jwt = accessToken,
            refreshToken = refreshToken
        )
    )
    if (response.isSuccessful) {
        saveTokens(response.body()!!)
        return true
    }
    return false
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
    val body = JsonObject()
    body.addProperty("refreshToken", readToken("refresh_token"))
    try {
        Connection.api.logout(body)
    } finally {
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
