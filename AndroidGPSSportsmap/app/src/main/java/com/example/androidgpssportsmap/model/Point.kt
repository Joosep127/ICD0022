package com.example.androidgpssportsmap.model

data class Point(
    val latitude: Double,
    val longitude: Double,
    val recordedAt: String,
    val type: String, // LOC, WP, CP
    val accuracy: Int = 0,
    val id: Long = 0,
    val sessionId: String,
    var breakBefore: Boolean
)
