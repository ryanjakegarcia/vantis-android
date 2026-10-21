# ShelfLife

CPSC 411A final project. An Android pantry tracker written in Kotlin with Jetpack Compose.

## Team Members
- Ryan Garcia (GitHub: ryanjakegarcia)
<!-- add remaining teammates: - Name (GitHub: handle) -->

## Project Description
ShelfLife keeps a running inventory of the food in your fridge, freezer and pantry, with a
best-by date on every item. The home screen sorts everything by urgency and highlights what
is expiring soon or already expired, so you can cook it, freeze it, or toss it before it
quietly goes bad in the back of the fridge. Items can be added, edited, consumed one at a
time, or swiped away (with undo). A settings screen lets each user tune what "expiring soon"
means, how the list is sorted, and the app theme.

## Problem the Application Solves
Households throw away a large share of the groceries they buy, mostly because nobody remembers
what is in the fridge or when it expires. ShelfLife gives you a single glanceable list, colour
coded by urgency, so wasted food (and money) goes down.

## Main Features
- **Pantry overview** with live counts of total / expiring soon / expired items and filter chips
  (All, Expiring soon, Expired, Fresh).
- **Colour-coded expiry badges** ("Expires tomorrow", "Expired 2 days ago") computed from a
  single, unit-tested rule shared by every screen.
- **Add / Edit item form** with validation, category and storage-location chips, Material 3
  date picker, and optional notes.
- **Item detail** with "Used one" / "Add one" quantity controls and a confirm-before-delete dialog.
- **Swipe-to-delete with Undo** snackbar on the pantry list.
- **Settings** (persisted): expiring-soon window (1–14 days), sort order, light / dark / system theme.
- **Proper UI states**: loading spinner, empty pantry, empty filter result, item-not-found,
  form validation errors.
- **Seed data** on first launch so the demo is never an empty screen.

## Technologies Used
- Kotlin 2.0
- Jetpack Compose + Material 3 (entire UI)
- Navigation Compose (screen transitions with typed route arguments)
- ViewModel + StateFlow (state management, survives rotation)
- Room 2.6 (persistent pantry database, Flow-based queries)
- Jetpack DataStore Preferences (persistent user settings)
- Kotlin Coroutines / Flow
- JUnit 4 (unit tests for the expiry business rule)
- Gradle 8.11, Android Gradle Plugin 8.7, KSP for Room codegen

## Architecture Overview
MVVM with a strict one-way flow: the UI only renders state and sends events; ViewModels own
state and logic; repositories own data.

```
┌─────────────────────── UI layer (Compose) ───────────────────────┐
│  PantryScreen   ItemDetailScreen   EditItemScreen   SettingsScreen│
│        ▲ collectAsStateWithLifecycle()        │ events (lambdas)  │
└────────┼──────────────────────────────────────┼───────────────────┘
         │ StateFlow<UiState>                   ▼
┌─────────────────── Logic layer (ViewModels) ─────────────────────┐
│ PantryViewModel  ItemDetailViewModel  EditItemViewModel  Settings │
│   combine(room flow, datastore flow, filter) -> sealed UiState    │
└────────┬─────────────────────────────────────────────────────────┘
         │ suspend fun / Flow
┌─────────────────── Data layer ───────────────────────────────────┐
│ PantryRepository ──► PantryDao ──► Room (shelflife.db)            │
│ SettingsRepository ──► DataStore<Preferences>                     │
│ expiryStatus() pure business rule (unit tested)                   │
└──────────────────────────────────────────────────────────────────┘
```

- **UI layer:** `ui/` package. Each screen is a stateless composable fed by a ViewModel.
  Screens never touch Room or DataStore. `ShelfLifeNavHost` holds every route in one `Routes` object.
- **Logic layer:** one ViewModel per screen, created through `AppViewModelProvider` (a
  `viewModelFactory` that injects repositories from the `Application`). Screen-scoped state lives in
  the ViewModel; app-scoped state (theme) is read directly from DataStore in `MainActivity`.
- **Data layer:** `data/` package. `PantryItem` entity, `PantryDao`, `ShelfLifeDatabase`,
  `PantryRepository`, `SettingsRepository`.
- **State management:** `MutableStateFlow` in ViewModels, exposed as read-only `StateFlow`,
  combined with Room/DataStore flows via `combine` + `stateIn`. UI states are sealed interfaces
  (`Loading` / `Content` / `NotFound`) so every branch is handled explicitly. Form state is a
  single data class with validation fields.

## Screens

| Screen | Description | Screenshot |
|--------|-------------|------------|
| Pantry (home) | Counts, filter chips, sorted list with expiry badges, swipe-to-delete, FAB to add | <img src="docs/screenshots/01_pantry.png" width="220"> |
| Item detail | Status card, quantity / location / notes, Used one / Add one, edit & delete | <img src="docs/screenshots/02_detail.png" width="220"> |
| Add / Edit item | Validated form, category & location chips, date picker | <img src="docs/screenshots/03_edit.png" width="220"> |
| Settings | Expiring-soon window slider, sort order, theme (DataStore) | <img src="docs/screenshots/04_settings.png" width="220"> |
| Dark theme | Theme preference persists across restarts | <img src="docs/screenshots/05_pantry_dark.png" width="220"> |
| Validation state | Error shown when saving with an empty name | <img src="docs/screenshots/06_validation.png" width="220"> |

## Installation / Run Instructions
1. Clone the repo:
   ```bash
   git clone https://github.com/ryanjakegarcia/shelflife.git
   ```
2. Open the folder in Android Studio (Ladybug 2024.2 or newer; needs JDK 17+).
3. Let Gradle sync. Required SDK components: Android 15 (API 35) platform and Build-Tools 35.
4. Run the `app` configuration on an emulator or device running Android 8.0 (API 26) or newer.

Command line alternative:
```bash
./gradlew assembleDebug          # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # runs unit tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Team Member Contributions
- **Ryan Garcia:** project setup, data layer (Room, DataStore), ViewModels, all four screens,
  navigation, theme, unit tests, README.
<!-- add teammates' contributions here -->
