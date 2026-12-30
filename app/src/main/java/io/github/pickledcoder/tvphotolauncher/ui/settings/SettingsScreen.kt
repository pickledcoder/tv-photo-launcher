package io.github.pickledcoder.tvphotolauncher.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import io.github.pickledcoder.tvphotolauncher.model.PhotoItem
import io.github.pickledcoder.tvphotolauncher.ui.home.DeviceCodeUiState
import io.github.pickledcoder.tvphotolauncher.ui.home.HomeUiState
import io.github.pickledcoder.tvphotolauncher.ui.home.PickerUiState

/** TV-friendly Settings screen with high-contrast focus indicators on every row. */
@Composable
fun SettingsScreen(
    state: HomeUiState,
    onSetInterval: (Int) -> Unit,
    onToggleShuffle: (Boolean) -> Unit,
    onSetScrimOpacity: (Float) -> Unit,
    onToggle24HourClock: (Boolean) -> Unit,
    onToggleSideloadedApps: (Boolean) -> Unit,
    onToggleAppLabels: (Boolean) -> Unit,
    onDeletePhotos: (List<PhotoItem>) -> Unit,
    onStartGoogleSignIn: () -> Unit,
    onCancelGoogleSignIn: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onToggleCalendar: (String) -> Unit,
    onSyncCalendarNow: () -> Unit,
    onStartPhotosPicker: () -> Unit,
    onCancelPhotosPicker: () -> Unit,
    onClearPickerPhotos: () -> Unit,
    onBack: () -> Unit,
) {
    val intervalOptions = listOf(15, 30, 60, 300)
    val scrimOptions = listOf(0.15f, 0.35f, 0.55f)
    var showManagePhotos by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF020617))
                .padding(horizontal = 48.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Launcher Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            SettingsActionButton(
                label = "Back to Home",
                selected = false,
                onClick = onBack,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsCard(title = "Photo Slideshow (${state.photos.size} photos loaded)") {
                    Text(
                        text = "Slide Interval",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFCBD5E1),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        intervalOptions.forEach { seconds ->
                            val label = if (seconds < 60) "${seconds}s" else "${seconds / 60}m"
                            SettingsActionButton(
                                label = label,
                                selected = state.settings.slideshowIntervalSeconds == seconds,
                                onClick = { onSetInterval(seconds) },
                            )
                        }
                    }

                    SettingsToggleRow(
                        label = "Shuffle Photos",
                        checked = state.settings.shufflePhotos,
                        onCheckedChange = onToggleShuffle,
                    )

                    Text(
                        text = "Background Dimming (Scrim)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFCBD5E1),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        scrimOptions.forEach { opacity ->
                            val label = "${(opacity * 100).toInt()}%"
                            SettingsActionButton(
                                label = label,
                                selected = kotlin.math.abs(state.settings.scrimOpacity - opacity) < 0.05f,
                                onClick = { onSetScrimOpacity(opacity) },
                            )
                        }
                    }

                    SettingsActionButton(
                        label = "Manage Photos (${state.photos.size})",
                        selected = false,
                        onClick = { showManagePhotos = true },
                    )

                    GooglePhotosPickerSection(
                        isSignedIn = state.accountState.isSignedIn,
                        pickerState = state.pickerState,
                        onStartPicker = onStartPhotosPicker,
                        onCancelPicker = onCancelPhotosPicker,
                        onClearPickerPhotos = onClearPickerPhotos,
                    )
                }
            }

            if (state.accountState.isConfigured) {
                item {
                    SettingsCard(title = "Google Account & Family Calendars") {
                        GoogleAccountSection(
                            state = state,
                            onStartSignIn = onStartGoogleSignIn,
                            onCancelSignIn = onCancelGoogleSignIn,
                            onSignOut = onSignOutGoogle,
                            onSyncNow = onSyncCalendarNow,
                        )
                    }
                }
            }

            if (state.accountState.isConfigured && state.accountState.isSignedIn && state.calendars.isNotEmpty()) {
                items(state.calendars, key = { it.id }) { calendar ->
                    Surface(
                        onClick = { onToggleCalendar(calendar.id) },
                        colors =
                            ClickableSurfaceDefaults.colors(
                                containerColor = Color(0xFF1E293B),
                                focusedContainerColor = Color(0xFF1E3A8A),
                            ),
                        border =
                            ClickableSurfaceDefaults.border(
                                focusedBorder =
                                    Border(
                                        border = BorderStroke(2.dp, Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                            ),
                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val dotColor =
                                    runCatching {
                                        Color(android.graphics.Color.parseColor(calendar.colorHex))
                                    }.getOrDefault(Color(0xFF60A5FA))
                                Box(
                                    modifier =
                                        Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                )
                                Text(
                                    text = calendar.summary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White,
                                )
                            }
                            Switch(
                                checked = calendar.isSelected,
                                onCheckedChange = null,
                            )
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "Display & Apps") {
                    SettingsToggleRow(
                        label = "Use 24-Hour Clock",
                        checked = state.settings.use24HourClock,
                        onCheckedChange = onToggle24HourClock,
                    )
                    SettingsToggleRow(
                        label = "Show App Labels on Favorites",
                        checked = state.settings.showAppLabels,
                        onCheckedChange = onToggleAppLabels,
                    )
                    SettingsToggleRow(
                        label = "Show Sideloaded (Non-TV) Apps",
                        checked = state.settings.showSideloadedApps,
                        onCheckedChange = onToggleSideloadedApps,
                    )
                }
            }
        }
    }

    if (showManagePhotos) {
        ManagePhotosDialog(
            photos = state.photos,
            onDeleteSelected = { toDelete ->
                onDeletePhotos(toDelete)
            },
            onDismiss = { showManagePhotos = false },
        )
    }
}

