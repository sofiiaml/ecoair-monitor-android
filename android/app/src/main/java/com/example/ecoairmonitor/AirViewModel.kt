package com.example.ecoairmonitor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AirViewModel : ViewModel() {
    var pm25Input by mutableStateOf("18.5")
    var pm10Input by mutableStateOf("28.0")
    var co2Input by mutableStateOf("650")
    var tempInput by mutableStateOf("22.0")
    var humidityInput by mutableStateOf("45.0")

    var uiState by mutableStateOf<AirUiState>(AirUiState.Idle)
        private set

    var sessionHistory by mutableStateOf<List<AirHistoryItem>>(emptyList())
        private set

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
                    AirMetricsRequest(pm25, pm10, co2, temp, hum)
                )
                uiState = AirUiState.Success(response)

                val currentTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                val newItem = AirHistoryItem(
                    timestamp = currentTime,
                    pm25 = pm25,
                    pm10 = pm10,
                    co2 = co2,
                    aqiScore = response.aqiScore,
                    riskLevel = response.riskLevel,
                    isAnomaly = response.isAnomaly
                )
                sessionHistory = (listOf(newItem) + sessionHistory).take(10)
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

    fun clearHistory() {
        sessionHistory = emptyList()
    }
}