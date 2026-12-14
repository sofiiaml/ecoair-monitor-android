package com.example.ecoairmonitor.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class EcoAirDbHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    companion object {
        private const val DATABASE_NAME = "ecoair_history.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_NAME = "analysis_history"

        private const val COL_ID = "id"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_INPUT_SUMMARY = "input_summary"
        private const val COL_RESULT_SUMMARY = "result_summary"
        private const val COL_STATUS = "status"
        private const val COL_PM25 = "pm25"
        private const val COL_PM10 = "pm10"
        private const val COL_CO2 = "co2"
        private const val COL_TEMP = "temperature"
        private const val COL_HUMIDITY = "humidity"
        private const val COL_RISK_LEVEL = "risk_level"
        private const val COL_AQI_SCORE = "aqi_score"
        private const val COL_IS_ANOMALY = "is_anomaly"
        private const val COL_CONFIDENCE = "confidence"
        private const val COL_RECOMMENDATION = "recommendation"
        private const val COL_PROC_TIME = "processing_time_ms"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableSql = """
            CREATE TABLE $TABLE_NAME (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CREATED_AT TEXT NOT NULL,
                $COL_INPUT_SUMMARY TEXT NOT NULL,
                $COL_RESULT_SUMMARY TEXT NOT NULL,
                $COL_STATUS TEXT NOT NULL,
                $COL_PM25 REAL NOT NULL,
                $COL_PM10 REAL NOT NULL,
                $COL_CO2 REAL NOT NULL,
                $COL_TEMP REAL NOT NULL,
                $COL_HUMIDITY REAL NOT NULL,
                $COL_RISK_LEVEL TEXT NOT NULL,
                $COL_AQI_SCORE INTEGER NOT NULL,
                $COL_IS_ANOMALY INTEGER NOT NULL,
                $COL_CONFIDENCE REAL NOT NULL,
                $COL_RECOMMENDATION TEXT NOT NULL,
                $COL_PROC_TIME REAL NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTableSql)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    fun insertRecord(record: AnalysisRecord): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_CREATED_AT, record.createdAt)
            put(COL_INPUT_SUMMARY, record.inputSummary)
            put(COL_RESULT_SUMMARY, record.resultSummary)
            put(COL_STATUS, record.status)
            put(COL_PM25, record.pm25)
            put(COL_PM10, record.pm10)
            put(COL_CO2, record.co2)
            put(COL_TEMP, record.temperature)
            put(COL_HUMIDITY, record.humidity)
            put(COL_RISK_LEVEL, record.riskLevel)
            put(COL_AQI_SCORE, record.aqiScore)
            put(COL_IS_ANOMALY, if (record.isAnomaly) 1 else 0)
            put(COL_CONFIDENCE, record.confidence)
            put(COL_RECOMMENDATION, record.recommendation)
            put(COL_PROC_TIME, record.processingTimeMs)
        }
        return db.insert(TABLE_NAME, null, values)
    }

    fun getAllRecordsDesc(): List<AnalysisRecord> {
        val list = mutableListOf<AnalysisRecord>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            null,
            null,
            null,
            null,
            "$COL_ID DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(it.toRecord())
            }
        }
        return list
    }

    fun getRecordById(id: Long): AnalysisRecord? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )
        cursor.use {
            if (it.moveToFirst()) {
                return it.toRecord()
            }
        }
        return null
    }

    fun deleteRecordById(id: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun clearAllRecords(): Int {
        val db = writableDatabase
        return db.delete(TABLE_NAME, null, null)
    }

    private fun Cursor.toRecord(): AnalysisRecord {
        return AnalysisRecord(
            id = getLong(getColumnIndexOrThrow(COL_ID)),
            createdAt = getString(getColumnIndexOrThrow(COL_CREATED_AT)),
            inputSummary = getString(getColumnIndexOrThrow(COL_INPUT_SUMMARY)),
            resultSummary = getString(getColumnIndexOrThrow(COL_RESULT_SUMMARY)),
            status = getString(getColumnIndexOrThrow(COL_STATUS)),
            pm25 = getDouble(getColumnIndexOrThrow(COL_PM25)),
            pm10 = getDouble(getColumnIndexOrThrow(COL_PM10)),
            co2 = getDouble(getColumnIndexOrThrow(COL_CO2)),
            temperature = getDouble(getColumnIndexOrThrow(COL_TEMP)),
            humidity = getDouble(getColumnIndexOrThrow(COL_HUMIDITY)),
            riskLevel = getString(getColumnIndexOrThrow(COL_RISK_LEVEL)),
            aqiScore = getInt(getColumnIndexOrThrow(COL_AQI_SCORE)),
            isAnomaly = getInt(getColumnIndexOrThrow(COL_IS_ANOMALY)) == 1,
            confidence = getDouble(getColumnIndexOrThrow(COL_CONFIDENCE)),
            recommendation = getString(getColumnIndexOrThrow(COL_RECOMMENDATION)),
            processingTimeMs = getDouble(getColumnIndexOrThrow(COL_PROC_TIME))
        )
    }
}