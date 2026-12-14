from fastapi.testclient import TestClient
from main import (
    AirQualityService,
    MockAirProvider,
    app,
    get_air_service,
)

client = TestClient(app)


def test_health_check_real_model():
    response = client.get("/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "ok"
    assert data["model_loaded"] is True


def test_analyze_safe_indoor_with_request_id():
    payload = {
        "pm25": 18.5,
        "pm10": 28.0,
        "co2": 650.0,
        "temperature": 22.0,
        "humidity": 45.0,
        "environment_type": "indoor",
    }
    response = client.post(
        "/api/v1/air/analyze",
        json=payload,
        headers={"X-Request-ID": "test-req-101"},
    )
    assert response.status_code == 200
    data = response.json()
    assert data["request_id"] == "test-req-101"
    assert data["risk_level"] == "Safe"
    assert data["aqi_score"] == 37
    assert data["environment_type"] == "indoor"
    assert "оселі" in data["recommendation"]


def test_analyze_hazardous_outdoor():
    payload = {
        "pm25": 250.0,
        "pm10": 310.0,
        "co2": 2100.0,
        "temperature": 31.0,
        "humidity": 25.0,
        "environment_type": "outdoor",
    }
    response = client.post("/api/v1/air/analyze", json=payload)
    assert response.status_code == 200
    data = response.json()
    assert data["risk_level"] == "Hazard"
    assert data["aqi_score"] == 500
    assert "вулиці" in data["recommendation"]


def test_mock_provider_uncertain_result_without_real_ml():
    """ЛР №5 + №6: тестування сервісу з MockAirProvider при низькій впевненості."""
    app.dependency_overrides[get_air_service] = lambda: AirQualityService(
        provider=MockAirProvider(ready=True, fixed_confidence=0.55),
        uncertainty_threshold=0.70,
    )
    try:
        response = client.post(
            "/api/v1/air/analyze",
            json={
                "pm25": 42.0,
                "pm10": 60.0,
                "co2": 950.0,
                "temperature": 21.0,
                "humidity": 50.0,
                "environment_type": "office",
            },
        )
        assert response.status_code == 200
        data = response.json()
        assert data["is_uncertain"] is True
        assert "Низька впевненість" in data["confidence_note"]
        assert "робочому приміщенні" in data["recommendation"]
    finally:
        app.dependency_overrides.clear()


def test_mock_provider_unavailable_returns_503():
    """ЛР №5: контрольована доменна помилка при недоступній моделі."""
    app.dependency_overrides[get_air_service] = lambda: AirQualityService(
        provider=MockAirProvider(ready=False),
    )
    try:
        response = client.post(
            "/api/v1/air/analyze",
            json={
                "pm25": 18.5,
                "pm10": 28.0,
                "co2": 650.0,
                "temperature": 22.0,
                "humidity": 45.0,
            },
        )
        assert response.status_code == 503
        assert "вимкнена" in response.json()["detail"]
    finally:
        app.dependency_overrides.clear()


def test_validation_rejects_out_of_range_input():
    """ЛР №6–7: відмова від обробки некоректних вхідних даних (HTTP 422)."""
    response = client.post(
        "/api/v1/air/analyze",
        json={
            "pm25": -15.0,
            "pm10": 28.0,
            "co2": 650.0,
            "temperature": 22.0,
            "humidity": 45.0,
        },
    )
    assert response.status_code == 422