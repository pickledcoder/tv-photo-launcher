package io.github.pickledcoder.tvphotolauncher.ui.home

import android.content.IntentSender
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.pickledcoder.tvphotolauncher.data.AppRepository
import io.github.pickledcoder.tvphotolauncher.data.DeletePhotosResult
import io.github.pickledcoder.tvphotolauncher.data.PhotoRepository
import io.github.pickledcoder.tvphotolauncher.data.SettingsRepository
import io.github.pickledcoder.tvphotolauncher.data.auth.DeviceCodeResponse
import io.github.pickledcoder.tvphotolauncher.data.auth.GoogleAuthRepository
import io.github.pickledcoder.tvphotolauncher.data.calendar.CalendarRepository
import io.github.pickledcoder.tvphotolauncher.data.photos.GooglePhotosPickerApi
import io.github.pickledcoder.tvphotolauncher.data.photos.PickerSession
import io.github.pickledcoder.tvphotolauncher.model.AppInfo
import io.github.pickledcoder.tvphotolauncher.model.CalendarEvent
import io.github.pickledcoder.tvphotolauncher.model.FamilyCalendar
import io.github.pickledcoder.tvphotolauncher.model.GoogleAccountState
import io.github.pickledcoder.tvphotolauncher.model.LauncherSettings
import io.github.pickledcoder.tvphotolauncher.model.PhotoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI state for the Google OAuth 2.0 Device Flow sign-in dialog. */
sealed interface DeviceCodeUiState {
    data object Idle : DeviceCodeUiState

    data object Loading : DeviceCodeUiState

    data class ShowingCode(
        val response: DeviceCodeResponse,
    ) : DeviceCodeUiState

    data class Error(
        val message: String,
    ) : DeviceCodeUiState
}

/** UI state for the Google Photos Picker QR import flow. */
sealed interface PickerUiState {
    data object Idle : PickerUiState

    data object CreatingSession : PickerUiState

    data class WaitingForSelection(
        val session: PickerSession,
    ) : PickerUiState

    data class Completed(
        val importedCount: Int,
    ) : PickerUiState

    data class Error(
        val message: String,
    ) : PickerUiState
}

/** Combined state rendered by the launcher home, all-apps, and settings screens. */
data class HomeUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val installedApps: List<AppInfo> = emptyList(),
    val favoriteApps: List<AppInfo> = emptyList(),
    val photos: List<PhotoItem> = emptyList(),
    val currentPhotoIndex: Int = 0,
    val events: List<CalendarEvent> = emptyList(),
    val calendars: List<FamilyCalendar> = emptyList(),
    val accountState: GoogleAccountState = GoogleAccountState(),
    val isSyncingCalendar: Boolean = false,
    val calendarError: String? = null,
    val deviceCodeState: DeviceCodeUiState = DeviceCodeUiState.Idle,
    val pickerState: PickerUiState = PickerUiState.Idle,
) {
    val currentPhoto: PhotoItem?
        get() = photos.getOrNull(currentPhotoIndex)
}

