# Har Pal — *Har waqt aapke saath*

Android companion app (`com.jainaadi098.harpal`) built with **Kotlin**, **Jetpack Compose (Material 3)**, and a **FastAPI + Supabase** backend.

## Project Structure

```
Har-Pal/
├── android/          # Kotlin + Jetpack Compose Android Studio project
│   └── app/src/main/
│       ├── AndroidManifest.xml
│       ├── res/mipmap-*/       # Adaptive launcher icons from neon infinity-clock logo
│       ├── res/drawable/       # Circular har_pal_logo.png + notification icon
│       └── java/com/jainaadi098/harpal/
│           ├── data/           # Models, EncryptedSharedPreferences, FastAPI & Gemini Live clients
│           ├── service/        # CallForegroundService, AudioFocusManager, AlarmManager, Tools
│           └── ui/             # Strictly 4 screens: Setup, Home, Live Call, Settings
└── backend/          # FastAPI + Supabase PostgreSQL backend
    ├── app/
    │   ├── db/supabase_client.py
    │   ├── services/email_parser.py
    │   └── routers/            # health, tasks, emails, assistant
    ├── supabase/schema.sql
    └── tests/test_api.py
```

## Run Backend Locally

```powershell
cd backend
python -m pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

Run tests:

```powershell
cd backend
pytest -v
```

## Open Android App

1. Open `android/` in **Android Studio** (JDK 17 + Android SDK 35).
2. Let Gradle sync, then run on a device or emulator.
3. For a physical device, update **Backend URL** in **Settings** to your machine's LAN IP or deployed FastAPI HTTPS URL (emulator defaults to `http://10.0.2.2:8000`).
4. Set a custom **Assistant Name** on **Setup** or **Settings** (defaults to `Har Pal`). It is injected dynamically into the incoming call caller ID, active call screen, full-screen notification title, and Gemini Live system prompt.
