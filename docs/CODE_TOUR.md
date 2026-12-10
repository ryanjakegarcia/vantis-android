# Code tour

A guided walk through the Vantis code: where each piece lives and how data moves through the
app. Every path below is relative to `app/src/main/java/com/cpsc411a/vantis/`.

## The big picture in one sentence

Compose screens observe a **ViewModel**. The ViewModel calls one **repository**. The repository
gets fresh data from the **REST API** (Retrofit), saves a snapshot in **Room**, and reads its
settings and session from **DataStore**.

```
Screen (Compose)  ──observes──▶  ViewModel (StateFlow<UiState>)
                                     │ calls
                                     ▼
                              FleetRepository
                   ┌─────────────┼──────────────┐
                   ▼             ▼              ▼
          VantisApi (REST)   Room (vantis.db)   DataStore (settings)
          or DemoVantisApi
```

## Where is the data stored?

There are three kinds of storage, each with its own job.

### 1. Room database: the service list snapshot
- **What:** the last list of services fetched from the server. The list shows up instantly on
  launch and stays visible if the network drops.
- **File on the device:** `/data/data/com.cpsc411a.vantis/databases/vantis.db`, table
  `services`.
- **Table definition:** `data/local/ServiceEntity.kt`
  - `@Entity(tableName = "services") data class ServiceEntity`: one row per service, with
    `name` as the `@PrimaryKey`.
  - `actions` and `allowed` are comma-separated strings, because Room can't store a
    `List<String>` without a type converter.
- **Queries (DAO):** same file, `interface ServiceDao`
  - `observeAll()` returns a `Flow`, so the UI updates automatically when the table changes.
  - `upsertAll()` uses `OnConflictStrategy.REPLACE`, so it inserts new rows and updates
    existing ones.
  - `deleteAllExcept()` removes services the server no longer reports.
- **Database class:** same file, `abstract class VantisDatabase : RoomDatabase()`.
- **Where it's created:** `AppContainer.kt`, line 17:
  `Room.databaseBuilder(context, VantisDatabase::class.java, "vantis.db")`.
- **Where it's written:** `data/FleetRepository.kt` → `refreshServices()`. It calls the API,
  maps each result with `toEntity()`, then runs `dao.upsertAll(...)`.

### 2. DataStore: settings and session
- **What:** server URL, user name, session cookie, demo-mode flag, auto-refresh interval, and
  log length.
- **File on the device:** `/data/data/com.cpsc411a.vantis/files/datastore/vantis_settings.preferences_pb`.
- **Code:** `data/SettingsRepository.kt`
  - Line 32: `preferencesDataStore(name = "vantis_settings")` creates the store.
  - The `Keys` object defines one typed key per setting.
  - `settings: Flow<Settings>` reads every key and fills in defaults.
  - `saveSession()`, `setDemoMode()`, `setAutoRefreshSeconds()` and the other setters write
    with `dataStore.edit { }`.

### 3. REST API: the real data source
- **What:** the vantisd server (Go) running on the host machine. The app has no backend of its
  own: it's a client for an existing JSON API.
- **Endpoints:** `data/remote/VantisApi.kt`, a Retrofit interface (`@GET("api/services")`,
  `@POST("api/services/{name}/{action}")`, and so on).
- **HTTP client:** `data/remote/VantisApiFactory.kt`. An OkHttp interceptor adds the
  `vantisd_session` cookie to every request. `followRedirects(false)` lets login read the
  cookie off the 303 response.
- **JSON → Kotlin:** `data/remote/Dtos.kt` (kotlinx.serialization `@Serializable` classes).
- **Demo mode:** `data/remote/DemoVantisApi.kt` implements the same `VantisApi` interface with
  in-memory fake data. The repository swaps it in when demo mode is on (`FleetRepository`
  `init` block), so no screen knows the difference.

## Showing the database live

**Android Studio (easiest):** run the app, then open **View → Tool Windows → App Inspection →
Database Inspector**. Pick `vantis.db` → `services` to see the rows. Turn on "Live updates",
tap Start on a service, and the row changes.