/** ViewModel coordinating apps, photo slideshow, Google auth, calendar sync, and settings. */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val settingsRepository: SettingsRepository,
        private val appRepository: AppRepository,
        private val photoRepository: PhotoRepository,
        private val authRepository: GoogleAuthRepository,
        private val calendarRepository: CalendarRepository,
        private val photosPickerApi: GooglePhotosPickerApi,
    ) : ViewModel() {
        private val appsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
        private val photosFlow = MutableStateFlow<List<PhotoItem>>(emptyList())
        private val photoIndexFlow = MutableStateFlow(0)
        private val deviceCodeFlow = MutableStateFlow<DeviceCodeUiState>(DeviceCodeUiState.Idle)
        private val pickerFlow = MutableStateFlow<PickerUiState>(PickerUiState.Idle)
        private val _pendingDeleteSender = MutableStateFlow<IntentSender?>(null)
        val pendingDeleteSender: StateFlow<IntentSender?> = _pendingDeleteSender

        private var slideshowJob: Job? = null
        private var signInJob: Job? = null
        private var pickerJob: Job? = null

        val uiState: StateFlow<HomeUiState> =
            combine(
                settingsRepository.settings,
                appsFlow,
                photosFlow,
                photoIndexFlow,
                calendarRepository.events,
                calendarRepository.calendars,
                authRepository.accountState,
                calendarRepository.isSyncing,
                calendarRepository.lastError,
                deviceCodeFlow,
                pickerFlow,
            ) { values ->
                val settings = values[0] as LauncherSettings

                @Suppress("UNCHECKED_CAST")
                val apps = values[1] as List<AppInfo>

                @Suppress("UNCHECKED_CAST")
                val photos = values[2] as List<PhotoItem>
                val photoIndex = values[3] as Int

                @Suppress("UNCHECKED_CAST")
                val events = values[4] as List<CalendarEvent>

                @Suppress("UNCHECKED_CAST")
                val calendars = values[5] as List<FamilyCalendar>
                val account = values[6] as GoogleAccountState
                val syncing = values[7] as Boolean
                val calError = values[8] as String?
                val deviceCode = values[9] as DeviceCodeUiState
                val picker = values[10] as PickerUiState

                val pinned = apps.filter { it.isPinned }
                val favorites = if (pinned.isNotEmpty()) pinned else apps.take(8)

                HomeUiState(
                    settings = settings,
                    installedApps = apps,
                    favoriteApps = favorites,
                    photos = photos,
                    currentPhotoIndex = photoIndex,
                    events = events,
                    calendars = calendars,
                    accountState = account,
                    isSyncingCalendar = syncing,
                    calendarError = calError,
                    deviceCodeState = deviceCode,
                    pickerState = picker,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = HomeUiState(),
            )

        init {
            observeSettingsForAppsAndSlideshow()
            refreshPhotos()
            if (authRepository.accountState.value.isSignedIn) {
                syncCalendarNow()
            }
        }

        private fun observeSettingsForAppsAndSlideshow() {
            viewModelScope.launch {
                settingsRepository.settings.collect { settings ->
                    appsFlow.value =
                        appRepository.loadInstalledApps(
                            pinnedPackages = settings.pinnedPackages,
                            includeSideloaded = settings.showSideloadedApps,
                        )
                    restartSlideshowTimer(settings.slideshowIntervalSeconds, settings.shufflePhotos)
                }
            }
        }

        private fun restartSlideshowTimer(
            intervalSeconds: Int,
            shuffle: Boolean,
        ) {
            slideshowJob?.cancel()
            slideshowJob =
                viewModelScope.launch {
                    while (isActive) {
                        delay(intervalSeconds * 1000L)
                        val latestPhotos = photoRepository.loadPhotos()
                        if (latestPhotos != photosFlow.value) {
                            photosFlow.value = latestPhotos
                        }
                        val count = latestPhotos.size
                        if (count > 1) {
                            val current = photoIndexFlow.value.coerceIn(0, count - 1)
                            photoIndexFlow.value =
                                if (shuffle) {
                                    (0 until count).filter { it != current }.random()
                                } else {
                                    (current + 1) % count
                                }
                        } else {
                            photoIndexFlow.value = 0
                        }
                    }
                }
        }

        fun refreshPhotos() {
            viewModelScope.launch {
                val loaded = photoRepository.loadPhotos()
                photosFlow.value = loaded
                if (photoIndexFlow.value >= loaded.size) {
                    photoIndexFlow.value = 0
                }
            }
        }

        fun loadAppVisual(packageName: String): Drawable? = appRepository.loadAppVisual(packageName)

        fun launchApp(packageName: String) {
            appRepository.launchApp(packageName)
        }

        fun openAppInfo(packageName: String) {
            appRepository.openAppInfo(packageName)
        }

        fun togglePinnedApp(packageName: String) {
            viewModelScope.launch {
                settingsRepository.togglePinnedPackage(packageName)
            }
        }

        fun setSlideshowInterval(seconds: Int) {
            viewModelScope.launch { settingsRepository.setSlideshowInterval(seconds) }
        }

        fun setShufflePhotos(shuffle: Boolean) {
            viewModelScope.launch { settingsRepository.setShufflePhotos(shuffle) }
        }

        fun setScrimOpacity(opacity: Float) {
            viewModelScope.launch { settingsRepository.setScrimOpacity(opacity) }
        }

        fun setUse24HourClock(use24Hour: Boolean) {
            viewModelScope.launch { settingsRepository.setUse24HourClock(use24Hour) }
        }

        fun setShowSideloadedApps(show: Boolean) {
            viewModelScope.launch { settingsRepository.setShowSideloadedApps(show) }
        }

        fun setShowAppLabels(show: Boolean) {
            viewModelScope.launch { settingsRepository.setShowAppLabels(show) }
        }

        fun deletePhotos(photos: List<PhotoItem>) {
            viewModelScope.launch {
                when (val result = photoRepository.deletePhotos(photos)) {
                    is DeletePhotosResult.Completed -> refreshPhotos()
                    is DeletePhotosResult.NeedsSystemConfirmation -> {
                        _pendingDeleteSender.value = result.intentSender
                    }
                }
            }
        }

        fun onDeleteSenderLaunched() {
            _pendingDeleteSender.value = null
        }

        fun syncCalendarNow() {
            viewModelScope.launch { calendarRepository.syncNow() }
        }

        fun toggleCalendar(calendarId: String) {
            viewModelScope.launch { calendarRepository.toggleCalendarSelection(calendarId) }
        }

        fun startGoogleSignIn() {
            signInJob?.cancel()
            signInJob =
                viewModelScope.launch {
                    deviceCodeFlow.value = DeviceCodeUiState.Loading
                    val codeResult = authRepository.requestDeviceCode()
                    codeResult
                        .onSuccess { response ->
                            deviceCodeFlow.value = DeviceCodeUiState.ShowingCode(response)
                            val tokenResult = authRepository.pollForToken(response)
                            tokenResult
                                .onSuccess {
                                    deviceCodeFlow.value = DeviceCodeUiState.Idle
                                    calendarRepository.syncNow()
                                }.onFailure { err ->
                                    deviceCodeFlow.value =
                                        DeviceCodeUiState.Error(err.message ?: "Sign-in failed")
                                }
                        }.onFailure { err ->
                            deviceCodeFlow.value =
                                DeviceCodeUiState.Error(err.message ?: "Unable to start sign-in")
                        }
                }
        }

        fun cancelGoogleSignIn() {
            signInJob?.cancel()
            deviceCodeFlow.value = DeviceCodeUiState.Idle
        }

        fun signOutGoogle() {
            signInJob?.cancel()
            authRepository.signOut()
            calendarRepository.clearLocalCache()
            deviceCodeFlow.value = DeviceCodeUiState.Idle
        }

        fun startGooglePhotosPicker() {
            pickerJob?.cancel()
            pickerJob =
                viewModelScope.launch {
                    pickerFlow.value = PickerUiState.CreatingSession
                    val token = authRepository.getValidAccessToken()
                    if (token == null) {
                        pickerFlow.value = PickerUiState.Error("Please sign in with Google first.")
                        return@launch
                    }
                    photosPickerApi
                        .createSession(token)
                        .onSuccess { session ->
                            pickerFlow.value = PickerUiState.WaitingForSelection(session)
                            photosPickerApi
                                .awaitSelectionAndDownload(
                                    accessToken = token,
                                    sessionId = session.id,
                                    targetDir = photoRepository.pickerCacheDir,
                                ).onSuccess { count ->
                                    pickerFlow.value = PickerUiState.Completed(count)
                                    refreshPhotos()
                                }.onFailure { err ->
                                    pickerFlow.value =
                                        PickerUiState.Error(err.message ?: "Photo import failed")
                                }
                        }.onFailure { err ->
                            pickerFlow.value =
                                PickerUiState.Error(err.message ?: "Unable to open Photos Picker")
                        }
                }
        }

        fun cancelGooglePhotosPicker() {
            pickerJob?.cancel()
            pickerFlow.value = PickerUiState.Idle
        }

        fun clearPickerPhotos() {
            viewModelScope.launch {
                photoRepository.clearPickerCache()
                refreshPhotos()
            }
        }
    }
