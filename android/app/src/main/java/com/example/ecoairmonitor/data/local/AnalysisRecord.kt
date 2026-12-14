package com.example.ecoairmonitor.data.local

data class AnalysisRecord(
    val id: Long = 0L,
    val createdAt: String,
    val inputSummary: String,
    val resultSummary: String,
    val status: String = "готово",
    // Детальні вхідні дані
    val pm25: Double,
    val pm10: Double,
    val co2: Double,
    val temperature: Double,
    val humidity: Double,
    // Детальний результат AI
    val riskLevel: String,
    val aqiScore: Int,
    val isAnomaly: Boolean,
    val confidence: Double,
    val recommendation: String,
    val processingTimeMs: Double
)