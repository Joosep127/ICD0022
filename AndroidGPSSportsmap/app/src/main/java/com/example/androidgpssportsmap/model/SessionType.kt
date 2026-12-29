package com.example.androidgpssportsmap.model

data class SessionType(
    val id: Int,
    val movementType: String,
    val name: String,
    val localizationKey: String,
    val fastPaceSecondsPerKilometer: Int,
    val slowPaceSecondsPerKilometer: Int
) {
    override fun toString(): String {
        return name
    }
}
