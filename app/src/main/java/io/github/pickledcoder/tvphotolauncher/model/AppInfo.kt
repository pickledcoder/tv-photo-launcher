package io.github.pickledcoder.tvphotolauncher.model

/** Represents an installed Android TV or sideloaded application. */
data class AppInfo(
    val packageName: String,
    val label: String,
    val isLeanback: Boolean,
    val isPinned: Boolean = false,
)
