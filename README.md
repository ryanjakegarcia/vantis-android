# Vantis

CPSC 411A final project. A native Android client for **vantisd**, the service manager that runs my
home server fleet (OG-Vantis). Kotlin + Jetpack Compose.

## Team Members
- Ryan Garcia (GitHub: ryanjakegarcia)

## Project Description
Vantis is a phone-sized control room for a headless Linux box that hosts game servers, a media
server, a Matrix homeserver, a livestream relay and a few GPU jobs. The box already runs
[vantisd](https://github.com/ryanjakegarcia) (a Go daemon with a JSON API) behind WireGuard.
This app signs in to that daemon, lists every managed service with its live status and health
check, lets you start / stop / restart them, tail their logs, and watch the host's GPU, disks,
network interfaces and firewall drift. Everything is reachable only over the WireGuard overlay,
so the app is useless to anyone who is not a peer, and the server's own policy decides what
each account may touch.

A **demo mode** with canned data is built in so the app can be shown in class without a tunnel.

## Problem the Application Solves
Managing that server from a phone today means opening a browser, finding the dashboard URL,
typing a token and squinting at an htmx page. When a friend messages "is Valheim up?" or a GPU
job wedges, the answer should be one tap away with the state cached from the last time the
phone had a tunnel. Vantis is that tap: a native list that loads instantly from Room, refreshes
over the API, and turns the daemon's admission rules (there is not enough VRAM for that) into a
plain dialog instead of a 409.

## Main Features
- **Sign in** with the same user name / password as the web dashboard. The 30-day session cookie
  is stored in DataStore and attached to every request. Wrong password, lockout, unreachable
  server and TLS failures each get a distinct message.
- **Services** screen: running / healthy / failing / skipped counts, filter chips
  (All, Running, Stopped, Problems), colour-coded status + health per service, uptime,
  VRAM requirement, one-tap Start, pull-to-refresh, optional auto-refresh.
- **Offline snapshot**: the last fetched list lives in Room, so the screen still renders when the
  tunnel is down, with a banner saying how old the data is and why the refresh failed.
- **Service detail**: unit, scope, boot policy, restarts, health detail, GPU admission verdict,
  action buttons rendered from the server's `allowed` list (not from the manifest), stop /
  restart confirmation, and a journald log tail in monospace.
- **GPU admission dialog**: when the daemon answers 409 because the card is full, the app shows
  who holds the VRAM and offers "Start anyway" (sends `confirm=vram`).
- **Host** screen: GPU temperature and VRAM holders, interfaces with drift warnings, disks with
  usage bars, NFS exports, firewall rule count and drift against the manifests.
- **Settings**: account / sign out, auto-refresh interval, log tail length (DataStore).
- **Demo mode** with an in-memory fake server whose actions really mutate state.

## Technologies Used
- Kotlin 2.0, Coroutines + Flow
- Jetpack Compose + Material 3 (entire UI), Navigation Compose
- ViewModel + StateFlow, `viewModelFactory` dependency injection
- **Retrofit 2.11 + OkHttp 4** with **kotlinx.serialization** for the REST API
- **Room 2.6** for the cached service list
- **Jetpack DataStore** for server URL, session cookie and preferences
- JUnit 4 (DTO parsing tests against real server JSON)
- Gradle 8.11, AGP 8.7, KSP

## Architecture Overview

For a file-by-file walkthrough (where data is stored, how a screen gets its state, how to
inspect the database live), see [docs/CODE_TOUR.md](docs/CODE_TOUR.md).

MVVM, one-way data flow. The UI renders a `UiState` and sends events; ViewModels own state;
one repository owns all three data sources.

```
┌──────────────────────── UI (Compose) ─────────────────────────┐
│ LoginScreen  ServicesScreen  ServiceDetailScreen  HostScreen   │
│ SettingsScreen        collectAsStateWithLifecycle()  / events  │
└──────────────┬──────────────────────────────────▲──────────────┘
               │ StateFlow<UiState>               │ fun calls
┌──────────────▼──────────── ViewModels ──────────┴──────────────┐
│ LoginVM  ServicesVM  ServiceDetailVM  HostVM  SettingsVM        │
│   sealed UiState { Loading | Failed | Content }                  │
└──────────────┬─────────────────────────────────────────────────┘
               │
┌──────────────▼──────────── Data ────────────────────────────────┐
│ FleetRepository                                                  │
│   ├─ VantisApi (Retrofit)  ──HTTPS over WireGuard──►  vantisd    │
│   │     └─ DemoVantisApi (same interface, in-memory)             │
│   ├─ ServiceDao (Room)      last-seen snapshot, offline reads    │
│   └─ SettingsRepository (DataStore)  base URL, session, prefs    │
└──────────────────────────────────────────────────────────────────┘
```

- **UI layer** (`ui/`): stateless screens, one per route. `VantisNavHost` owns the routes; login
  replaces the back stack so Back never returns to the form. Start destination is chosen from
  DataStore (signed in → fleet, else → login).
- **Logic layer**: one ViewModel per screen built by `AppViewModelProvider`. `ServicesViewModel`
  combines the Room flow, the DataStore flow, the filter and the refresh/error flags into a single
  sealed `ServicesUiState`, so offline-with-cache, offline-without-cache, loading and content are
  all explicit branches.
- **Data layer** (`data/`): `FleetRepository` is the only class that knows about Retrofit, Room or
  DataStore. It swaps the live client for `DemoVantisApi` when demo mode is on, maps HTTP failures
  to a small `FleetError` type, and writes every successful fetch into Room.
- **Auth**: `POST /login` (form) → 303 + `vantisd_session` cookie. OkHttp has redirects disabled so
  the cookie is visible; an interceptor adds it to every later request. A 401 flips
  `sessionExpired` and the list shows a "Sign in" action.

## Screens

| Screen | Description | Screenshot |
|--------|-------------|------------|
| Login | Server, user name, password; demo-mode shortcut | <img src="docs/screenshots/01_login.png" width="200"> |
| Login (error) | Real 401 from `fleet.vantis.nexus` over WireGuard | <img src="docs/screenshots/02_login_error.png" width="200"> |
| Services | Counts, filters, status + health, quick start | <img src="docs/screenshots/03_services.png" width="200"> |
| Services (Problems filter) | Restart loops, failed health checks, drift | <img src="docs/screenshots/04_problems.png" width="200"> |
| Service detail | Status card, actions, unit facts, log tail | <img src="docs/screenshots/05_detail.png" width="200"> |
| Confirm dialog | Stop / restart a running service | <img src="docs/screenshots/06_confirm.png" width="200"> |
| GPU admission blocked | Server 409 turned into a dialog with holders | <img src="docs/screenshots/07_blocked.png" width="200"> |
| Host | GPU, interfaces, storage, firewall | <img src="docs/screenshots/09_host.png" width="200"> |
| Settings | Account, auto-refresh, log length | <img src="docs/screenshots/10_settings.png" width="200"> |

## Installation / Run Instructions
1. Clone the repo:
   ```bash
   git clone https://github.com/ryanjakegarcia/vantis-android.git
   ```
2. Open in Android Studio (Ladybug 2024.2 or newer, JDK 17+). Let Gradle sync; it needs the
   Android 15 (API 35) platform and Build-Tools 35.
3. Run the `app` configuration on an emulator or device (Android 8.0 / API 26+).
4. On the login screen either tap **"No tunnel? Try demo mode"**, or connect the device to the
   WireGuard overlay and sign in with a vantisd admin account.

Quickest demo without Android Studio (needs only the Android SDK and an emulator):
```bash
./demo.sh            # start an emulator, build + install, open on the login screen
./demo.sh storage    # show where data lives: code, live Room table, DataStore keys
./demo.sh reset      # back to a clean login screen
```

Command line:
```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # DTO parsing tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Team Member Contributions
- **Ryan Garcia:** everything — vantisd API integration, data layer (Retrofit, Room, DataStore),
  ViewModels, all five screens, navigation, demo server, tests, README.

## Roadmap
- Live log streaming via the daemon's SSE endpoints
- Console input for stdin-driven game servers (`/api/services/{name}/console`)
- Friend-tier accounts through the portal channel (view + start only)
- Uptime Kuma bars on service cards

## AI Disclosure
- AI was used to help organize the project, manage the repository. and generate snippets of skeleton code. All code was reviewed and tested by Ryan Garcia.
