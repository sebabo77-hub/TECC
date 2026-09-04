# Animacja powitalna — strzelnicadomaniow.pl

Pełnoekranowa animacja (logo Advanced Shooting Center wyłaniające się z dymu)
odtwarzana przy wejściu na stronę, a po zakończeniu znikająca płynnym
przenikaniem i odsłaniająca serwis.

- czas trwania: **5,1 s**, po nim nakładka znika sama
- domyślnie **raz na wizytę** — powracający w tej samej sesji nie oglądają jej ponownie
- przycisk **Pomiń** (oraz klawisz `Esc`) dostępny od pierwszej sekundy
- start **bez dźwięku** (wymóg przeglądarek), z przyciskiem **Włącz dźwięk**
- gdy wideo się nie wczyta lub nie ruszy w 3,5 s — nakładka znika, strona działa normalnie

## Podgląd lokalny

Otwórz `demo.html` w przeglądarce (najlepiej przez lokalny serwer, np.
`npx http-server` w tym katalogu). Makieta pod spodem pokazuje, jak animacja
zachowuje się nad treścią serwisu.

## Zawartość

| Plik | Do czego służy |
|---|---|
| `asc-intro.js` | logika nakładki — wpinany w `<head>` |
| `asc-intro.css` | wygląd nakładki, przycisków i paska postępu |
| `assets/intro.mp4` | wideo, wersja główna — 1056×1782, 1,1 MB |
| `assets/intro-640.mp4` | wersja lekka na wolne łącza i wąskie ekrany — 0,4 MB |
| `assets/intro-poster.jpg` | pierwsza klatka, zanim ruszy odtwarzanie |
| `demo.html` | strona podglądowa |
| `build-assets.sh` | ponowne wygenerowanie plików wideo ze źródła (ffmpeg) |
| `wordpress/asc-intro.zip` | gotowa wtyczka WordPressa do wgrania |
| `wordpress/asc-intro/asc-intro.php` | źródło wtyczki |
| `wordpress/build-plugin.sh` | ponowne złożenie paczki `.zip` |

## Wdrożenie

### Wariant A — WordPress (najprostszy)

1. Pobierz `wordpress/asc-intro.zip`.
2. Panel WP → **Wtyczki → Dodaj nową → Wyślij wtyczkę na serwer** → wybierz plik → **Zainstaluj**.
3. **Włącz wtyczkę.** To wszystko — animacja wita gościa na stronie głównej.

Paczka waży ok. 1,5 MB. Jeśli hosting ma niższy limit wysyłki plików i panel
odmówi przyjęcia archiwum, rozpakuj je i wgraj katalog `asc-intro/` przez FTP
do `wp-content/plugins/` — wtyczka pojawi się na liście do włączenia.

Wtyczka oznacza swój skrypt atrybutami `data-no-optimize`, `data-no-defer`,
`data-no-minify` i `data-cfasync="false"`, więc WP Rocket, LiteSpeed Cache,
Autoptimize, SG Optimizer i Cloudflare Rocket Loader zostawiają go w spokoju.
Jest to potrzebne, bo skrypt musi wykonać się w `<head>` przed wyrysowaniem
strony — odroczony spowodowałby mignięcie treści serwisu przed animacją.

Motywy z ręcznie pisanymi szablonami (na strzelnicadomaniow.pl są to
`front-page.php` oraz landingi Wrocław/Oława) budują `<head>` od zera i nie
wołają `wp_head()` — kolejka `wp_enqueue_script()` nigdy się tam nie drukuje.
Wtyczka wykrywa taki przypadek: buforuje wyjście i dokłada swoje znaczniki tuż
przed `</head>`, ale tylko wtedy, gdy jeszcze ich nie ma. Na szablonach z
poprawnym `wp_head()` nic się nie zmienia i nic się nie dubluje.

Wtyczka nie ma ekranu ustawień; zachowanie zmienia się filtrami w
`functions.php` motywu potomnego:

```php
// Animacja na całym serwisie, nie tylko na stronie głównej
add_filter( 'asc_intro_should_load', '__return_true' );

// Raz na dobę zamiast raz na wizytę
add_filter( 'asc_intro_config', function ( $config ) {
    $config['frequency'] = 'daily';
    return $config;
} );
```

### Wariant B — dowolna strona (FTP / hosting statyczny)

