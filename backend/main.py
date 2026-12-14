import time
import joblib
import numpy as np
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from pydantic_settings import BaseSettings

class Settings(BaseSettings):
    app_name: str = "EcoAir Monitor API"
    app_version: str = "1.0.0"
    model_path: str = "air_model.joblib"

    class Config:
        env_file = ".env"
        extra = "ignore"

settings = Settings()
app = FastAPI(title=settings.app_name, version=settings.app_version)

try:
    ml_artifact = joblib.load(settings.model_path)
except Exception:
    ml_artifact = None

class AirMetricsRequest(BaseModel):
    pm25: float = Field(..., ge=0.0, le=1000.0, description="PM2.5 (мкг/м³)")
    pm10: float = Field(..., ge=0.0, le=1500.0, description="PM10 (мкг/м³)")
    co2: float = Field(..., ge=300.0, le=10000.0, description="CO2 (ppm)")
    temperature: float = Field(..., ge=-40.0, le=60.0, description="Температура (°C)")
    humidity: float = Field(..., ge=0.0, le=100.0, description="Вологість (%)")

class AirAnalysisResponse(BaseModel):
    risk_level: str
    aqi_score: int
    is_anomaly: bool
    confidence: float
    recommendation: str
    processing_time_ms: float

def calculate_aqi_score(pm25: float, pm10: float, co2: float) -> int:
    """
    Розраховує інтегральний індекс якості повітря AQI (0–500)
    як максимальний субіндекс серед основних забруднювачів.
    """
    if pm25 <= 25.0:
        aqi_pm25 = (pm25 / 25.0) * 50.0
    elif pm25 <= 75.0:
        aqi_pm25 = 50.0 + ((pm25 - 25.0) / 50.0) * 100.0
    else:
        aqi_pm25 = 150.0 + ((pm25 - 75.0) / 175.0) * 350.0

    if pm10 <= 50.0:
        aqi_pm10 = (pm10 / 50.0) * 50.0
    elif pm10 <= 150.0:
        aqi_pm10 = 50.0 + ((pm10 - 50.0) / 100.0) * 100.0
    else:
        aqi_pm10 = 150.0 + ((pm10 - 150.0) / 250.0) * 350.0

    if co2 <= 800.0:
        aqi_co2 = max(0.0, ((co2 - 400.0) / 400.0) * 50.0)
    elif co2 <= 1500.0:
        aqi_co2 = 50.0 + ((co2 - 800.0) / 700.0) * 100.0
    else:
        aqi_co2 = 150.0 + ((co2 - 1500.0) / 1500.0) * 350.0

    raw_aqi = max(aqi_pm25, aqi_pm10, aqi_co2)
    return int(min(500, max(0, round(raw_aqi))))

def build_recommendation(risk_level: str, is_anomaly: bool, data: AirMetricsRequest) -> str:
    notes = []
    if is_anomaly:
        notes.append("Виявлено нетипову комбінацію показників — перевірте справність датчиків або джерело забруднення.")
    if risk_level == "Safe":
        notes.append("Якість повітря в межах норми. Можна безпечно провітрювати приміщення та перебувати на вулиці.")
    elif risk_level == "Moderate":
        notes.append("Помірне погіршення якості повітря. Рекомендується провітрити кімнату або увімкнути очищувач повітря.")
    else:
        notes.append("Небезпечний рівень забруднення! Зачиніть вікна, увімкніть очищувач повітря та обмежте фізичну активність.")

    if data.co2 > 1000:
        notes.append("Підвищений рівень CO₂ — бажано забезпечити приплив свіжого повітря.")
    return " ".join(notes)

@app.get("/health")
def health_check():
    return {
        "status": "ok",
        "service": settings.app_name,
        "model_loaded": ml_artifact is not None,
    }

@app.post("/api/v1/air/analyze", response_model=AirAnalysisResponse)
def analyze_air(payload: AirMetricsRequest):
    start_time = time.perf_counter()

    if ml_artifact is None:
        raise HTTPException(
            status_code=503,
            detail="Сервіс аналізу тимчасово недоступний: модель не завантажена.",
        )

    try:
        features = np.array([[
            payload.pm25,
            payload.pm10,
            payload.co2,
            payload.temperature,
            payload.humidity,
        ]])
        scaled = ml_artifact["scaler"].transform(features)

        probs = ml_artifact["classifier"].predict_proba(scaled)[0]
        pred_idx = int(np.argmax(probs))
        confidence = round(float(probs[pred_idx]), 3)
        risk_level = ml_artifact["labels"][pred_idx]

        anomaly_flag = int(ml_artifact["anomaly_detector"].predict(scaled)[0])
        is_anomaly = anomaly_flag == -1

        aqi_score = calculate_aqi_score(payload.pm25, payload.pm10, payload.co2)
        recommendation = build_recommendation(risk_level, is_anomaly, payload)
        elapsed_ms = round((time.perf_counter() - start_time) * 1000, 2)

        return AirAnalysisResponse(
            risk_level=risk_level,
            aqi_score=aqi_score,
            is_anomaly=is_anomaly,
            confidence=confidence,
            recommendation=recommendation,
            processing_time_ms=elapsed_ms,
        )
    except Exception:
        raise HTTPException(
            status_code=500,
            detail="Внутрішня помилка під час AI-аналізу показників повітря.",
        )