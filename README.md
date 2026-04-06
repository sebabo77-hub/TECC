# TECC – Google Glass → Telefon → Meta Quest

Strumieniowanie widoku z kamery Google Glass na telefon, z możliwością castowania do Meta Quest.

## Architektura

```
Google Glass
  [glass-streamer app]
        │
        │  WebRTC (wideo/audio)
        │  Socket.io (signaling)
        ▼
  [Signaling Server]  ←── Node.js + Socket.io
        │
        │  WebRTC
        ▼
    Telefon Android
  [phone-viewer app]
        │
        │  Meta Horizon Cast / Screen Mirror
        ▼
   Meta Quest (HMD)
```

## Komponenty

| Folder | Opis |
|--------|------|
| `server/` | Serwer sygnalizacyjny (Node.js) |
| `glass-streamer/` | Aplikacja Android na Google Glass |
| `phone-viewer/` | Aplikacja Android na telefon (odbiorca) |

---

## 1. Serwer sygnalizacyjny

```bash
cd server
npm install
npm start
# Serwer startuje na porcie 3000
```

> Serwer musi być dostępny z sieci Wi-Fi, do której podłączone są Glass i telefon.
> Sprawdź IP swojego komputera: `ip addr` (Linux) lub `ipconfig` (Windows)

---

## 2. Aplikacja Google Glass (glass-streamer)

**Konfiguracja** – otwórz `glass-streamer/app/src/main/java/com/tecc/glass/MainActivity.kt` i zmień:

```kotlin
private const val SERVER_URL = "http://192.168.1.100:3000"  // IP Twojego serwera
private const val ROOM_ID = "tecc-room-1"                   // dowolna nazwa pokoju
```

**Instalacja:**
```bash
cd glass-streamer
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

**Uprawnienia:** Aplikacja poprosi o dostęp do kamery i mikrofonu przy pierwszym uruchomieniu.

---

## 3. Aplikacja na telefon (phone-viewer)

**Instalacja:**
```bash
cd phone-viewer
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

**Używanie:**
1. Uruchom aplikację
2. Wpisz IP serwera (np. `192.168.1.100:3000`)
3. Wpisz ID pokoju (musi być takie samo jak w Glass, np. `tecc-room-1`)
4. Kliknij **Połącz z Glass**

---

## 4. Castowanie do Meta Quest

### Metoda A – Meta Horizon App (zalecana)
1. Na telefonie otwórz aplikację **Meta Horizon** (dawniej Oculus)
2. Upewnij się, że telefon i Meta Quest są w tej samej sieci Wi-Fi
3. W aplikacji Meta Horizon: **Menu → Cast → Cast from phone**
4. Wybierz swój Meta Quest z listy
5. Ekran telefonu (z widokiem Glass) pojawi się w headsecie

### Metoda B – Google Cast (przycisk w aplikacji)
- W aplikacji phone-viewer kliknij ikonę **Cast** w prawym górnym rogu paska
- Wybierz urządzenie docelowe (Chromecast, TV z Cast)

### Metoda C – Android Screen Mirroring
- Ciągnij panel powiadomień → **Wyświetlanie bezprzewodowe** / **Smart View**
- Wybierz Meta Quest z listy (musi mieć włączone Screen Cast w ustawieniach)

---

## Wymagania

- Google Glass Enterprise Edition 2 (Android 8.1+)
- Telefon Android 8.0+
- Meta Quest 2/3/Pro z zainstalowaną aplikacją Meta Horizon
- Serwer Node.js 18+ (komputer lub VPS)
- Wszystkie urządzenia w tej samej sieci Wi-Fi

---

## Rozwiązywanie problemów

| Problem | Rozwiązanie |
|---------|-------------|
| Glass nie łączy się z serwerem | Sprawdź IP serwera w `MainActivity.kt`, firewall port 3000 |
| Brak obrazu na telefonie | Upewnij się, że oba urządzenia używają tego samego `ROOM_ID` |
| Duże opóźnienie | Użyj sieci 5GHz Wi-Fi, zbliż urządzenia do routera |
| Meta Quest nie widzi telefonu | Oba urządzenia muszą być w tej samej podsieci Wi-Fi |
