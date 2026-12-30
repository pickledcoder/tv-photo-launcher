package io.github.pickledcoder.tvphotolauncher.model

import android.net.Uri

/** Origin of a slideshow photo. */
enum class PhotoSource {
    LOCAL,
    GOOGLE_PHOTOS_PICKER,
}

/** Represents a photo displayed in the home screen slideshow. */
data class PhotoItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val source: PhotoSource,
)
