import logging
import time
import uuid
from typing import Literal, Protocol

import joblib
import numpy as np
from fastapi import Depends, FastAPI, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field
from pydantic_settings import BaseSettings

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
logger = logging.getLogger("ecoair")


# ==================== 1. CONFIGURATION ====================
class Settings(BaseSettings):
    app_name: str = "EcoAir Monitor API"
    app_version: str = "2.0.0"
    model_path: str = "air_model.joblib"
    uncertainty_threshold: float = 0.70

    class Config:
        env_file = ".env"
        extra = "ignore"


settings = Settings()


# ==================== 2. DOMAIN MODELS & ERRORS ====================
class DomainError(Exception):
    def __init__(self, message: str, status_code: int = 500):
        self.message = message
        self.status_code = status_code
        super().__init__(message)


class ModelUnavailableError(DomainError):
    def __init__(self, message: str = "Сервіс аналізу тимчасово недоступний: модель не завантажена."):
        super().__init__(message=message, status_code=503)


class PredictionDomainResult(BaseModel):
    risk_level: str
    confidence: float
    is_anomaly: bool


# ==================== 3. PROVIDER INTERFACE & IMPLEMENTATIONS ====================
class AirAnalyzerProvider(Protocol):
    def is_ready(self) -> bool:
        ...

    def predict(
        self,
        pm25: float,
        pm10: float,
        co2: float,
        temperature: float,
        humidity: float,
    ) -> PredictionDomainResult:
        ...


class RealMlProvider:
    def __init__(self, model_path: str):
        try:
            self.artifact = joblib.load(model_path)
        except Exception:
            self.artifact = None

    def is_ready(self) -> bool:
        return self.artifact is not None

    def predict(
        self,
        pm25: float,
        pm10: float,
        co2: float,
        temperature: float,
        humidity: float,
    ) -> PredictionDomainResult:
        if self.artifact is None:
            raise ModelUnavailableError()
        try:
            features = np.array([[pm25, pm10, co2, temperature, humidity]])
            scaled = self.artifact["scaler"].transform(features)
            probs = self.artifact["classifier"].predict_proba(scaled)[0]
            pred_idx = int(np.argmax(probs))
            confidence = round(float(probs[pred_idx]), 3)
            risk_level = str(self.artifact["labels"][pred_idx])
            anomaly_flag = int(self.artifact["anomaly_detector"].predict(scaled)[0])
            return PredictionDomainResult(
                risk_level=risk_level,
                confidence=confidence,
                is_anomaly=anomaly_flag == -1,
            )
        except DomainError:
            raise
        except Exception as exc:
            raise DomainError("Внутрішня помилка під час AI-інференсу.", status_code=500) from exc


class MockAirProvider:
    """Тестова або резервна реалізація без завантаження joblib-моделі."""

    def __init__(self, ready: bool = True, fixed_confidence: float = 0.92):
        self._ready = ready
        self._fixed_confidence = fixed_confidence

    def is_ready(self) -> bool:
        return self._ready

    def predict(
        self,
        pm25: float,
        pm10: float,
        co2: float,
        temperature: float,
        humidity: float,
    ) -> PredictionDomainResult:
        if not self._ready:
            raise ModelUnavailableError("Mock-модель вимкнена для тестування збою.")
        if pm25 > 100 or co2 > 1800:
            risk = "Hazard"
        elif pm25 > 35 or co2 > 1000:
            risk = "Moderate"
        else:
            risk = "Safe"
        is_anomaly = pm25 > 200 and pm10 < 30
        return PredictionDomainResult(
            risk_level=risk,
            confidence=self._fixed_confidence,
            is_anomaly=is_anomaly,
        )


# ==================== 4. API SCHEMAS ====================
class AirMetricsRequest(BaseModel):
    pm25: float = Field(..., ge=0.0, le=1000.0, description="PM2.5 (мкг/м³)")
    pm10: float = Field(..., ge=0.0, le=1500.0, description="PM10 (мкг/м³)")
    co2: float = Field(..., ge=300.0, le=10000.0, description="CO2 (ppm)")
    temperature: float = Field(..., ge=-40.0, le=60.0, description="Температура (°C)")
    humidity: float = Field(..., ge=0.0, le=100.0, description="Вологість (%)")
    environment_type: Literal["indoor", "office", "outdoor"] = Field(
        default="indoor",
        description="Контекст середовища для персоналізації рекомендацій (ЛР №6)",
    )


class AirAnalysisResponse(BaseModel):
    request_id: str
    risk_level: str
    aqi_score: int
    is_anomaly: bool
    confidence: float
    is_uncertain: bool
    confidence_note: str
    environment_type: str
    recommendation: str
    processing_time_ms: float


