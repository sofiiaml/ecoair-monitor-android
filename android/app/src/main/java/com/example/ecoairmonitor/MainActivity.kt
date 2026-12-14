package com.example.ecoairmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ecoairmonitor.data.local.AnalysisRecord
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
    val history by viewModel.historyRecords.collectAsState()
    val selectedRecord = viewModel.selectedRecord
    var showClearConfirmDialog by remember { mutableStateOf(false) }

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
        Text(
            text = "Контекст середовища:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("indoor" to "Оселя", "office" to "Офіс", "outdoor" to "Вулиця").forEach { (key, label) ->
                FilterChip(
                    selected = viewModel.selectedEnvironment == key,
                    onClick = { viewModel.selectedEnvironment = key },
                    label = { Text(label) }
                )
            }
        }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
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
                        if (res.isUncertain) {
                            Text(
                                text = "⚠ ${res.confidenceNote}",
                                color = Color(0xFFEF6C00),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (res.requestId.isNotBlank()) {
                            Text(
                                text = "ID запиту: ${res.requestId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Збережена історія (${history.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (history.isNotEmpty()) {
                TextButton(onClick = { showClearConfirmDialog = true }) {
                    Text("Очистити все")
                }
            }
        }

        if (history.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = "Історія перевірок порожня. Успішні результати аналізу автоматично зберігатимуться на пристрої.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            history.forEach { item ->
                HistoryRecordCard(
                    record = item,
                    onClick = { viewModel.openRecordDetails(item) },
                    onDeleteClick = { viewModel.deleteRecord(item.id) }
                )
            }
        }
    }

    // Діалог перегляду деталей обраного запису
    selectedRecord?.let { record ->
        RecordDetailsDialog(
            record = record,
            onDismiss = { viewModel.closeRecordDetails() },
            onDelete = { viewModel.deleteRecord(record.id) }
        )
    }

    // Діалог підтвердження очищення всієї історії
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Очистити історію?") },
            text = { Text("Усі збережені записи перевірок будуть видалені з локальної бази даних пристрою.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearHistory()
                        showClearConfirmDialog = false
                    }
                ) {
                    Text("Видалити все", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }
}

@Composable
private fun HistoryRecordCard(
    record: AnalysisRecord,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val itemColor = riskColor(record.riskLevel)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${record.id} • ${record.resultSummary}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = itemColor
                    )
                    Text(
                        text = record.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = record.inputSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${record.createdAt} • Натисніть для деталей",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onDeleteClick) {
                Text(
                    text = "✕",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RecordDetailsDialog(
    record: AnalysisRecord,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Деталі перевірки #${record.id}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Час збереження: ${record.createdAt}", style = MaterialTheme.typography.bodySmall)
                Text("Статус: ${record.status}", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Text("Вхідні параметри сенсорів:", fontWeight = FontWeight.SemiBold)
                Text("• PM2.5: ${record.pm25} мкг/м³")
                Text("• PM10: ${record.pm10} мкг/м³")
                Text("• CO₂: ${record.co2.toInt()} ppm")
                Text("• Температура: ${record.temperature} °C")
                Text("• Вологість: ${record.humidity} %")
                HorizontalDivider()
                Text("Результат AI-аналізу:", fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Рівень ризику: ${record.riskLevel} (AQI: ${record.aqiScore} / 500)",
                    color = riskColor(record.riskLevel),
                    fontWeight = FontWeight.Bold
                )
                Text("Аномалія сенсорів: ${if (record.isAnomaly) "Так" else "Ні"}")
                Text("Впевненість моделі: ${(record.confidence * 100).toInt()}% (${record.processingTimeMs} мс)")
                Text("Рекомендація: ${record.recommendation}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрити")
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text("Видалити запис", color = MaterialTheme.colorScheme.error)
            }
        }
    )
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