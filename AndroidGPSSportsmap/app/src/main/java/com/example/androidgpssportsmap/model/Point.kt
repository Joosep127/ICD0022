package com.example.androidgpssportsmap.model

data class Point(
    val latitude: Double,
    val longitude: Double,
    val recordedAt: String,
    val type: String, // LOC, WP, CP
    val accuracy: Float = 0.toFloat(),
    val id: Long = 0,
    val sessionId: String,
    var breakBefore: Boolean
)
