package io.github.pickledcoder.tvphotolauncher.model

import kotlinx.serialization.Serializable

/** Represents a Google Calendar belonging to the user or a family member. */
@Serializable
data class FamilyCalendar(
    val id: String,
    val summary: String,
    val colorHex: String,
    val isPrimary: Boolean = false,
    val isSelected: Boolean = true,
)

/** Represents a single upcoming calendar event for display on the home agenda. */
@Serializable
data class CalendarEvent(
    val id: String,
    val calendarId: String,
    val calendarName: String,
    val colorHex: String,
    val title: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val isAllDay: Boolean,
    val location: String? = null,
)

/** Signed-in Google account summary. */
data class GoogleAccountState(
    val isSignedIn: Boolean = false,
    val email: String? = null,
    val isConfigured: Boolean = false,
)
