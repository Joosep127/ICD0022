package com.example.androidgpssportsmap.model

data class RenewRefreshTokenRequest(
    val jwt: String,
    val refreshToken: String
)