package com.example.ecoairmonitor.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class HistoryRepository(context: Context) {
    private val dbHelper = EcoAirDbHelper(context.applicationContext)

    private val _records = MutableStateFlow<List<AnalysisRecord>>(emptyList())
    val records: StateFlow<List<AnalysisRecord>> = _records.asStateFlow()

    suspend fun refresh() {
        val items = withContext(Dispatchers.IO) {
            dbHelper.getAllRecordsDesc()
        }
        _records.value = items
    }

    suspend fun saveCompletedAnalysis(record: AnalysisRecord) {
        // Зберігаємо тільки успішно завершені записи зі статусом "готово"
        if (record.status != "готово") return
        withContext(Dispatchers.IO) {
            dbHelper.insertRecord(record)
        }
        refresh()
    }

    suspend fun getDetails(id: Long): AnalysisRecord? {
        return withContext(Dispatchers.IO) {
            dbHelper.getRecordById(id)
        }
    }

    suspend fun deleteById(id: Long) {
        withContext(Dispatchers.IO) {
            dbHelper.deleteRecordById(id)
        }
        refresh()
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            dbHelper.clearAllRecords()
        }
        refresh()
    }
}