@Composable
private fun SettingsActionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val border =
        ButtonDefaults.border(
            focusedBorder =
                Border(
                    border = BorderStroke(2.dp, Color.White),
                    shape = RoundedCornerShape(24.dp),
                ),
        )
    if (selected) {
        Button(
            onClick = onClick,
            border = border,
            colors =
                ButtonDefaults.colors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White,
                    focusedContainerColor = Color(0xFF3B82F6),
                    focusedContentColor = Color.White,
                ),
        ) {
            Text(label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            border = border,
            colors =
                ButtonDefaults.colors(
                    containerColor = Color(0xFF1E293B),
                    contentColor = Color(0xFFE2E8F0),
                    focusedContainerColor = Color(0xFF3B82F6),
                    focusedContentColor = Color.White,
                ),
        ) {
            Text(label)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        colors = SurfaceDefaults.colors(containerColor = Color(0xFF0F172A)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF93C5FD),
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color(0xFF1E293B),
                focusedContainerColor = Color(0xFF1E3A8A),
            ),
        border =
            ClickableSurfaceDefaults.border(
                focusedBorder =
                    Border(
                        border = BorderStroke(2.dp, Color.White),
                        shape = RoundedCornerShape(12.dp),
                    ),
            ),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
            )
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun GoogleAccountSection(
    state: HomeUiState,
    onStartSignIn: () -> Unit,
    onCancelSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val account = state.accountState
    if (!account.isConfigured) {
        Text(
            text = "OAuth Client ID not configured. Set GOOGLE_CLIENT_ID in local.properties to enable Google Sign-In.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFFDE68A),
        )
        return
    }

    if (account.isSignedIn) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Signed in as ${account.email ?: "Google Account"}",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsActionButton(
                    label = if (state.isSyncingCalendar) "Syncing..." else "Refresh Now",
                    selected = true,
                    onClick = onSyncNow,
                )
                SettingsActionButton(
                    label = "Sign Out",
                    selected = false,
                    onClick = onSignOut,
                )
            }
        }
        return
    }

    when (val deviceState = state.deviceCodeState) {
        DeviceCodeUiState.Idle -> {
            SettingsActionButton(
                label = "Sign in with Google (QR / Code)",
                selected = true,
                onClick = onStartSignIn,
            )
        }

        DeviceCodeUiState.Loading -> {
            Text(
                text = "Requesting sign-in code from Google...",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1),
            )
        }

        is DeviceCodeUiState.ShowingCode -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                QrCodeImage(content = deviceState.response.verificationUrl)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Scan the QR code or visit ${deviceState.response.verificationUrl}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "2. Enter code: ${deviceState.response.userCode}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFF93C5FD),
                    )
                    SettingsActionButton(
                        label = "Cancel",
                        selected = false,
                        onClick = onCancelSignIn,
                    )
                }
            }
        }

        is DeviceCodeUiState.Error -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = deviceState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFCA5A5),
                )
                SettingsActionButton(
                    label = "Try Again",
                    selected = true,
                    onClick = onStartSignIn,
                )
            }
        }
    }
}

