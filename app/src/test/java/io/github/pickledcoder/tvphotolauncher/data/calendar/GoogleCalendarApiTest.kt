package io.github.pickledcoder.tvphotolauncher.data.calendar

import io.github.pickledcoder.tvphotolauncher.model.FamilyCalendar
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/** Unit tests for [GoogleCalendarApi] calendar list and event parsing. */
class GoogleCalendarApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: GoogleCalendarApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api =
            GoogleCalendarApi(
                httpClient = OkHttpClient(),
                json = Json { ignoreUnknownKeys = true },
                baseUrl = server.url("").toString().trimEnd('/'),
            )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchCalendars_parsesMultipleFamilyCalendars() =
        runTest {
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "items": [
                        {
                          "id": "primary",
                          "summary": "Peter",
                          "backgroundColor": "#4285F4",
                          "primary": true
                        },
                        {
                          "id": "kids@group.calendar.google.com",
                          "summary": "Original Name",
                          "summaryOverride": "Kids Schedule",
                          "backgroundColor": "#0F9D58"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val calendars = api.fetchCalendars("token").getOrThrow()
            assertEquals(2, calendars.size)
            assertEquals("Peter", calendars[0].summary)
            assertTrue(calendars[0].isPrimary)
            assertEquals("Kids Schedule", calendars[1].summary)
            assertEquals("#0F9D58", calendars[1].colorHex)
        }

    @Test
    fun fetchEvents_parsesTimedAndAllDayEventsAndSkipsCancelled() =
        runTest {
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "items": [
                        {
                          "id": "ev1",
                          "summary": "School Pickup",
                          "start": { "dateTime": "2026-12-30T15:00:00Z" },
                          "end": { "dateTime": "2026-12-30T15:30:00Z" },
                          "status": "confirmed"
                        },
                        {
                          "id": "ev2",
                          "summary": "Family Holiday",
                          "start": { "date": "2026-12-31" },
                          "end": { "date": "2027-01-01" },
                          "status": "confirmed"
                        },
                        {
                          "id": "ev3",
                          "summary": "Cancelled Meeting",
                          "start": { "dateTime": "2026-12-30T16:00:00Z" },
                          "status": "cancelled"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val cal = FamilyCalendar(id = "kids", summary = "Kids", colorHex = "#0F9D58")
            val events =
                api
                    .fetchEvents(
                        accessToken = "token",
                        calendar = cal,
                        timeMin = Instant.parse("2026-12-30T00:00:00Z"),
                        timeMax = Instant.parse("2027-01-06T00:00:00Z"),
                        zoneId = ZoneOffset.UTC,
                    ).getOrThrow()

            assertEquals(2, events.size)
            assertEquals("School Pickup", events[0].title)
            assertEquals(false, events[0].isAllDay)
            assertEquals("Family Holiday", events[1].title)
            assertEquals(true, events[1].isAllDay)
        }
}