# ==================== 5. APPLICATION SERVICE ====================
class AirQualityService:
    def __init__(self, provider: AirAnalyzerProvider, uncertainty_threshold: float = 0.70):
        self.provider = provider
        self.uncertainty_threshold = uncertainty_threshold

    def health(self) -> dict:
        return {
            "status": "ok",
            "service": settings.app_name,
            "version": settings.app_version,
            "model_loaded": self.provider.is_ready(),
        }

    @staticmethod
    def calculate_aqi_score(pm25: float, pm10: float, co2: float) -> int:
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

    def _build_recommendation(
        self,
        risk_level: str,
        is_anomaly: bool,
        is_uncertain: bool,
        payload: AirMetricsRequest,
    ) -> str:
        notes = []
        if is_anomaly:
            notes.append("Виявлено нетипову комбінацію показників — перевірте справність датчиків або локальне джерело.")
        if is_uncertain:
            notes.append("Межова комбінація показників (низька впевненість моделі) — радимо повторити вимірювання через 5 хвилин.")

        env_tips = {
            "indoor": {
                "Safe": "Якість повітря в оселі в межах норми. Можна безпечно провітрювати кімнату.",
                "Moderate": "Помірне забруднення в оселі. Провітріть приміщення або увімкніть побутовий очищувач повітря.",
                "Hazard": "Небезпечне повітря в оселі! Щільно зачиніть вікна, увімкніть очищувач на максимум та мінімізуйте навантаження.",
            },
            "office": {
                "Safe": "Мікроклімат офісу/класу сприятливий для розумової праці.",
                "Moderate": "Помірне погіршення повітря в робочому приміщенні. Увімкніть припливну вентиляцію або зробіть перерву на провітрювання.",
                "Hazard": "Небезпечний рівень забруднення в офісі/класі! Увімкніть систему фільтрації повітря та обмежте перебування людей.",
            },
            "outdoor": {
                "Safe": "Вуличне повітря чисте. Сприятливі умови для прогулянок і спорту на відкритому повітрі.",
                "Moderate": "Помірний рівень смогу/пилу на вулиці. Чутливим людям варто скоротити інтенсивні пробіжки.",
                "Hazard": "Небезпечний рівень забруднення на вулиці! Утримайтеся від прогулянок, за можливості перейдіть у приміщення.",
            },
        }
        level_key = risk_level if risk_level in ("Safe", "Moderate", "Hazard") else "Hazard"
        notes.append(env_tips[payload.environment_type][level_key])

        if payload.co2 > 1000 and payload.environment_type != "outdoor":
            notes.append("Підвищений рівень CO₂ (>1000 ppm) — потрібен приплив свіжого повітря.")
        return " ".join(notes)

    def analyze(self, payload: AirMetricsRequest, request_id: str) -> AirAnalysisResponse:
        start_time = time.perf_counter()
        pred = self.provider.predict(
            pm25=payload.pm25,
            pm10=payload.pm10,
            co2=payload.co2,
            temperature=payload.temperature,
            humidity=payload.humidity,
        )
        aqi_score = self.calculate_aqi_score(payload.pm25, payload.pm10, payload.co2)
        is_uncertain = pred.confidence < self.uncertainty_threshold
        confidence_note = (
            "Низька впевненість класифікації (межові показники): рекомендовано повторний замір."
            if is_uncertain
            else "Стабільна класифікація в межах навчального розподілу."
        )
        recommendation = self._build_recommendation(
            risk_level=pred.risk_level,
            is_anomaly=pred.is_anomaly,
            is_uncertain=is_uncertain,
            payload=payload,
        )
        elapsed_ms = round((time.perf_counter() - start_time) * 1000, 2)
        logger.info(
            "request_id=%s env=%s risk=%s aqi=%s conf=%.3f uncertain=%s",
            request_id,
            payload.environment_type,
            pred.risk_level,
            aqi_score,
            pred.confidence,
            is_uncertain,
        )
        return AirAnalysisResponse(
            request_id=request_id,
            risk_level=pred.risk_level,
            aqi_score=aqi_score,
            is_anomaly=pred.is_anomaly,
            confidence=pred.confidence,
            is_uncertain=is_uncertain,
            confidence_note=confidence_note,
            environment_type=payload.environment_type,
            recommendation=recommendation,
            processing_time_ms=elapsed_ms,
        )


# ==================== 6. COMPOSITION ROOT & FASTAPI APP ====================
_default_provider = RealMlProvider(settings.model_path)


def get_air_service() -> AirQualityService:
    return AirQualityService(
        provider=_default_provider,
        uncertainty_threshold=settings.uncertainty_threshold,
    )


def get_request_id(request: Request) -> str:
    return request.headers.get("X-Request-ID") or uuid.uuid4().hex[:12]


app = FastAPI(title=settings.app_name, version=settings.app_version)


@app.exception_handler(DomainError)
async def domain_error_handler(request: Request, exc: DomainError):
    return JSONResponse(
        status_code=exc.status_code,
        content={"detail": exc.message},
    )


@app.get("/health")
def health_check(service: AirQualityService = Depends(get_air_service)):
    return service.health()


@app.post("/api/v1/air/analyze", response_model=AirAnalysisResponse)
def analyze_air(
    payload: AirMetricsRequest,
    request_id: str = Depends(get_request_id),
    service: AirQualityService = Depends(get_air_service),
):
    return service.analyze(payload=payload, request_id=request_id)