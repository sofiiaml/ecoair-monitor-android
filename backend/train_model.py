import joblib
import numpy as np
from sklearn.ensemble import IsolationForest, RandomForestClassifier
from sklearn.preprocessing import StandardScaler

def generate_dataset(n_samples: int = 1200, random_state: int = 42):
    rng = np.random.default_rng(random_state)
    X, y = [], []

    for _ in range(n_samples // 3):
        pm25 = rng.uniform(2.0, 24.0)
        pm10 = pm25 * rng.uniform(1.2, 1.8)
        co2 = rng.uniform(380.0, 790.0)
        temp = rng.uniform(18.0, 25.0)
        hum = rng.uniform(35.0, 60.0)
        X.append([pm25, pm10, co2, temp, hum])
        y.append(0)

    for _ in range(n_samples // 3):
        pm25 = rng.uniform(25.1, 65.0)
        pm10 = pm25 * rng.uniform(1.2, 1.9)
        co2 = rng.uniform(800.0, 1350.0)
        temp = rng.uniform(25.1, 31.0)
        hum = rng.uniform(25.0, 72.0)
        X.append([pm25, pm10, co2, temp, hum])
        y.append(1)

    for _ in range(n_samples // 3):
        pm25 = rng.uniform(65.1, 250.0)
        pm10 = pm25 * rng.uniform(1.2, 2.0)
        co2 = rng.uniform(1351.0, 3200.0)
        temp = rng.uniform(10.0, 38.0)
        hum = rng.uniform(15.0, 88.0)
        X.append([pm25, pm10, co2, temp, hum])
        y.append(2)

    return np.array(X), np.array(y)

def main():
    X, y = generate_dataset()
    scaler = StandardScaler()
    X_scaled = scaler.fit_transform(X)

    classifier = RandomForestClassifier(n_estimators=100, random_state=42)
    classifier.fit(X_scaled, y)

    anomaly_detector = IsolationForest(contamination=0.08, random_state=42)
    anomaly_detector.fit(X_scaled)

    artifact = {
        "scaler": scaler,
        "classifier": classifier,
        "anomaly_detector": anomaly_detector,
        "labels": {0: "Safe", 1: "Moderate", 2: "Hazard"},
    }
    joblib.dump(artifact, "air_model.joblib")
    print("Модель успішно навчена та збережена у air_model.joblib")

if __name__ == "__main__":
    main()
