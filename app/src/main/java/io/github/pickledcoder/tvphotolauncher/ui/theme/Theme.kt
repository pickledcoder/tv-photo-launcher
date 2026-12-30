package io.github.pickledcoder.tvphotolauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val TvDarkColorScheme = darkColorScheme()

/** Root Compose for TV theme for the launcher. */
@Composable
fun TvPhotoLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvDarkColorScheme,
        content = content,
    )
}
