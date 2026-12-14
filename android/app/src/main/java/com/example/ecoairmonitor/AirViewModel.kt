package com.example.ecoairmonitor

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ecoairmonitor.data.local.AnalysisRecord
import com.example.ecoairmonitor.data.local.HistoryRepository
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AirViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HistoryRepository(application)

    var pm25Input by mutableStateOf("18.5")
    var pm10Input by mutableStateOf("28.0")
    var co2Input by mutableStateOf("650")
    var tempInput by mutableStateOf("22.0")
    var humidityInput by mutableStateOf("45.0")

    var uiState by mutableStateOf<AirUiState>(AirUiState.Idle)
        private set
    var selectedEnvironment by mutableStateOf("indoor")
    val historyRecords: StateFlow<List<AnalysisRecord>> = repository.records

    var selectedRecord by mutableStateOf<AnalysisRecord?>(null)
        private set

    init {
        viewModelScope.launch {
            repository.refresh()
        }
    }

    fun analyzeAir() {
        val pm25 = pm25Input.replace(',', '.').toDoubleOrNull()
        val pm10 = pm10Input.replace(',', '.').toDoubleOrNull()
        val co2 = co2Input.replace(',', '.').toDoubleOrNull()
        val temp = tempInput.replace(',', '.').toDoubleOrNull()
        val hum = humidityInput.replace(',', '.').toDoubleOrNull()

        if (pm25 == null || pm10 == null || co2 == null || temp == null || hum == null) {
            uiState = AirUiState.Error("Заповніть усі поля коректними числовими значеннями.")
            return
        }

        if (pm25 !in 0.0..1000.0 || pm10 !in 0.0..1500.0 || co2 !in 300.0..10000.0 ||
            temp !in -40.0..60.0 || hum !in 0.0..100.0
        ) {
            uiState = AirUiState.Error("Значення виходять за межі допустимих діапазонів сенсорів.")
            return
        }

        viewModelScope.launch {
            uiState = AirUiState.Loading
            try {
                val response = RetrofitClient.api.analyzeAir(
                    AirMetricsRequest(pm25, pm10, co2, temp, hum, selectedEnvironment)
                )

                // Валідація повноти відповіді перед збереженням у локальну БД
                if (response.riskLevel.isBlank() || response.aqiScore !in 0..500) {
                    uiState = AirUiState.Error("Отримано неповну відповідь від сервера.")
                    return@launch
                }

                uiState = AirUiState.Success(response)

                val createdAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                val envLabel = when (selectedEnvironment) {
                    "office" -> "Офіс"
                    "outdoor" -> "Вулиця"
                    else -> "Оселя"
                }
                val record = AnalysisRecord(
                    createdAt = createdAt,
                    inputSummary = "[$envLabel] PM2.5: $pm25 | PM10: $pm10 | CO₂: ${co2.toInt()} ppm",
                    resultSummary = "${response.riskLevel} (AQI: ${response.aqiScore})",
                    status = "готово",
                    pm25 = pm25,
                    pm10 = pm10,
                    co2 = co2,
                    temperature = temp,
                    humidity = hum,
                    riskLevel = response.riskLevel,
                    aqiScore = response.aqiScore,
                    isAnomaly = response.isAnomaly,
                    confidence = response.confidence,
                    recommendation = response.recommendation,
                    processingTimeMs = response.processingTimeMs
                )
                repository.saveCompletedAnalysis(record)
            } catch (e: HttpException) {
                uiState = AirUiState.Error("Помилка сервера (HTTP ${e.code()}). Перевірте введені дані.")
            } catch (e: IOException) {
                uiState = AirUiState.Error("Сервер недоступний. Перевірте, чи запущено FastAPI backend.")
            } catch (e: JsonSyntaxException) {
                uiState = AirUiState.Error("Отримано некоректний формат відповіді від сервера.")
            } catch (e: Exception) {
                uiState = AirUiState.Error("Невідома помилка під час виконання запиту.")
            }
        }
    }

    fun openRecordDetails(record: AnalysisRecord) {
        selectedRecord = record
    }

    fun closeRecordDetails() {
        selectedRecord = null
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteById(id)
            if (selectedRecord?.id == id) {
                selectedRecord = null
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAll()
            selectedRecord = null
        }
    }
}