1. Wgraj katalog `intro/` (pliki `asc-intro.js`, `asc-intro.css` i katalog
   `assets/`) do katalogu głównego serwisu, tak aby był dostępny pod
   `https://strzelnicadomaniow.pl/intro/`.
2. W szablonie strony, w sekcji `<head>`, dodaj dwie linijki:

```html
<link rel="stylesheet" href="/intro/asc-intro.css">
<script src="/intro/asc-intro.js"></script>
```

Skrypt musi być w `<head>` (bez `defer`) — dzięki temu czarny ekran pojawia się,
zanim przeglądarka zdąży wyrysować treść strony, i nie ma efektu „mignięcia”.

## Konfiguracja

Opcje ustawia się **przed** wczytaniem skryptu:

```html
<script>
  window.ASC_INTRO_CONFIG = {
    frequency: 'daily',
    paths: ['/'],
    skipLabel: 'Pomiń intro'
  };
</script>
<script src="/intro/asc-intro.js"></script>
```

| Opcja | Domyślnie | Znaczenie |
|---|---|---|
| `frequency` | `'session'` | `'session'` — raz na wizytę, `'daily'` — raz na dobę, `'always'` — zawsze |
| `repeatAfterHours` | `24` | co ile godzin powtarzać przy `frequency: 'daily'` |
| `paths` | `null` | lista adresów, np. `['/']` — tylko strona główna; `null` = cały serwis |
| `showSkip` / `showSound` / `showProgress` | `true` | pokazywanie przycisków i paska postępu |
| `skipLabel` | `'Pomiń'` | napis na przycisku pominięcia |
| `soundOnLabel` / `soundOffLabel` | `'Włącz dźwięk'` / `'Wycisz'` | napisy przycisku dźwięku |
| `startTimeoutMs` | `3500` | po tylu ms bez startu wideo nakładka znika |
| `maxDurationMs` | `12000` | twardy limit — nakładka nigdy nie wisi dłużej |
| `fadeMs` | `700` | czas przenikania przy znikaniu |
| `basePath` | katalog `assets/` obok skryptu | inna lokalizacja plików wideo |

Po zamknięciu nakładki na `document` wysyłane jest zdarzenie
`asc-intro:closed` (w `detail.reason`: `ended`, `skip`, `escape`, `timeout`,
`error`, `autoplay-blocked`, `max-duration`) — przydatne np. do uruchomienia
własnej animacji nagłówka dopiero po intro.

## Testowanie na żywej stronie

- `https://strzelnicadomaniow.pl/?intro=1` — wymusza animację, nawet jeśli była już wyświetlona
- `https://strzelnicadomaniow.pl/?nointro` — wejście z pominięciem animacji

## Kiedy animacja się nie wyświetla (celowo)

- poza stroną główną — animacja wita przy wejściu na serwis, a nie przy każdym
  przejściu na podstronę czy trafieniu na 404 (zmiana: filtr `asc_intro_should_load`)
- gdy była już pokazana w tej sesji (albo dobie — zależnie od `frequency`)
- przy systemowym ustawieniu **ogranicz animacje** (`prefers-reduced-motion`)
- dla robotów wyszukiwarek i narzędzi pomiaru wydajności (Googlebot, Lighthouse,
  PageSpeed) — pozycjonowanie i wyniki testów szybkości pozostają nienaruszone
- gdy przeglądarka zablokuje autoodtwarzanie lub plik wideo się nie wczyta

## Materiał źródłowy

Pliki w `assets/` powstały z nagrania 1056×1888 / 5,1 s / 30 kl.s wygenerowanego
w Kling AI. Wobec oryginału:

- **przycięto dolne 106 px**, w których znajdował się znak wodny „KlingAI”
  (napis „ADVANCED SHOOTING CENTER" pozostał w całości) — jeśli plan w Kling AI
  wymaga zachowania oznaczenia, wygeneruj pliki ponownie bez kadrowania:
  usuń `CROP` w `build-assets.sh`
- ponownie skompresowano: **3,0 MB → 1,1 MB** bez widocznej straty jakości
- ustawiono `+faststart`, dzięki czemu odtwarzanie rusza przed pobraniem całości

Ponowne wygenerowanie plików z oryginału:

```bash
./build-assets.sh /sciezka/do/oryginalu.mp4
cd wordpress && ./build-plugin.sh   # jeśli korzystasz z wtyczki
```
