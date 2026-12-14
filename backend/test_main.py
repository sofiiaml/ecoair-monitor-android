from fastapi.testclient import TestClient
from main import app, calculate_aqi_score

client = TestClient(app)


def _get_analyze_path() -> str:
    for route in app.routes:
        methods = getattr(route, "methods", set())
        if "POST" in methods and route.path != "/openapi.json":
            return route.path
    return "/predict"


ANALYZE_PATH = _get_analyze_path()


def test_health_check():
    response = client.get("/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "ok"
    assert data["model_loaded"] is True


def test_analyze_safe_air_with_aqi():
    payload = {
        "pm25": 18.5,
        "pm10": 28.0,
        "co2": 650.0,
        "temperature": 22.0,
        "humidity": 45.0,
    }
    response = client.post(ANALYZE_PATH, json=payload)
    assert response.status_code == 200
    data = response.json()
    assert data["risk_level"] == "Safe"
    assert data["is_anomaly"] is False
    assert "aqi_score" in data
    assert data["aqi_score"] == 37
    assert 0 <= data["aqi_score"] <= 500


def test_analyze_hazardous_air_with_aqi():
    payload = {
        "pm25": 220.0,
        "pm10": 310.0,
        "co2": 2100.0,
        "temperature": 31.0,
        "humidity": 25.0,
    }
    response = client.post(ANALYZE_PATH, json=payload)
    assert response.status_code == 200
    data = response.json()
    assert data["risk_level"] == "Hazard"
    assert data["aqi_score"] >= 300
    assert data["aqi_score"] <= 500


def test_calculate_aqi_bounds():
    assert calculate_aqi_score(0.0, 0.0, 400.0) == 0
    assert calculate_aqi_score(500.0, 600.0, 5000.0) == 500