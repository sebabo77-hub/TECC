# TECC — Android App

Aplikacja Android zbudowana w Kotlin z Jetpack Compose, zoptymalizowana pod kątem wydajności.

## Stack technologiczny

| Warstwa | Technologia |
|---|---|
| UI | Jetpack Compose + Material 3 |
| Nawigacja | Navigation Compose |
| DI | Hilt |
| Baza danych | Room |
| Preferencje | DataStore |
| Ładowanie obrazów | Coil |
| Asynchroniczność | Coroutines + Flow |
| Architektura | MVVM + Clean Architecture |

## Optymalizacje wydajności

- **Gradle**: równoległe budowanie, cache konfiguracji, incremental Kotlin
- **R8/ProGuard**: minifikacja i shrinkResources w release
- **Baseline Profile**: przyspieszenie startu aplikacji
- **nonTransitiveRClass**: szybsze budowanie
- **App Startup**: leniwa inicjalizacja zależności
- **Edge-to-edge**: nowoczesny UI bez zbędnych marginesów

## Struktura projektu

```
app/
├── di/                  # Dependency Injection (Hilt)
├── data/
│   └── local/           # Room Database
├── ui/
│   ├── navigation/      # NavGraph
│   ├── screens/
│   │   ├── home/        # HomeScreen + HomeViewModel
│   │   └── settings/    # SettingsScreen
│   └── theme/           # Kolory, typografia, motyw
├── MainActivity.kt
└── TeccApplication.kt
```

## Wymagania

- Android Studio Ladybug+
- Android SDK 26+
- JDK 17

## Budowanie

```bash
# Debug
./gradlew assembleDebug

# Release
./gradlew assembleRelease

# Testy
./gradlew test
```
