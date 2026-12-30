package io.github.pickledcoder.tvphotolauncher.data.calendar

import io.github.pickledcoder.tvphotolauncher.model.CalendarEvent
import io.github.pickledcoder.tvphotolauncher.model.FamilyCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class CalendarListResponse(
    @SerialName("items") val items: List<CalendarListEntry> = emptyList(),
)

@Serializable
private data class CalendarListEntry(
    @SerialName("id") val id: String,
    @SerialName("summary") val summary: String? = null,
    @SerialName("summaryOverride") val summaryOverride: String? = null,
    @SerialName("backgroundColor") val backgroundColor: String? = null,
    @SerialName("primary") val primary: Boolean = false,
)

@Serializable
private data class EventsListResponse(
    @SerialName("items") val items: List<EventEntry> = emptyList(),
)

@Serializable
private data class EventEntry(
    @SerialName("id") val id: String,
    @SerialName("summary") val summary: String? = null,
    @SerialName("location") val location: String? = null,
    @SerialName("start") val start: EventDateTime? = null,
    @SerialName("end") val end: EventDateTime? = null,
    @SerialName("status") val status: String? = null,
)

@Serializable
private data class EventDateTime(
    @SerialName("dateTime") val dateTime: String? = null,
    @SerialName("date") val date: String? = null,
)

/** REST client for Google Calendar API v3 (calendarList + events). */
@Singleton
class GoogleCalendarApi
    constructor(
        private val httpClient: OkHttpClient,
        private val json: Json,
        private val baseUrl: String = DEFAULT_BASE_URL,
    ) {
        @Inject
        constructor(
            httpClient: OkHttpClient,
            json: Json,
        ) : this(httpClient, json, DEFAULT_BASE_URL)

        /** Lists all calendars accessible to the signed-in account (including shared family calendars). */
        suspend fun fetchCalendars(accessToken: String): Result<List<FamilyCalendar>> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val request =
                        Request
                            .Builder()
                            .url("$baseUrl/calendar/v3/users/me/calendarList")
                            .header("Authorization", "Bearer $accessToken")
                            .build()
                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            error("Calendar list failed (${response.code}): $raw")
                        }
                        val parsed = json.decodeFromString<CalendarListResponse>(raw)
                        parsed.items.map { entry ->
                            FamilyCalendar(
                                id = entry.id,
                                summary = entry.summaryOverride ?: entry.summary ?: entry.id,
                                colorHex = entry.backgroundColor ?: "#4285F4",
                                isPrimary = entry.primary,
                            )
                        }
                    }
                }
            }

        /** Fetches upcoming events for [calendar] between [timeMin] and [timeMax]. */
        suspend fun fetchEvents(
            accessToken: String,
            calendar: FamilyCalendar,
            timeMin: Instant,
            timeMax: Instant,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Result<List<CalendarEvent>> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val url =
                        "$baseUrl/calendar/v3/calendars"
                            .toHttpUrl()
                            .newBuilder()
                            .addPathSegment(calendar.id)
                            .addPathSegment("events")
                            .addQueryParameter("singleEvents", "true")
                            .addQueryParameter("orderBy", "startTime")
                            .addQueryParameter("timeMin", timeMin.toString())
                            .addQueryParameter("timeMax", timeMax.toString())
                            .addQueryParameter("maxResults", "25")
                            .build()

                    val request =
                        Request
                            .Builder()
                            .url(url)
                            .header("Authorization", "Bearer $accessToken")
                            .build()

                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            error("Events fetch failed (${response.code}): $raw")
                        }
                        val parsed = json.decodeFromString<EventsListResponse>(raw)
                        parsed.items
                            .filter { it.status != "cancelled" }
                            .mapNotNull { entry ->
                                val startMillis = parseEventTime(entry.start, zoneId) ?: return@mapNotNull null
                                val endMillis = parseEventTime(entry.end, zoneId) ?: startMillis
                                val isAllDay = entry.start?.date != null && entry.start.dateTime == null
                                CalendarEvent(
                                    id = "${calendar.id}_${entry.id}",
                                    calendarId = calendar.id,
                                    calendarName = calendar.summary,
                                    colorHex = calendar.colorHex,
                                    title = entry.summary?.ifBlank { "(No title)" } ?: "(No title)",
                                    startEpochMillis = startMillis,
                                    endEpochMillis = endMillis,
                                    isAllDay = isAllDay,
                                    location = entry.location,
                                )
                            }
                    }
                }
            }

        private fun parseEventTime(
            dt: EventDateTime?,
            zoneId: ZoneId,
        ): Long? {
            if (dt == null) return null
            dt.dateTime?.let {
                return runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
            dt.date?.let {
                return runCatching {
                    LocalDate.parse(it).atStartOfDay(zoneId).toInstant().toEpochMilli()
                }.getOrNull()
            }
            return null
        }

        companion object {
            const val DEFAULT_BASE_URL = "https://www.googleapis.com"
        }
    }
