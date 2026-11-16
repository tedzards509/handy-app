# Handy app

Personal Android assistant: widget-based notes, a daily diary with self-defined fields, activity idea lists,
a Google-Calendar-style calendar with weekly schedule templates, and recurring reminders. All features share
one Room database so they can cross-reference each other (activity lists fill calendar category slots, etc.).
Full product spec: [concept.md](concept.md).

Kotlin, Jetpack Compose, Material 3, Room, Navigation Compose, WorkManager. Single Gradle module, minSdk 33.

## Architecture

MVVM + Clean Architecture, package-by-feature, manual DI.

```
MainActivity -> AppShell (drawer + NavHost)
                   |
             XxxScreen (Compose)  -- appViewModel { ... } -->  XxxViewModel
                                                                   |
                                                    domain: XxxRepository (interface), models
                                                                   |
                                                    data: XxxRepositoryImpl -> XxxDao -> AppDatabase
HandyApp (Application) -> AppContainer: AppDatabase, Clock, all repositories
```

## Package map (`eu.edzards.handyapp`)

```
HandyApp.kt, MainActivity.kt
core/
  Ids.kt                 newId() (UUID string ids)
  db/                    AppDatabase (all entities), Converters
  di/                    AppContainer, appViewModel() factory helper
  time/                  diary day (06:00 rollover), week start (Monday)
  navigation/            routes, drawer sections, AppShell (drawer + NavHost)
  notification/          notification rules for events, reminders and the daily diary prompt
  ui/                    ScreenScaffold, theme/
feature/
  notes/                 folders, notes, ordered widgets (type + JSON payload)
  diary/                 field definitions, entries per day, field values
  activities/            activity lists (linked to calendar categories), ideas with motivation
  calendar/              calendars, categories, events, schedule templates, week assignments
  reminders/             FIXED_TIME and COOLDOWN reminders, completion history
```

Each feature has `data/` (entities, DAO, repository impl), `domain/` (models, repository interface) and
`ui/` (screens, ViewModels).

## Extending

- **Feature / screen**: add a `@Serializable` route in `core/navigation/Routes.kt`, a `composable<Route>` in
  `AppShell`, and the screen in `feature/<name>/ui/`. Top-level screens use `ScreenScaffold`. Get a
  ViewModel with `appViewModel { handle -> XxxViewModel(xxxRepository, handle) }`.
- **Note widget type**: add a `@Serializable` subclass of `WidgetContent` (`feature/notes/domain/NoteModels.kt`)
  and a type key + branch in `WidgetCodec`. No schema change needed.
- **Diary field type**: add a value to `DiaryFieldType`, decide which `DiaryValue` column it uses
  (`number`, `text` or `optionIds`), and render it in the diary UI. Enums are stored by name: never rename.
- **Table**: add the entity to `AppDatabase.entities`, its DAO accessor, and wire a repository in `AppContainer`.
  See schema rules in [AGENTS.md](AGENTS.md).

## Build and run

```
./gradlew :app:assembleDebug          # build
./gradlew :app:installDebug           # install on a connected device
./gradlew :app:testDebugUnitTest      # JVM tests
```