**Command line** (debug builds only):
```bash
adb shell run-as com.cpsc411a.vantis sqlite3 databases/vantis.db \
  "SELECT name, status, running, vramMb FROM services;"
```

Don't open the DataStore file while signed in to the real server: it contains the session
cookie. In demo mode there's no cookie to leak.

## How a screen gets its data (Services as the example)

1. **Screen:** `ui/services/ServicesScreen.kt`
   - Line 70: `viewModel.uiState.collectAsStateWithLifecycle()`
   - Line 95: `when (val state = uiState)` shows a spinner, an error, or the list.
2. **ViewModel:** `ui/services/ServicesViewModel.kt`
   - `sealed interface ServicesUiState` has three states: `Loading`, `Failed`, and `Content`.
   - `uiState` uses `combine(...)` to merge the Room `Flow`, the selected filter, the refresh
     flag and the last error into one state object.
   - `refresh()` calls `repository.refreshServices()`. When Room updates, the `Flow` emits and
     the screen recomposes on its own.
   - The `init` block starts auto-refresh on the interval stored in DataStore.
3. **Repository:** `data/FleetRepository.kt` → `refreshServices()` → API → Room.

This is "single source of truth": the screen always reads from Room, and the network only
updates Room.

## Navigation

`ui/navigation/VantisNavHost.kt`
- `object Routes` defines the routes: `login`, `services`, `service/{name}`, `host`,
  `settings`.
- `service/{name}` passes the service name as a nav argument. `ServiceDetailViewModel` reads
  it from `SavedStateHandle`.
- Login and sign-out navigate with `popUpTo(0) { inclusive = true }` to clear the back stack,
  so Back from the fleet never returns to the login form.
- The start destination is chosen in `MainActivity.kt`: `services` if DataStore holds a
  session, `login` otherwise.

## Separating UI from logic (MVVM)

- **UI:** `ui/*/…Screen.kt`. Composables only. They render state and pass clicks to the
  ViewModel.
- **Logic:** `ui/*/…ViewModel.kt`. Holds state in `StateFlow` and runs work in
  `viewModelScope`, so it survives rotation.
- **Data:** `data/`. Repositories, Room, DataStore and Retrofit.
- **Wiring:** `AppContainer.kt` builds the database and repositories once (manual dependency
  injection). `ui/AppViewModelProvider.kt` is the factory that hands them to each ViewModel.

## UI states and error handling

- Each screen has a sealed `UiState`: Loading, Failed, or Content.
- Network errors become a `FleetError` (`FleetRepository.kt`): Unauthorized, Forbidden,
  Unreachable, or Http. `describe()` turns each one into a readable message.
- If the server is unreachable but Room has data, the list still shows, with an offline banner
  (`offlineReason`).
- A 409 response from the server (GPU full) becomes `ActionResult.Blocked`. The detail screen
  then shows the "GPU is full" dialog, with **Start anyway** resending the request with
  `confirm = "vram"`.

## Likely questions, short answers

- **"Where is the data stored?"** Room for the service snapshot, DataStore for settings and the
  session, and the real data lives on the vantisd server behind a REST API. Then show
  `ServiceEntity.kt` and the Database Inspector.
- **"Why Room and DataStore?"** Room is for structured rows you query, like the service list.
  DataStore is for small key/value settings. They're the modern replacements for SQLite helpers
  and SharedPreferences.
- **"What happens without internet?"** The list still loads from Room, and a banner says it's
  offline. Demo mode needs no network at all.
- **"How does login work?"** It POSTs the form to `/login` (`FleetRepository.login`), reads the
  `vantisd_session` cookie from the 303 response, and saves it in DataStore. The interceptor
  attaches it to every later request.
- **"Is the cookie stored securely?"** It's stored as plain text in app-private storage, which
  other apps can't read. A production version would encrypt it with the Android Keystore. Say
  so honestly.
- **"Coroutines?"** Repository functions are `suspend`. ViewModels launch them in
  `viewModelScope`. Room and DataStore expose `Flow`s.
- **"Tests?"** `app/src/test/.../DtoParsingTest.kt` checks that real server JSON parses into the
  DTOs. Run it with `./gradlew testDebugUnitTest`.
