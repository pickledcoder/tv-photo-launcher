package io.github.pickledcoder.tvphotolauncher.ui.home

import android.graphics.drawable.Drawable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import io.github.pickledcoder.tvphotolauncher.model.AppInfo
import io.github.pickledcoder.tvphotolauncher.model.CalendarEvent
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Main ad-free TV home screen with photo slideshow, family calendar, and favorite apps. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    loadAppVisual: (String) -> Drawable?,
    onLaunchApp: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onSyncCalendar: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var selectedAppForMenu by remember { mutableStateOf<AppInfo?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        SlideshowBackground(
            photoUri = state.currentPhoto?.uri,
            scrimOpacity = state.settings.scrimOpacity,
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 27.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ClockAndDateHeader(
                    use24Hour = state.settings.use24HourClock,
                    photoCount = state.photos.size,
                )

                if (state.accountState.isConfigured) {
                    FamilyCalendarAgendaCard(
                        isSignedIn = state.accountState.isSignedIn,
                        isSyncing = state.isSyncingCalendar,
                        error = state.calendarError,
                        events = state.events,
                        use24Hour = state.settings.use24HourClock,
                        onRefresh = onSyncCalendar,
                        onOpenSettings = onOpenSettings,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onOpenAllApps) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("All Apps")
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                            )
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(state.favoriteApps, key = { it.packageName }) { app ->
                        AppTileCard(
                            app = app,
                            visual = remember(app.packageName) { loadAppVisual(app.packageName) },
                            showLabel = state.settings.showAppLabels,
                            onClick = { onLaunchApp(app.packageName) },
                            onLongClick = { selectedAppForMenu = app },
                        )
                    }
                }
            }
        }
    }

    selectedAppForMenu?.let { app ->
        AppActionsDialog(
            app = app,
            onDismiss = { selectedAppForMenu = null },
            onOpen = {
                selectedAppForMenu = null
                onLaunchApp(app.packageName)
            },
            onTogglePin = {
                onTogglePin(app.packageName)
                selectedAppForMenu = null
            },
            onAppInfo = {
                selectedAppForMenu = null
                onOpenAppInfo(app.packageName)
            },
        )
    }
}

@Composable
private fun SlideshowBackground(
    photoUri: android.net.Uri?,
    scrimOpacity: Float,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F172A), Color(0xFF020617)),
                    ),
                ),
    ) {
        Crossfade(
            targetState = photoUri,
            animationSpec = tween(durationMillis = 1200),
            label = "slideshow_crossfade",
        ) { uri ->
            if (uri != null) {
                AsyncImage(
                    model = uri,
                    contentDescription = "Slideshow photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Black.copy(alpha = (scrimOpacity * 0.85f).coerceIn(0f, 0.8f)),
                                    Color.Black.copy(alpha = (scrimOpacity * 0.35f).coerceIn(0f, 0.5f)),
                                    Color.Black.copy(alpha = (scrimOpacity * 1.25f).coerceIn(0.15f, 0.9f)),
                                ),
                        ),
                    ),
        )
    }
}

@Composable
private fun ClockAndDateHeader(
    use24Hour: Boolean,
    photoCount: Int,
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(15_000L)
        }
    }

    val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
    val timeText = now.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
    val dateText = now.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Light,
            color = Color.White,
        )
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
        if (photoCount == 0) {
            Text(
                text = "Add photos to /sdcard/Pictures or import via Settings",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun FamilyCalendarAgendaCard(
    isSignedIn: Boolean,
    isSyncing: Boolean,
    error: String?,
    events: List<CalendarEvent>,
    use24Hour: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        colors =
            SurfaceDefaults.colors(
                containerColor = Color(0xCC0F172A),
            ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.width(360.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Family Calendar",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
                if (isSignedIn) {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Calendar",
                            tint = Color.White.copy(alpha = if (isSyncing) 0.4f else 0.9f),
                        )
                    }
                }
            }

            if (!isSignedIn) {
                Text(
                    text = "Sign in with Google in Settings to display synced family calendars.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                )
                OutlinedButton(onClick = onOpenSettings) {
                    Text("Connect Google Account")
                }
            } else if (error != null && events.isEmpty()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFCA5A5),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (events.isEmpty()) {
                Text(
                    text = if (isSyncing) "Syncing upcoming events..." else "No upcoming events in the next 7 days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                )
            } else {
                events.take(5).forEach { event ->
                    CalendarEventRow(event = event, use24Hour = use24Hour)
                }
            }
        }
    }
}

@Composable
private fun CalendarEventRow(
    event: CalendarEvent,
    use24Hour: Boolean,
) {
    val accent =
        remember(event.colorHex) {
            runCatching { Color(android.graphics.Color.parseColor(event.colorHex)) }
                .getOrDefault(Color(0xFF60A5FA))
        }
    val zone = ZoneId.systemDefault()
    val startTime = Instant.ofEpochMilli(event.startEpochMillis).atZone(zone)
    val timeLabel =
        if (event.isAllDay) {
            startTime.format(DateTimeFormatter.ofPattern("EEE MMM d", Locale.getDefault())) + " · All day"
        } else {
            val pattern = if (use24Hour) "EEE HH:mm" else "EEE h:mm a"
            startTime.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$timeLabel · ${event.calendarName}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Focusable TV card representing a launchable app. */
@Composable
fun AppTileCard(
    app: AppInfo,
    visual: Drawable?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showFavoriteBadge: Boolean = false,
    showLabel: Boolean = true,
) {
    val bitmap =
        remember(visual) {
            visual?.toBitmap(width = 320, height = 180)?.asImageBitmap()
        }

    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        border =
            CardDefaults.border(
                focusedBorder =
                    Border(
                        border = BorderStroke(2.dp, Color.White),
                        shape = RoundedCornerShape(12.dp),
                    ),
            ),
        scale = CardDefaults.scale(focusedScale = 1.07f),
        modifier =
            Modifier
                .width(168.dp)
                .height(112.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color(0xDD1E293B)),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier =
                        if (showLabel) {
                            Modifier
                                .fillMaxWidth()
                                .height(78.dp)
                                .align(Alignment.TopCenter)
                        } else {
                            Modifier.fillMaxSize()
                        },
                )
            }
            if (showFavoriteBadge && app.isPinned) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC0F172A))
                            .padding(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (showLabel) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color(0xEE0F172A))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Quick actions dialog opened via long-press on an app card. */
@Composable
fun AppActionsDialog(
    app: AppInfo,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onAppInfo: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            colors = SurfaceDefaults.colors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(340.dp)
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                    Text("Open App")
                }
                Button(onClick = onTogglePin, modifier = Modifier.fillMaxWidth()) {
                    Text(if (app.isPinned) "Unpin from Favorites" else "Pin to Favorites")
                }
                OutlinedButton(onClick = onAppInfo, modifier = Modifier.fillMaxWidth()) {
                    Text("App Info")
                }
            }
        }
    }
}
