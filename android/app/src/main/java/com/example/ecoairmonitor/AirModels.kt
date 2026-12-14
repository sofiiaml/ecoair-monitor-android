package com.example.ecoairmonitor

import com.google.gson.annotations.SerializedName

data class AirMetricsRequest(
    val pm25: Double,
    val pm10: Double,
    val co2: Double,
    val temperature: Double,
    val humidity: Double,
    @SerializedName("environment_type")
    val environmentType: String = "indoor"
)

data class AirAnalysisResponse(
    @SerializedName("request_id")
    val requestId: String = "",
    @SerializedName("risk_level")
    val riskLevel: String,
    @SerializedName("aqi_score")
    val aqiScore: Int = 0,
    @SerializedName("is_anomaly")
    val isAnomaly: Boolean,
    val confidence: Double,
    @SerializedName("is_uncertain")
    val isUncertain: Boolean = false,
    @SerializedName("confidence_note")
    val confidenceNote: String = "",
    @SerializedName("environment_type")
    val environmentType: String = "indoor",
    val recommendation: String,
    @SerializedName("processing_time_ms")
    val processingTimeMs: Double
)

data class AirHistoryItem(
    val timestamp: String,
    val pm25: Double,
    val pm10: Double,
    val co2: Double,
    val aqiScore: Int,
    val riskLevel: String,
    val isAnomaly: Boolean
)

sealed interface AirUiState {
    data object Idle : AirUiState
    data object Loading : AirUiState
    data class Success(val result: AirAnalysisResponse) : AirUiState
    data class Error(val message: String) : AirUiState
}