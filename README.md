# Handy app

Personal Android assistant: markdown notes, a daily diary with self-defined fields, activity lists with deadlines,
a Google-Calendar-style calendar with weekly schedule templates, and one-shot or recurring reminders. All features share
one Room database so they can cross-reference each other (activity lists fill calendar category slots, etc.).
Full product spec: [concept.md](concept.md).

Kotlin, Jetpack Compose, Material 3, Room, Navigation Compose. Single Gradle module, minSdk 33.

## Architecture

MVVM + Clean Architecture, package-by-feature, manual DI.

```
MainActivity -> AppShell (drawer + NavHost: CalendarGraph, NotesGraph, DiaryGraph, ActivitiesGraph)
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
  time/                  diary day (06:00 rollover), week start (Monday), DeviceClock (zone follows the device)
  navigation/            routes, drawer sections, AppShell (drawer + NavHost), Navigation (area back stacks,
                         popFrom/navigateFrom guards, screen<Route>() destinations)
  notification/          notification rules for events, reminders and the daily diary prompt
  ui/                    shared UI, check here first:
                           ScreenScaffold (optional tappable title), SubScreenScaffold (back button, optional snackbar host), AddFab, ExpandableFab (+ FabAction), SectionHeader, CheckRow, PlainTextField
                           SingleChoiceButtonGroup / MultiChoiceButtonGroup (M3E option groups; connected or wrapping),
                           EditorDialog (Delete left, Cancel, primary Save), ConfirmDialog, NameDialog, NameColorDialog
                           DateBadge (day number, filled circle for today)
                           ColorPicker (+ COLOR_PRESETS, ColorDot, ColorPickerDialog, colorToHex/parseHexColor), NotificationOffsetPicker (+ reminderText, splitOffset, OFFSET_UNITS)
                           DragReorderColumn (handle drag + a11y moves), DatePickerFor, TimePickerFor,
                           TimePickerButton, rememberSkeletonFormatter / rememberClockFormatter / rememberTimeFormatter
                           (configuration locale, device 24-hour setting), rememberHaptics, theme/
feature/
  notes/                 folders, notes (one markdown body each; title and preview derived), domain/markdown/ (line
                         parser, smart edits, live preview hidden ranges + cursor snapping, checklists, toolbar
                         formatting), ui/editor/ (one BasicTextField: input/output transformations, drawn overlay, tap
                         handling, toolbar). The displayed text equals the stored text character for character: the
                         keyboard reads the displayed text, so the output transformation only adds SpanStyles (no
                         ParagraphStyle, which adds empty lines). Inactive markers shrink to zero width, line spacing
                         comes from each line's newline size, long URLs hide their tail behind painted dots.
  diary/                 field definitions, entries per day, field values
  activities/            activity lists (linked to calendar categories), activities with motivation (1-10);
                         ActivityDeadlines keeps an activity's deadline event ("deadline-<id>", kind DEADLINE, the only
                         store of the date) in step with the activity and its list's category
  calendar/              one implicit own calendar (not user-managed; its visibility filters nothing), the built-in
                         deadlines calendar (read-only; toggle, recolour), read-only device and birthday calendars (toggle, recolour), categories, events, schedule templates,
                         week assignments and per-week notes (Weeks screen); a filled category slot is one event carrying its activity (activityTitle);
                         EventEditor also edits template items (template = true); reminder UI (agenda rows, grid
                         markers at the due time, editor, created from the calendar FAB)
  reminders/             ONCE, FIXED_TIME and COOLDOWN reminders, completion history (domain and data only)
```

Each feature has `data/` (entities, DAO, repository impl), `domain/` (models, repository interface) and
`ui/` (screens, ViewModels).

## Routes

`core/navigation/Routes.kt`. Four areas, each a nested graph with its own back stack:

- `CalendarGraph` (home, bottom of the stack): `ScheduleRoute`, `DailyRoute`, `MultiDayRoute`, `MonthlyRoute`,
  `WeeksRoute` (drawer, replace each other); `WeekTemplatesRoute` (template list, pushed from Weeks) and
  `WeekTemplateRoute(templateId)` (template editor). Reminders live in the calendar views, not a route.
- `NotesGraph`: `NotesRoute` (root), `NoteEditorRoute(noteId)`. The pinned Diary/Activities tiles switch areas.
- `DiaryGraph`: `DiaryRoute` (root), `DiaryFieldsRoute`.
- `ActivitiesGraph`: `ActivitiesRoute` (root), `ActivityListRoute(listId)`. Category slots are filled from the slot's
  event editor (`SlotFillViewModel`).

At most one side area sits above the calendar. Switching areas saves the shown side area's stack and restores the
target's; back from a side area root returns to the calendar; a side area's own drawer item resets it to its root.
Logic and guards in `core/navigation/Navigation.kt`, tested in `NavigationTest`.

## Extending

- **Feature / screen**: add a `@Serializable` route in `core/navigation/Routes.kt`, a `screen<Route>(navController)` in
  the right area graph in `AppShell` (and `NavigationTest`), and the screen in `feature/<name>/ui/`. Top-level screens use `ScreenScaffold`. Get a
  ViewModel with `appViewModel { handle -> XxxViewModel(xxxRepository, handle) }`.
- **Diary field type**: add a value to `DiaryFieldType`, decide which `DiaryValue` column it uses
  (`number`, `text` or `optionIds`), and render it in the diary UI. Enums are stored by name: never rename.
- **Table**: add the entity to `AppDatabase.entities`, its DAO accessor, and wire a repository in `AppContainer`.
  See schema rules in [AGENTS.md](AGENTS.md).

## Build and run

```
./gradlew :app:installDebug           # dev build: "Handy app Dev", eu.edzards.handyapp.dev
./gradlew :app:installRelease         # stable build: "Handy app", eu.edzards.handyapp, optimized
./gradlew :app:testDebugUnitTest      # JVM tests, including Robolectric Compose tests
```

The two builds install side by side with separate data. The release key is `~/.android/handyapp-release.jks`, its
password is in `local.properties`. Back up both: without them the stable app cannot be updated, only reinstalled
(which wipes its data). Raise `versionCode` when you like to tell stable builds apart. Judge performance on the release
build only; debug Compose builds are much slower.

## Status / known gaps

- Implemented: all of [concept.md](concept.md) except the items below.
- `DayGrid` swipes and event taps are driven in Robolectric (`DayGridSwipeTest`, `DayGridEventsTest`); tap-to-create
  outline, long-press retiming and pinch zoom are only covered by JVM tests of the grid math.
- Device calendars and contact birthdays are read-only and need runtime permissions. Their events are queried when the
  shown range or the shown calendars change, so changes made in another app appear only then.
- Event alarms are armed only for fire times within three days (events up to a year out are checked, so long offsets
  work); a daily refresh alarm, armed first on every reschedule, arms later ones.
- Applying a schedule template is not one transaction; re-assigning the week repairs a partial copy.
- The note editor's typing latency on long notes is covered by JVM tests only (parsing and live preview of a
  50,000-character note); keyboard behaviour is tested through a real InputConnection in Robolectric
  (`MarkdownEditorImeTest`), not with real keyboard apps. Wrapped list lines have no hanging indent.
- No sync, server or desktop client yet (the schema is shaped for it: UUID ids, `updatedAt`, soft delete).
