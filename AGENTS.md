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
- Schema version stays at 1 until the first release: edit entities freely, commit the regenerated
  `app/schemas/.../1.json`, reinstall the app on schema change. After release: bump the version, add an
  `AutoMigration` or `Migration`, never use destructive fallback.

## UI

- Material 3, colors from `MaterialTheme.colorScheme`, all user-visible strings in `res/values/strings.xml`.
- No filler text, placeholder copy, emoji or explanatory captions. Show data, not descriptions of it.
- Subtle animations and haptics only where they aid the interaction.

## Code style

- Kotlin official style, trailing commas, small files grouped by type of concern.
- No comments that restate code; one-line KDoc only for non-obvious constraints.
- Commits: small and logical, imperative subject (`Add diary entry screen`), body only when the why is not
  obvious. Do not commit `.claude/` or unrelated changes.
