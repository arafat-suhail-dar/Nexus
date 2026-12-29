# NEXUS

**NEXUS** (`com.nexus.app`) is a minimalist, offline-first all-in-one Android utility platform built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It brings everyday tools — calculator, notes, unit converter, tasks, clock, live weather, and an AI assistant — into one clean, fast, and distraction-free interface.

---

## Features

- **Google Sign-In & Guest Mode**
  - Sign in with Google via Jetpack **Credential Manager** and **Firebase Authentication** (with silent returning-session sign-in and automatic profile name syncing).
  - Or tap **Continue as Guest** to enter a custom display name and use NEXUS offline-first without creating an account.
  - Switch between Guest Mode and Google Sign-In anytime from **Settings**.
- **Home Dashboard**
  - Personalized time-aware greeting, unified search across tools, notes, and tasks, quick stats, cached weather glance card, pinned favourites, recently used tools, and a settings shortcut.
- **Calculator**
  - Full arithmetic expression parser (`+`, `−`, `×`, `÷`, `%`, decimals, sign toggle, operator precedence) with live preview, haptic feedback, error detection, and Room-persisted calculation history.
- **Notes**
  - Create, edit, delete, search, and pin/unpin notes with debounced auto-save stored locally in Room.
- **Unit Converter**
  - Instant conversion across **Length**, **Weight**, **Temperature**, **Speed**, **Data Storage**, and **Time**.
  - Dedicated swap button, decimal/comma normalization, negative-value toggle (`+/−`) for temperature, high-precision formatting, and a tappable equivalents table.
- **Weather**
  - Live forecasts powered by **WeatherAPI.com** via Retrofit.
  - Optional GPS current-location lookup (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`), city search, saved cities, temperature/feels-like/humidity/wind metrics, °C/°F toggle, and offline Room cache fallback.
- **Tasks**
  - Create, edit, complete, and delete tasks with priorities, date/time deadlines, and local **WorkManager** reminder notifications (with API 33+ runtime permission handling and past-deadline warnings).
- **Clock**
  - Monotonic stopwatch with laps, countdown timer with circular progress ring and completion alert, live World Clock (with accurate half-hour UTC offsets like `UTC+5:30`), and local **AlarmManager** alarms.
- **AI Assistant**
  - Fast multi-turn streaming chat powered by **Firebase AI Logic** (`gemini-3.5-flash-lite` with `MINIMAL` thinking as primary, automatic `gemini-4-hydrogen` failover) secured by **Firebase App Check**.
  - Includes a Stop button to cancel generation mid-stream, starter prompts, copy-to-clipboard, and clean retry/offline error handling.
- **Activity & Settings**
  - Filterable activity timeline across tools, Light/Dark/System theme selector, editable display name, temperature unit toggle, notification settings, account card, privacy overview, and clear local data action.

---

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, edge-to-edge layout, adaptive `NavigationBar` / `NavigationRail`, bundled `Plus Jakarta Sans` & `JetBrains Mono` fonts
- **Architecture**: MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`) with manual `AppContainer` dependency injection
- **Auth**: Firebase Authentication + Jetpack Credential Manager (Google Sign-In) + local Guest Mode
- **Offline Storage**: Room Database + Jetpack DataStore Preferences
- **Networking**: Retrofit + OkHttp + Moshi codegen (KSP)
- **Background Work & Alarms**: WorkManager + AlarmManager
- **Location**: Google Play Services Fused Location Provider
- **AI**: Firebase AI Logic + Firebase App Check

---

## Configuration

### 1. Weather API (`WEATHER_API_KEY`)
NEXUS fetches live weather from **WeatherAPI.com** (`https://api.weatherapi.com/`).

1. Get an API key from [WeatherAPI.com](https://www.weatherapi.com/).
2. Add `WEATHER_API_KEY` to:
   - **AI Studio**: Open the **Secrets** panel and set `WEATHER_API_KEY`.
   - **Local builds**: Copy `.env.example` to a gitignored `.env` file and set:
     ```properties
     WEATHER_API_KEY=your_weatherapi_com_key
     ```
   - **GitHub Actions**: Add `WEATHER_API_KEY` under **Repository → Settings → Secrets and variables → Actions**.
3. Rebuild the project. Never commit `.env` or share APKs containing private API keys publicly.

### 2. Firebase & AI Assistant (No Gemini API Key Required)
- The AI Assistant uses **Firebase AI Logic** with App Check attestation and does **not** use a client-side `GEMINI_API_KEY`.
- Google Sign-In uses your project's `app/google-services.json` configuration via the `google-services` Gradle plugin (`default_web_client_id`). Ensure the **Google** sign-in provider is enabled in Firebase Authentication for your project.

---

## Project Structure

```text
app/src/main/java/com/example/
├── auth/                  # Credential Manager & Firebase Google Sign-In helpers
├── core/                  # App Check, LocationHelper, NetworkUtils, tool registry, formatters
├── data/
│   ├── local/             # Room database, DAOs, entities, DataStore UserPreferences
│   ├── remote/            # WeatherAPI.com Retrofit service & offline-capable repository
│   └── repository/        # Repositories for Notes, Tasks, Calculator, Clock, Chat, Usage
├── domain/                # Pure Kotlin CalculatorEngine & UnitConverterEngine
├── notifications/         # WorkManager task reminders, AlarmManager & NotificationHelper
└── ui/
    ├── components/        # Reusable Material 3 design system components
    ├── navigation/        # Adaptive bottom bar / rail & NavHost
    ├── screens/           # Auth, Home, Tools, Activity, Settings & all 7 utility tools
    └── theme/             # Light/Dark color schemes, typography, shapes
```

---

## Building & Testing

### Command Line
```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```
The debug APK is written to:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Android Studio
1. Open the project root in Android Studio.
2. Let Gradle Sync complete.
3. Run **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

---

## GitHub Actions CI

A workflow at `.github/workflows/android-apk.yml` automatically runs unit tests, builds the debug APK (injecting `WEATHER_API_KEY` and optional `GOOGLE_SERVICES_JSON` from GitHub Actions secrets when present), and uploads `nexus-debug-apk` as a downloadable artifact on every push and pull request to `main` / `master`. If `GOOGLE_SERVICES_JSON` is not set, CI still compiles cleanly and the app runs in Guest Mode with all offline tools and WeatherAPI.com.

---

## Security & Privacy Notes

- Notes, tasks, calculations, alarms, chat history, and preferences stay local on the device in Room and DataStore.
- Location permission is optional and used only when requesting local weather forecasts.
- HTTP request URL logging is disabled in OkHttp so query-string API keys are not printed to logs.
- Do not distribute APKs containing valid third-party API keys publicly; for production deployments, route API requests through a secure backend proxy.
