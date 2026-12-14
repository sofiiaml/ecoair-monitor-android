# EcoAir Monitor — AI-асистент аналізу якості повітря та виявлення аномалій

Мобільний застосунок (Android / Kotlin / Jetpack Compose) та інтелектуальний backend-сервіс (FastAPI / scikit-learn) для оперативної оцінки якості повітря (індекс AQI, рівень ризику), виявлення аномальних показників сенсорів, оцінки впевненості моделі та надання персоналізованих рекомендацій із урахуванням контексту середовища.

## Прогрес виконання проєкту

* **Лабораторна робота №1:** Концепція продукту, функціональні вимоги, архітектурна діаграма (`docs/architecture.drawio.png`) та налаштування середовища.
* **Лабораторна робота №2:** MVP мобільного застосунку (Jetpack Compose + Retrofit) та FastAPI сервер з ML-моделлю (`scikit-learn`).
* **Лабораторна робота №3–4:** Локальне збереження історії вимірювань у SQLite (`ecoair_history.db`, `EcoAirDbHelper`, `HistoryRepository`), перегляд деталей, видалення окремих записів та очищення історії.
* **Лабораторна робота №5 (Варіант Б — FastAPI Backend Architecture):** Рефакторинг backend із виділенням `AirQualityService`, протоколу `AirAnalyzerProvider` (`RealMlProvider` та `MockAirProvider`), впровадженням залежностей через `FastAPI Depends`, централізованих доменних помилок (`DomainError`), наскрізного трасування `request_id` та модульних автотестів `pytest` (`6 passed`)[cite: 17, 21].
* **Лабораторна робота №6 (Варіант А — Розширення AI-функціональності):** Додано обробку невпевненого результату класифікації (`is_uncertain` при `confidence < 0.70`, `confidence_note`) та персоналізацію рекомендацій за контекстом середовища (`environment_type`: `indoor` — Оселя, `office` — Офіс, `outdoor` — Вулиця)
* **Лабораторна робота №7 (Підсумкова інтеграція та захист):** Повна інтеграція всіх компонентів, 10 функціональних перевірок фінальної збірки `app-debug.apk` (тег `lab7-final`), актуалізація документації та підготовка до демонстрації[cite: 15, 19].


## Структура репозиторію

```text
ecoair-monitor-android/
├── android/                        # Мобільний клієнт (Kotlin, Jetpack Compose, Retrofit, SQLite)
│   └── app/src/main/java/com/example/ecoairmonitor/
│       ├── MainActivity.kt         # UI екрани, вибір середовища, індикація станів та діалоги
│       ├── AirViewModel.kt         # Управління станом (Idle/Loading/Success/Error) та валідація
│       ├── AirModels.kt            # DTO-моделі запиту/відповіді з підтримкою environment_type та request_id
│       ├── AirApiService.kt        # Retrofit-інтерфейс взаємодії з FastAPI
│       └── data/local/             # SQLite персистентність (EcoAirDbHelper, HistoryRepository, AnalysisRecord)
├── backend/                        # REST API на FastAPI (v2.0.0) + ML-пайплайн
│   ├── main.py                     # API-роути, AirQualityService, AirAnalyzerProvider (Real/Mock), DomainError
│   ├── train_model.py              # Скрипт генерації датасету та навчання ансамблю scikit-learn
│   ├── air_model.joblib            # Навчений ML-артефакт (StandardScaler + RandomForest + IsolationForest)
│   ├── test_main.py                # Автоматизовані тести pytest (RealMlProvider та MockAirProvider)
│   ├── requirements.txt            # Залежності Python
│   └── .env.example                # Шаблон змінних середовища без секретів
├── docs/                           # Архітектурні схеми та Knowledge Base проєкту
└── README.md                       # Інструкція зі встановлення, запуску та перевірки

```

---

## Архітектура та AI-компонент

1. **Потік даних:** `MainActivity (Compose)` → `AirViewModel` → `Retrofit (HTTP POST /api/v1/air/analyze)` → `FastAPI Router` → `AirQualityService` → `AirAnalyzerProvider (RealMlProvider / MockAirProvider)` → `SQLite (ecoair_history.db)` → `UI`.
2. **Місце виконання AI:** Backend-сервер (`backend/main.py`).
3. **Модель та параметри:** Гібридний ансамбль `scikit-learn` (`StandardScaler` + `RandomForestClassifier` для класифікації ризику `Safe` / `Moderate` / `Hazard` + `IsolationForest` для виявлення сенсорних аномалій), поріг впевненості `uncertainty_threshold = 0.70`.



---

## Інструкція запуску Backend (FastAPI + ML)

1. Перейдіть у директорію сервера та створіть віртуальне середовище:
```powershell
cd backend
python -m venv venv
.\venv\Scripts\activate

```


2. Встановіть залежності та створіть файл конфігурації `.env` (за потреби):
```powershell
pip install -r requirements.txt
copy .env.example .env

```


3. *(Опційно)* Якщо файл `air_model.joblib` відсутній, згенеруйте модель:
```powershell
python train_model.py

```


4. Запустіть локальний API-сервер:
```powershell
uvicorn main:app --host 0.0.0.0 --port 8000 --reload

```


* Перевірка працездатності: відкрийте `http://127.0.0.1:8000/health` або інтерактивну документацію `http://127.0.0.1:8000/docs`.


5. Запуск автоматизованих тестів (ЛР №5–6):
```powershell
pytest

```



---

## Інструкція збірки та запуску Android-застосунку

1. **Підключення до локального backend:**
* **Для Android Emulator:** перенаправте порт `8000` через ADB (у застосунку використовується базовий URL `http://10.0.2.2:8000/` або `http://127.0.0.1:8000/` із `adb reverse`):
```powershell
adb reverse tcp:8000 tcp:8000

```


* **Для фізичного телефону:** підключіть телефон і ноутбук до однієї Wi-Fi мережі та вкажіть локальну IP-адресу ноутбука в `RetrofitClient.kt`.


2. **Збірка фінального APK (для ЛР №7):**
```powershell
cd android
.\gradlew.bat assembleDebug

```


Готовий файл для встановлення знаходиться за шляхом: `android/app/build/outputs/apk/debug/app-debug.apk`.
3. **Встановлення та запуск APK через ADB:**
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.ecoairmonitor/.MainActivity

```



---

## Кроки контрольної перевірки сценарію

1. **Успішний аналіз із контекстом середовища:** Введіть показники (`PM2.5 = 18.5`, `PM10 = 28.0`, `CO₂ = 650`, `Температура = 22.0`, `Вологість = 45.0`), оберіть чіп **«Офіс»** або **«Вулиця»** та натисніть **«Проаналізувати повітря»**. Переконайтеся, що відображається рівень ризику, AQI, персоналізована порада, `ID запиту`, а запис зберігся у списку історії нижче.
2. **Валідація некоректного вводу:** Введіть `PM2.5 = -5` або залиште поле порожнім — застосунок заблокує запит і виведе зрозуміле пояснення без звернення до сервера.
3. **Обробка збою та відновлення:** Зупиніть процес `uvicorn` (`Ctrl+C`) і натисніть аналіз — відобразиться картка помилки з кнопкою **«Спробувати ще раз»**. Запустіть `uvicorn` знову й натисніть **«Спробувати ще раз»** — робота відновиться без перезапуску застосунку.

```

---


```
