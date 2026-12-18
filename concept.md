# Personalized assistant app for my personal use
MVVM / Clean Architecture, Jetpack Compose, Unified database to allow smart crossover features

No unnecessary text or other annoying marks of vibecoded apps.

## Functionality
### Notes
- Folder structure
- Note types:
  - Generic (Widget-based) Notes.
    - Widgets:
      - Generic text notes (Default widget for whenever no other Widget is active)
      - (Shopping-)lists
    - Widgets ordered linearly from top to bottom
  - Special hard coded diary note
    - Self-defined fields. Allows updating the diary fields without invalidating previous diary entries.
    - Automatically a new entry for each day (Updates 6AM the next day)
    - Field types: Scale from 1-10, Mood scale with emojis, Simple Yes/No, Custom multiple choice, Question - Free text
  - List of ideas for activities for a specific category
    - Metadata (Motivation, free text for description, space for spontaneous ideas)
    - This list syncs with the calendar and allows you to automatically fill a time slot with suggested activities. Depending on whether the suggestions is you accepted or rejected, the motivation is updated.
    - Optional deadline with notifications per activity: an all-day event in the activity's category in a built-in "Deadlines" calendar, read-only in the calendar and kept in sync with the activity; its display is toggled with the device calendars and birthdays.

### Calendar
- Allows daily, multi-day, monthly and schedule views.
- Weekly schedule editor
  - Allows for regular events, as well as time slots for categories
  - One week can be assigned a schedule. Allows bulk-editing multiple weeks i.e. to apply class schedules to a while semester excluding holidays (By selecting all the weeks one by one). After the schedule is applied, the week can be modified independently of the plan.
- Multiple calendars including system calendars and contact birthdays. Allows easy toggling of displaying calendars.
- Two types of recurring reminders: Always at the same time or a cooldown restarting upon completion.

## UI/UX Design
Material 3
Global navigation through navigation drawer. One section for the calendar views (Schedule, daily, multi-day, monthly) and one section for notes, diary and activities. Smooth but subtle animations and haptic feedback where it makes sense.

Notes design should be inspired by default Material 3 file browser
Notes should be basic cards that are square-ish with a small preview
Diary and the activity lists should display as two pinned top-level "folders" opening their hardcoded views. Diary opening todays entry from which navigating through the history is possible, activity lists opening all activity lists as "single notes". New notes or activities can be added through a FAB.

Calendar heavily inspired by Google Calendar:
- Event management
  - Event creation
    0. (Tap day if in monthly mode,)
    1. Tap into free space the schedule, creating an outline of an event with two drag handles on the top and bottom
    2. drag handles to resize the event, drag anywhere to move the event
    3. Tap outline to create the event and fill in detail
  - Event retiming (From view where daily schedules are visible):
    Tap and hold event. Then either drag and drop to move, or (if released without moving), display outline with handles again
  - Tap event to edit details
  - Display a short event overlapping a long one with the short one on top of the long one. Otherwise side-by-side.
- Top app bar with event search and date selector.
- Vertical zooming on both daily views.
- Multi day view 3-day in vertical and 7 day in horizontal.

I want configurable notifications for each event and reminder, as well as a configurable daily diary notification.

## Future plans (Only to keep in mind when designing the existing systems to be adaptable to this.)
- More widgets (Images, GPS tracks, ...)
- Create back end to also sync data to a server for multi-device synchronization + Create Linux desktop app
