package io.github.pickledcoder.tvphotolauncher.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.pickledcoder.tvphotolauncher.model.LauncherSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Persists and exposes user launcher preferences via Jetpack DataStore. */
@Singleton
class SettingsRepository
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) {
        val settings: Flow<LauncherSettings> =
            dataStore.data.map { prefs ->
                val pinnedRaw = prefs[KEY_PINNED_PACKAGES].orEmpty()
                val pinnedList =
                    if (pinnedRaw.isBlank()) {
                        emptyList()
                    } else {
                        pinnedRaw.split(",").filter { it.isNotBlank() }
                    }
                LauncherSettings(
                    slideshowIntervalSeconds = prefs[KEY_SLIDESHOW_INTERVAL] ?: 30,
                    shufflePhotos = prefs[KEY_SHUFFLE_PHOTOS] ?: true,
                    scrimOpacity = prefs[KEY_SCRIM_OPACITY] ?: 0.35f,
                    use24HourClock = prefs[KEY_USE_24H_CLOCK] ?: false,
                    showSideloadedApps = prefs[KEY_SHOW_SIDELOADED] ?: false,
                    showAppLabels = prefs[KEY_SHOW_APP_LABELS] ?: true,
                    pinnedPackages = pinnedList,
                    selectedCalendarIds = prefs[KEY_SELECTED_CALENDARS] ?: emptySet(),
                    hasCustomizedCalendars = prefs[KEY_CUSTOMIZED_CALENDARS] ?: false,
                )
            }

        suspend fun setSlideshowInterval(seconds: Int) {
            dataStore.edit { it[KEY_SLIDESHOW_INTERVAL] = seconds.coerceIn(5, 3600) }
        }

        suspend fun setShufflePhotos(shuffle: Boolean) {
            dataStore.edit { it[KEY_SHUFFLE_PHOTOS] = shuffle }
        }

        suspend fun setScrimOpacity(opacity: Float) {
            dataStore.edit { it[KEY_SCRIM_OPACITY] = opacity.coerceIn(0f, 0.85f) }
        }

        suspend fun setUse24HourClock(use24Hour: Boolean) {
            dataStore.edit { it[KEY_USE_24H_CLOCK] = use24Hour }
        }

        suspend fun setShowSideloadedApps(show: Boolean) {
            dataStore.edit { it[KEY_SHOW_SIDELOADED] = show }
        }

        suspend fun setShowAppLabels(show: Boolean) {
            dataStore.edit { it[KEY_SHOW_APP_LABELS] = show }
        }

        suspend fun togglePinnedPackage(packageName: String) {
            dataStore.edit { prefs ->
                val current =
                    prefs[KEY_PINNED_PACKAGES]
                        .orEmpty()
                        .split(",")
                        .filter { it.isNotBlank() }
                        .toMutableList()
                if (current.contains(packageName)) {
                    current.remove(packageName)
                } else {
                    current.add(packageName)
                }
                prefs[KEY_PINNED_PACKAGES] = current.joinToString(",")
            }
        }

        suspend fun setSelectedCalendarIds(ids: Set<String>) {
            dataStore.edit {
                it[KEY_SELECTED_CALENDARS] = ids
                it[KEY_CUSTOMIZED_CALENDARS] = true
            }
        }

        private companion object {
            val KEY_SLIDESHOW_INTERVAL = intPreferencesKey("slideshow_interval_seconds")
            val KEY_SHUFFLE_PHOTOS = booleanPreferencesKey("shuffle_photos")
            val KEY_SCRIM_OPACITY = floatPreferencesKey("scrim_opacity")
            val KEY_USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
            val KEY_SHOW_SIDELOADED = booleanPreferencesKey("show_sideloaded_apps")
            val KEY_SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
            val KEY_PINNED_PACKAGES = stringPreferencesKey("pinned_packages")
            val KEY_SELECTED_CALENDARS = stringSetPreferencesKey("selected_calendar_ids")
            val KEY_CUSTOMIZED_CALENDARS = booleanPreferencesKey("customized_calendars")
        }
    }
