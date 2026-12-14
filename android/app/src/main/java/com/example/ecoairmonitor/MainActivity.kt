package com.example.ecoairmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ecoairmonitor.ui.theme.EcoAirMonitorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoAirMonitorTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    EcoAirScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun EcoAirScreen(
    modifier: Modifier = Modifier,
    viewModel: AirViewModel = viewModel()
) {
    val state = viewModel.uiState
    val history = viewModel.sessionHistory

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "EcoAir Monitor",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "AI-оцінка якості повітря та виявлення аномалій",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MetricInputField("PM2.5 (мкг/м³)", viewModel.pm25Input) { viewModel.pm25Input = it }
        MetricInputField("PM10 (мкг/м³)", viewModel.pm10Input) { viewModel.pm10Input = it }
        MetricInputField("CO₂ (ppm)", viewModel.co2Input) { viewModel.co2Input = it }
        MetricInputField("Температура (°C)", viewModel.tempInput) { viewModel.tempInput = it }
        MetricInputField("Вологість (%)", viewModel.humidityInput) { viewModel.humidityInput = it }

        Button(
            onClick = { viewModel.analyzeAir() },
            enabled = state !is AirUiState.Loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state is AirUiState.Loading) "Аналізуємо..." else "Проаналізувати повітря")
        }

        when (state) {
            is AirUiState.Idle -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Введіть параметри середовища та натисніть кнопку для отримання AI-оцінки.",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is AirUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is AirUiState.Success -> {
                val res = state.result
                val badgeColor = riskColor(res.riskLevel)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Рівень ризику: ${res.riskLevel}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                            Text(
                                text = "AQI: ${res.aqiScore} / 500",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                        Text("Аномалія сенсорів: ${if (res.isAnomaly) "Так (виявлено відхилення)" else "Ні"}")
                        Text("Впевненість AI: ${(res.confidence * 100).toInt()}% • Час: ${res.processingTimeMs} мс")
                        HorizontalDivider()
                        Text(text = res.recommendation, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AirUiState.Error -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(onClick = { viewModel.analyzeAir() }) {
                            Text("Спробувати ще раз")
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Історія перевірок за сесію (${history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { viewModel.clearHistory() }) {
                    Text("Очистити")
                }
            }

            history.forEach { item ->
                HistoryItemCard(item = item)
            }
        }
    }
}

@Composable
private fun HistoryItemCard(item: AirHistoryItem) {
    val itemColor = riskColor(item.riskLevel)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.timestamp} • ${item.riskLevel}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = itemColor
                )
                Text(
                    text = "AQI: ${item.aqiScore}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = itemColor
                )
            }
            Text(
                text = "PM2.5: ${item.pm25} | PM10: ${item.pm10} | CO₂: ${item.co2.toInt()} ppm" +
                        if (item.isAnomaly) " • Аномалія!" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun riskColor(riskLevel: String): Color {
    return when (riskLevel) {
        "Safe" -> Color(0xFF2E7D32)
        "Moderate" -> Color(0xFFEF6C00)
        else -> Color(0xFFC62828)
    }
}

@Composable
private fun MetricInputField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}