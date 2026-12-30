package io.github.pickledcoder.tvphotolauncher

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.pickledcoder.tvphotolauncher.data.calendar.CalendarSyncWorker
import io.github.pickledcoder.tvphotolauncher.ui.apps.AllAppsScreen
import io.github.pickledcoder.tvphotolauncher.ui.home.HomeScreen
import io.github.pickledcoder.tvphotolauncher.ui.home.HomeViewModel
import io.github.pickledcoder.tvphotolauncher.ui.settings.SettingsScreen
import io.github.pickledcoder.tvphotolauncher.ui.theme.TvPhotoLauncherTheme

private enum class LauncherRoute {
    HOME,
    ALL_APPS,
    SETTINGS,
}

/** Main TV launcher activity handling HOME and LEANBACK_LAUNCHER intents. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels()

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.refreshPhotos()
            }
        }

    private val deleteConfirmLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            viewModel.refreshPhotos()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestMediaPermissionIfNeeded()
        CalendarSyncWorker.schedule(applicationContext)

        setContent {
            TvPhotoLauncherTheme {
                val state by viewModel.uiState.collectAsState()
                val pendingDeleteSender by viewModel.pendingDeleteSender.collectAsState()
                var route by remember { mutableStateOf(LauncherRoute.HOME) }

                LaunchedEffect(pendingDeleteSender) {
                    val sender = pendingDeleteSender ?: return@LaunchedEffect
                    viewModel.onDeleteSenderLaunched()
                    deleteConfirmLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }

                BackHandler(enabled = route != LauncherRoute.HOME) {
                    route = LauncherRoute.HOME
                }

                when (route) {
                    LauncherRoute.HOME -> {
                        HomeScreen(
                            state = state,
                            loadAppVisual = viewModel::loadAppVisual,
                            onLaunchApp = viewModel::launchApp,
                            onTogglePin = viewModel::togglePinnedApp,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onSyncCalendar = viewModel::syncCalendarNow,
                            onOpenAllApps = { route = LauncherRoute.ALL_APPS },
                            onOpenSettings = { route = LauncherRoute.SETTINGS },
                        )
                    }

                    LauncherRoute.ALL_APPS -> {
                        AllAppsScreen(
                            apps = state.installedApps,
                            loadAppVisual = viewModel::loadAppVisual,
                            onLaunchApp = viewModel::launchApp,
                            onTogglePin = viewModel::togglePinnedApp,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onBack = { route = LauncherRoute.HOME },
                        )
                    }

                    LauncherRoute.SETTINGS -> {
                        SettingsScreen(
                            state = state,
                            onSetInterval = viewModel::setSlideshowInterval,
                            onToggleShuffle = viewModel::setShufflePhotos,
                            onSetScrimOpacity = viewModel::setScrimOpacity,
                            onToggle24HourClock = viewModel::setUse24HourClock,
                            onToggleSideloadedApps = viewModel::setShowSideloadedApps,
                            onToggleAppLabels = viewModel::setShowAppLabels,
                            onDeletePhotos = viewModel::deletePhotos,
                            onStartGoogleSignIn = viewModel::startGoogleSignIn,
                            onCancelGoogleSignIn = viewModel::cancelGoogleSignIn,
                            onSignOutGoogle = viewModel::signOutGoogle,
                            onToggleCalendar = viewModel::toggleCalendar,
                            onSyncCalendarNow = viewModel::syncCalendarNow,
                            onStartPhotosPicker = viewModel::startGooglePhotosPicker,
                            onCancelPhotosPicker = viewModel::cancelGooglePhotosPicker,
                            onClearPickerPhotos = viewModel::clearPickerPhotos,
                            onBack = { route = LauncherRoute.HOME },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPhotos()
    }

    private fun requestMediaPermissionIfNeeded() {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            mediaPermissionLauncher.launch(permission)
        }
    }
}
