# Agent guide

Read [concept.md](concept.md) (spec) and [README.md](README.md) (architecture, package map) first.

## Commands

- Compile: `./gradlew -q :app:compileDebugKotlin`
- Verify before every commit: `./gradlew -q :app:assembleDebug :app:testDebugUnitTest`

## Layering

- `ui` -> `domain` <- `data`. UI never touches DAOs or entities; domain has no Android or Room imports.
- Features reference each other only through domain repository interfaces and ids (e.g. `ActivityList.categoryId`).
- Use cases only when logic spans repositories (e.g. applying a schedule template to weeks). Otherwise the
  ViewModel calls the repository directly. Pure domain logic goes in extension functions next to the model
  (see `Reminder.nextDueAfterCompletion`) and gets a JVM test.
- DI is manual: add repositories to `core/di/AppContainer`, obtain ViewModels with `appViewModel { }`. No Hilt.
- Inject `Clock` instead of calling `System.currentTimeMillis()` in data code.

## Database

- One database: `core/db/AppDatabase`. Entities live in their feature's `data/` package.
- Every table: `id: String` (UUID via `newId()`, or a deterministic natural key such as an ISO date where
  rows must merge across devices), `updatedAt: Long` (epoch millis, set by the repository), `deleted: Boolean`.
- Never hard-delete; set `deleted = 1` and bump `updatedAt`. Every query filters `deleted = 0`.
- No foreign key constraints (sync must accept rows in any order); index every `xxxId` column instead.
- Times: `Long` epoch millis in entities, `Instant` in domain. Dates: `LocalDate` (ISO string column).
- Enums are stored by name: never rename or remove a constant.
- Diary fields are never mutated in meaning: archive and replace (see `DiaryField` KDoc).
- Schema version 1 is the first stable release and holds real data. Never edit a shipped schema: bump `version`,
  add an `AutoMigration` (or a `Migration` with a test), commit the new `app/schemas/.../N.json`, never use
  destructive fallback. Persisted JSON (diary options) has no Room migration: only add fields with
  defaults, never rename them.

## UI

- Material 3, colors from `MaterialTheme.colorScheme`, all user-visible strings in `res/values/strings.xml`.
- No filler text, placeholder copy, emoji or explanatory captions. Show data, not descriptions of it.
- Subtle animations and haptics only where they aid the interaction.
- Never change the displayed text in an `OutputTransformation` (no `replace`/`insert`/`delete`, no ParagraphStyle):
  the keyboard reads the displayed text and edits the stored one. Style with SpanStyles only.
- Check `core/ui` before writing any UI and reuse it (README lists the components). UI needed by a second screen
  moves into `core/ui` with generic parameters (no feature types) and gets a Robolectric test.
- Option groups (type pickers, toggles, choices) use `SingleChoiceButtonGroup`/`MultiChoiceButtonGroup`:
  `connected = true` (default) for short fixed labels in one row, `connected = false` for user-defined labels that wrap.
  They carry their own haptics; do not use chips or segmented buttons for this.
- Haptics only through `rememberHaptics()`: `confirm` save/FAB, `reject` delete, `tick` discrete steps and drags,
  `toggle` checkboxes/switches, `longPress` long-press or drag start.
- Navigation: drawer items go through `navigateToDrawerItem`; screens navigate with `navigateFrom(entry, route)` and
  go back with `popFrom(entry)` (both act only while `entry` is the current entry, so double taps pop/open once).
  Register destinations with `screen<Route>(navController) { }`, not `composable`: a popped screen is drawn above its
  destination while fading out, and `screen` swaps it for a plain background so it cannot swallow taps. The NavHost
  has an opaque background (no white flash). New routes go into their area graph (`CalendarGraph`, `NotesGraph`, ...) in `AppShell` and
  its mirror in `NavigationTest`.

## Testing

- Verify with tests only: no manual emulator clicking, never install to a physical device unless the user asks. Never `installRelease`: that is the user's app.
- All tests are JVM tests in `src/test`, run by `testDebugUnitTest`. Pure logic: plain JUnit.
- Compose UI: Robolectric + compose-ui-test. `@RunWith(AndroidJUnit4::class)`, `@get:Rule val rule =
  createComposeRule()`, `rule.setContent { }`, find nodes by text or content description, `performClick()`,
  `performTouchInput { }`, assert in `rule.runOnIdle { }`. Examples: `SharedComponentsTest`, `NavigationTest`.
- `src/test/resources/robolectric.properties` pins `sdk=36` and a plain `Application`, so `appViewModel` screens
  cannot run there: test stateless composables and ViewModels with fake repositories instead.

## Code style

- Kotlin official style, trailing commas, small files grouped by type of concern.
- No comments that restate code; one-line KDoc only for non-obvious constraints.
- Commits: small and logical, imperative subject (`Add diary entry screen`), body only when the why is not
  obvious. Do not commit `.claude/` or unrelated changes.
