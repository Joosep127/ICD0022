package com.example.androidgpssportsmap.model

data class Point(
    val latitude: Double,
    val longitude: Double,
    val type: String, // LOC, WP, CP
    val id: Long = 0,
    val sessionId: String
)
