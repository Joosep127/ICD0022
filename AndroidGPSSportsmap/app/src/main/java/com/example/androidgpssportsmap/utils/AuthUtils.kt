package com.example.androidgpssportsmap.utils

import android.content.Context
import com.example.androidgpssportsmap.model.RenewRefreshTokenRequest
import android.content.SharedPreferences
import com.example.androidgpssportsmap.api.Connection
import com.example.androidgpssportsmap.model.CredentialRequest
import com.google.gson.JsonElement
import com.google.gson.JsonObject


val JWTEXPIRE = 3600
val REFRESHEXPIRE = 86400

lateinit var prefs: SharedPreferences
fun initPrefs(context: Context) {
    prefs = context.getSharedPreferences(
        "auth",
        Context.MODE_PRIVATE
    )
}

fun isAuthenticated(): Boolean {
    return readToken("access_token") != ""
}

suspend fun renew() {
    val accessToken = readToken("access_token")
    val refreshToken = readToken("refresh_token")

    if (accessToken.isEmpty() || refreshToken.isEmpty()) {
        return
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

    saveTokens(response)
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
        prefs.edit().clear().apply()
    }
}

private fun saveTokens(response: JsonElement) {
    val json = response.asJsonObject
    val access = checkNotNull(json.get("jwt")) { "No 'token' in reply" }
    val refresh = checkNotNull(json.get("refreshToken")) { "No 'refreshToken' in reply" }
    prefs.edit()
        .putString("access_token", access.asString)
        .putString("refresh_token", refresh.asString)
        .putLong("last_used", System.currentTimeMillis())
        .apply()
}

private fun readToken(key: String): String {
    val value = prefs.getString(key, null) ?: return ""
    val now = System.currentTimeMillis()
    prefs.edit().putLong("last_used", now).apply()
    return value
}
