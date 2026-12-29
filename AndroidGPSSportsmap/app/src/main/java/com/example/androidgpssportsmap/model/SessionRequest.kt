package com.example.androidgpssportsmap.model

data class SessionRequest(
    val seesionTypeId: Int,
    val name: String,
    val fastPaceSecondsPerKilometer: Int,
    val slowPaceSecondsPerKilometer: Int,
    val clientEventId: String
)
