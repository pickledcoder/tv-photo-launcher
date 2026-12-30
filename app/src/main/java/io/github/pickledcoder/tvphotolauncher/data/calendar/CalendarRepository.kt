package io.github.pickledcoder.tvphotolauncher.data.calendar

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.pickledcoder.tvphotolauncher.data.SettingsRepository
import io.github.pickledcoder.tvphotolauncher.data.auth.GoogleAuthRepository
import io.github.pickledcoder.tvphotolauncher.model.CalendarEvent
import io.github.pickledcoder.tvphotolauncher.model.FamilyCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Coordinates calendar syncing, local caching, and multi-calendar event merging. */
@Singleton
class CalendarRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val authRepository: GoogleAuthRepository,
        private val calendarApi: GoogleCalendarApi,
        private val settingsRepository: SettingsRepository,
        private val json: Json,
    ) {
        private val cacheFile: File
            get() = File(context.filesDir, "calendar_cache.json")

        private val _calendars = MutableStateFlow<List<FamilyCalendar>>(emptyList())
        val calendars: StateFlow<List<FamilyCalendar>> = _calendars.asStateFlow()

        private val _events = MutableStateFlow<List<CalendarEvent>>(loadCachedEvents())
        val events: StateFlow<List<CalendarEvent>> = _events.asStateFlow()

        private val _isSyncing = MutableStateFlow(false)
        val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        /** Refreshes the user's calendar list and upcoming 7 days of events. */
        suspend fun syncNow(): Result<Unit> =
            withContext(Dispatchers.IO) {
                val token =
                    authRepository.getValidAccessToken()
                        ?: return@withContext Result.failure(IllegalStateException("Not signed in"))

                _isSyncing.value = true
                _lastError.value = null

                try {
                    val calResult = calendarApi.fetchCalendars(token)
                    val fetchedCalendars = calResult.getOrThrow()

                    val settings = settingsRepository.settings.first()
                    val selectedIds =
                        if (settings.hasCustomizedCalendars) {
                            settings.selectedCalendarIds
                        } else {
                            fetchedCalendars.map { it.id }.toSet()
                        }

                    val updatedCalendars =
                        fetchedCalendars.map { it.copy(isSelected = selectedIds.contains(it.id)) }
                    _calendars.value = updatedCalendars

                    val zone = ZoneId.systemDefault()
                    val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant()
                    val sevenDaysLater = startOfToday.plus(7, ChronoUnit.DAYS)

                    val activeCalendars = updatedCalendars.filter { it.isSelected }
                    val mergedEvents =
                        activeCalendars
                            .flatMap { cal ->
                                calendarApi
                                    .fetchEvents(token, cal, startOfToday, sevenDaysLater, zone)
                                    .getOrDefault(emptyList())
                            }.sortedWith(
                                compareBy<CalendarEvent> { it.startEpochMillis }.thenBy { it.calendarName },
                            )

                    _events.value = mergedEvents
                    saveCachedEvents(mergedEvents)
                    Result.success(Unit)
                } catch (t: Throwable) {
                    _lastError.value = t.message ?: "Calendar sync failed"
                    Result.failure(t)
                } finally {
                    _isSyncing.value = false
                }
            }

        suspend fun toggleCalendarSelection(calendarId: String) {
            val current = _calendars.value
            val nextIds =
                current
                    .map { if (it.id == calendarId) it.copy(isSelected = !it.isSelected) else it }
                    .also { _calendars.value = it }
                    .filter { it.isSelected }
                    .map { it.id }
                    .toSet()
            settingsRepository.setSelectedCalendarIds(nextIds)
            syncNow()
        }

        fun clearLocalCache() {
            _calendars.value = emptyList()
            _events.value = emptyList()
            _lastError.value = null
            runCatching { cacheFile.delete() }
        }

        private fun loadCachedEvents(): List<CalendarEvent> =
            runCatching {
                if (!cacheFile.exists()) return emptyList()
                json.decodeFromString<List<CalendarEvent>>(cacheFile.readText())
            }.getOrDefault(emptyList())

        private fun saveCachedEvents(events: List<CalendarEvent>) {
            runCatching {
                cacheFile.writeText(json.encodeToString(events))
            }
        }
    }