@Composable
private fun GooglePhotosPickerSection(
    isSignedIn: Boolean,
    pickerState: PickerUiState,
    onStartPicker: () -> Unit,
    onCancelPicker: () -> Unit,
    onClearPickerPhotos: () -> Unit,
) {
    if (!isSignedIn) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsActionButton(
                label = "Import from Google Photos",
                selected = true,
                onClick = onStartPicker,
            )
            SettingsActionButton(
                label = "Clear Imported Photos",
                selected = false,
                onClick = onClearPickerPhotos,
            )
        }

        when (pickerState) {
            PickerUiState.Idle -> Unit
            PickerUiState.CreatingSession -> {
                Text(
                    text = "Creating Google Photos Picker session...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                )
            }

            is PickerUiState.WaitingForSelection -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    QrCodeImage(content = pickerState.session.pickerUri)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Scan this QR code on your phone to choose photos from Google Photos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                        SettingsActionButton(
                            label = "Cancel",
                            selected = false,
                            onClick = onCancelPicker,
                        )
                    }
                }
            }

            is PickerUiState.Completed -> {
                Text(
                    text = "Imported ${pickerState.importedCount} photo(s) into local slideshow cache.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF86EFAC),
                )
            }

            is PickerUiState.Error -> {
                Text(
                    text = pickerState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFCA5A5),
                )
            }
        }
    }
}

@Composable
private fun ManagePhotosDialog(
    photos: List<PhotoItem>,
    onDeleteSelected: (List<PhotoItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedIds by remember(photos) { mutableStateOf(emptySet<String>()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            colors = SurfaceDefaults.colors(containerColor = Color(0xFF0F172A)),
            shape = RoundedCornerShape(20.dp),
            modifier =
                Modifier
                    .fillMaxWidth(0.88f)
                    .height(540.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Manage Photos (${photos.size})",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        Text(
                            text = "Select images with OK, then choose Delete Selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (selectedIds.isNotEmpty()) {
                            SettingsActionButton(
                                label = "Delete Selected (${selectedIds.size})",
                                selected = true,
                                onClick = {
                                    val toDelete = photos.filter { selectedIds.contains(it.id) }
                                    onDeleteSelected(toDelete)
                                    selectedIds = emptySet()
                                },
                            )
                        }
                        SettingsActionButton(
                            label = "Close",
                            selected = false,
                            onClick = onDismiss,
                        )
                    }
                }

                if (photos.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No photos available.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFFCBD5E1),
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(photos, key = { it.id }) { photo ->
                            val isSelected = selectedIds.contains(photo.id)
                            Card(
                                onClick = {
                                    selectedIds =
                                        if (isSelected) {
                                            selectedIds - photo.id
                                        } else {
                                            selectedIds + photo.id
                                        }
                                },
                                border =
                                    CardDefaults.border(
                                        border =
                                            if (isSelected) {
                                                Border(
                                                    border = BorderStroke(3.dp, Color(0xFFEF4444)),
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                            } else {
                                                Border.None
                                            },
                                        focusedBorder =
                                            Border(
                                                border = BorderStroke(2.dp, Color.White),
                                                shape = RoundedCornerShape(12.dp),
                                            ),
                                    ),
                                scale = CardDefaults.scale(focusedScale = 1.05f),
                                modifier =
                                    Modifier
                                        .width(180.dp)
                                        .height(130.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = photo.uri,
                                        contentDescription = photo.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = Color(0xFFEF4444),
                                            modifier =
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .size(24.dp),
                                        )
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .background(Color(0xCC0F172A))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = photo.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
