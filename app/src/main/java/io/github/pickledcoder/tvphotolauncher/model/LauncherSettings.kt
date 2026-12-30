package io.github.pickledcoder.tvphotolauncher.model

/** User-configurable launcher preferences persisted in DataStore. */
data class LauncherSettings(
    val slideshowIntervalSeconds: Int = 30,
    val shufflePhotos: Boolean = true,
    val scrimOpacity: Float = 0.35f,
    val use24HourClock: Boolean = false,
    val showSideloadedApps: Boolean = false,
    val showAppLabels: Boolean = true,
    val pinnedPackages: List<String> = emptyList(),
    val selectedCalendarIds: Set<String> = emptySet(),
    val hasCustomizedCalendars: Boolean = false,
)
