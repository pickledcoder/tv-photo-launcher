package io.github.pickledcoder.tvphotolauncher.ui.apps

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import io.github.pickledcoder.tvphotolauncher.model.AppInfo
import io.github.pickledcoder.tvphotolauncher.ui.home.AppActionsDialog
import io.github.pickledcoder.tvphotolauncher.ui.home.AppTileCard

/** Full-screen TV app drawer showing all installed TV (and optional sideloaded) apps. */
@Composable
fun AllAppsScreen(
    apps: List<AppInfo>,
    loadAppVisual: (String) -> Drawable?,
    onLaunchApp: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onBack: () -> Unit,
) {
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    var editFavoritesMode by remember { mutableStateOf(false) }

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "All Apps (${apps.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    text =
                        if (editFavoritesMode) {
                            "Edit Favorites ON: press OK on any app to add/remove from Favorites"
                        } else {
                            "Press OK to open · Hold OK or use Edit Favorites to star apps"
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (editFavoritesMode) Color(0xFFFACC15) else Color(0xFF94A3B8),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editFavoritesMode) {
                    Button(onClick = { editFavoritesMode = false }) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Done Editing")
                    }
                } else {
                    OutlinedButton(onClick = { editFavoritesMode = true }) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Favorites")
                    }
                }
                OutlinedButton(onClick = onBack) {
                    Text("Back to Home")
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(apps, key = { it.packageName }) { app ->
                AppTileCard(
                    app = app,
                    visual = remember(app.packageName) { loadAppVisual(app.packageName) },
                    showFavoriteBadge = true,
                    onClick = {
                        if (editFavoritesMode) {
                            onTogglePin(app.packageName)
                        } else {
                            onLaunchApp(app.packageName)
                        }
                    },
                    onLongClick = { selectedApp = app },
                )
            }
        }
    }

    selectedApp?.let { app ->
        AppActionsDialog(
            app = app,
            onDismiss = { selectedApp = null },
            onOpen = {
                selectedApp = null
                onLaunchApp(app.packageName)
            },
            onTogglePin = {
                onTogglePin(app.packageName)
                selectedApp = null
            },
            onAppInfo = {
                selectedApp = null
                onOpenAppInfo(app.packageName)
            },
        )
    }
}
