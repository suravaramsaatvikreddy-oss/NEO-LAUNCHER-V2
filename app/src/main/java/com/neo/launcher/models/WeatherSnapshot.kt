package com.neo.launcher.models

data class WeatherSnapshot(
    val city: String,
    val tempC: Int,
    val code: Int,
    val timeMs: Long
)
