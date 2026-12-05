package eu.edzards.handyapp.feature.calendar.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZoneOffset

const val BIRTHDAYS_CALENDAR_ID = "birthdays"
private const val BIRTHDAY_COLOR = 0xFF0B8043.toInt()

/** Read-only access to the device calendar provider and contact birthdays. */
class ExternalCalendars(private val context: Context) {
    private val resolver get() = context.contentResolver

    private fun granted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun readableSources(): Set<CalendarSource> = buildSet {
        if (granted(Manifest.permission.READ_CALENDAR)) add(CalendarSource.SYSTEM)
        if (granted(Manifest.permission.READ_CONTACTS)) add(CalendarSource.BIRTHDAYS)
    }

    /** Calendars currently offered by the providers; rows keep deterministic ids so visibility survives re-syncs. */
    suspend fun calendars(): List<Calendar> = withContext(Dispatchers.IO) {
        buildList {
            if (granted(Manifest.permission.READ_CALENDAR)) {
                resolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    arrayOf(
                        CalendarContract.Calendars._ID,
                        CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                        CalendarContract.Calendars.CALENDAR_COLOR,
                    ),
                    null, null, null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        val externalId = c.getLong(0).toString()
                        add(Calendar("system-$externalId", c.getString(1).orEmpty(), c.getInt(2), CalendarSource.SYSTEM, externalId))
                    }
                }
            }
            if (granted(Manifest.permission.READ_CONTACTS)) {
                add(Calendar(BIRTHDAYS_CALENDAR_ID, context.getString(R.string.calendar_birthdays), BIRTHDAY_COLOR, CalendarSource.BIRTHDAYS))
            }
        }
    }

    suspend fun events(from: Instant, to: Instant, calendars: List<Calendar>, zone: ZoneId): List<Event> =
        withContext(Dispatchers.IO) {
            val system = calendars.filter { it.source == CalendarSource.SYSTEM && it.externalId != null }
            val birthdays = calendars.firstOrNull { it.source == CalendarSource.BIRTHDAYS }
            buildList {
                if (system.isNotEmpty() && granted(Manifest.permission.READ_CALENDAR)) {
                    addAll(systemEvents(from, to, system, zone))
                }
                if (birthdays != null && granted(Manifest.permission.READ_CONTACTS)) {
                    addAll(birthdayEvents(from, to, birthdays.id, zone))
                }
            }
        }

    private fun systemEvents(from: Instant, to: Instant, calendars: List<Calendar>, zone: ZoneId): List<Event> {
        val idByExternal = calendars.associate { it.externalId!! to it.id }
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from.toEpochMilli())
            ContentUris.appendId(it, to.toEpochMilli())
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID,
        )
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN (${idByExternal.keys.joinToString { "?" }})"
        return buildList {
            resolver.query(uri, projection, selection, idByExternal.keys.toTypedArray(), null)?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(5) == 1
                    var start = Instant.ofEpochMilli(c.getLong(1))
                    var end = Instant.ofEpochMilli(c.getLong(2))
                    if (allDay) { // provider stores all-day instances at UTC midnight
                        start = start.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant()
                        end = end.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant()
                    }
                    add(
                        Event(
                            id = "system-${c.getLong(0)}-${c.getLong(1)}",
                            calendarId = idByExternal.getValue(c.getLong(6).toString()),
                            title = c.getString(3).orEmpty(),
                            description = c.getString(4).orEmpty(),
                            start = start,
                            end = end,
                            allDay = allDay,
                        ),
                    )
                }
            }
        }
    }

    private fun birthdayEvents(from: Instant, to: Instant, calendarId: String, zone: ZoneId): List<Event> {
        val firstYear = from.atZone(zone).year
        val lastYear = to.atZone(zone).year
        return buildList {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.Data.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Event.START_DATE,
                ),
                "${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.CommonDataKinds.Event.TYPE} = ?",
                arrayOf(
                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString(),
                ),
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val day = parseMonthDay(c.getString(2).orEmpty()) ?: continue
                    for (year in firstYear..lastYear) {
                        val date = day.atYear(year)
                        val start = date.atStartOfDay(zone).toInstant()
                        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
                        if (start < to && end > from) {
                            add(Event("birthday-${c.getLong(0)}-$year", calendarId, c.getString(1).orEmpty(), start = start, end = end, allDay = true))
                        }
                    }
                }
            }
        }.distinctBy { it.id } // linked raw contacts can each carry the same birthday
    }

    /** Contacts store birthdays as `yyyy-MM-dd` or `--MM-dd` (no year). */
    private fun parseMonthDay(raw: String): MonthDay? = runCatching {
        if (raw.startsWith("--")) MonthDay.parse(raw.take(7)) else MonthDay.from(LocalDate.parse(raw.take(10)))
    }.getOrNull()
}
