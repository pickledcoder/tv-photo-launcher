package io.github.pickledcoder.tvphotolauncher.data

import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.pickledcoder.tvphotolauncher.model.PhotoItem
import io.github.pickledcoder.tvphotolauncher.model.PhotoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Result of a photo deletion request. */
sealed interface DeletePhotosResult {
    data class Completed(
        val deletedCount: Int,
    ) : DeletePhotosResult

    data class NeedsSystemConfirmation(
        val intentSender: IntentSender,
    ) : DeletePhotosResult
}

/** Loads slideshow photos from local MediaStore, Pictures directory, and cached Picker imports. */
@Singleton
class PhotoRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        val pickerCacheDir: File
            get() = File(context.filesDir, "picker_photos").apply { mkdirs() }

        /** Loads all available slideshow photos from local storage and cached Picker imports. */
        suspend fun loadPhotos(): List<PhotoItem> =
            withContext(Dispatchers.IO) {
                val items = mutableListOf<PhotoItem>()
                items += loadPickerCachedPhotos()
                val mediaStorePhotos = loadMediaStorePhotos()
                items += mediaStorePhotos
                val existingNames = mediaStorePhotos.map { it.displayName }.toSet()
                items += loadPicturesDirectoryFallback(existingNames)
                items
            }

        private fun loadPickerCachedPhotos(): List<PhotoItem> {
            val files =
                pickerCacheDir
                    .listFiles()
                    ?.filter { it.isFile && it.length() > 0L }
                    ?.sortedByDescending { it.lastModified() }
                    ?: return emptyList()
            return files.map { file ->
                PhotoItem(
                    id = "picker_${file.name}",
                    uri = Uri.fromFile(file),
                    displayName = file.nameWithoutExtension,
                    source = PhotoSource.GOOGLE_PHOTOS_PICKER,
                )
            }
        }

        private fun loadPicturesDirectoryFallback(alreadyIndexedNames: Set<String>): List<PhotoItem> {
            @Suppress("DEPRECATION")
            val picturesDir =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    ?: return emptyList()
            if (!picturesDir.exists() || !picturesDir.isDirectory) return emptyList()

            return picturesDir
                .walkTopDown()
                .maxDepth(2)
                .filter { file ->
                    file.isFile &&
                        file.length() > 0L &&
                        !file.name.startsWith(".") &&
                        file.extension.lowercase() in SUPPORTED_EXTENSIONS &&
                        !alreadyIndexedNames.contains(file.name)
                }.map { file ->
                    PhotoItem(
                        id = "file_${file.absolutePath}",
                        uri = Uri.fromFile(file),
                        displayName = file.name,
                        source = PhotoSource.LOCAL,
                    )
                }.toList()
        }

        private fun loadMediaStorePhotos(): List<PhotoItem> {
            val result = mutableListOf<PhotoItem>()
            val projection =
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DISPLAY_NAME,
                )
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
            runCatching {
                context.contentResolver
                    .query(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        null,
                        null,
                        sortOrder,
                    )?.use { cursor ->
                        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idCol)
                            val name = cursor.getString(nameCol) ?: "Photo $id"
                            val contentUri =
                                ContentUris.withAppendedId(
                                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                    id,
                                )
                            result +=
                                PhotoItem(
                                    id = "local_$id",
                                    uri = contentUri,
                                    displayName = name,
                                    source = PhotoSource.LOCAL,
                                )
                        }
                    }
            }
            return result
        }

        /**
         * Deletes app-owned photos directly and, for shared MediaStore photos on Android 11+,
         * returns a system confirmation [IntentSender] via [MediaStore.createDeleteRequest].
         */
        suspend fun deletePhotos(photos: List<PhotoItem>): DeletePhotosResult =
            withContext(Dispatchers.IO) {
                var deleted = 0
                val mediaStoreUris = mutableListOf<Uri>()

                for (photo in photos) {
                    if (photo.source == PhotoSource.GOOGLE_PHOTOS_PICKER && photo.uri.scheme == "file") {
                        val path = photo.uri.path
                        if (path != null && File(path).delete()) {
                            deleted++
                        }
                        continue
                    }

                    if (photo.uri.scheme == "file") {
                        val path = photo.uri.path ?: continue
                        val file = File(path)
                        if (file.delete()) {
                            deleted++
                        } else {
                            val scannedUri = scanFileForMediaUri(file.absolutePath)
                            if (scannedUri != null) {
                                mediaStoreUris += scannedUri
                            }
                        }
                    } else {
                        mediaStoreUris += photo.uri
                    }
                }

                if (mediaStoreUris.isNotEmpty()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pendingIntent =
                            MediaStore.createDeleteRequest(
                                context.contentResolver,
                                mediaStoreUris,
                            )
                        return@withContext DeletePhotosResult.NeedsSystemConfirmation(
                            pendingIntent.intentSender,
                        )
                    } else {
                        for (uri in mediaStoreUris) {
                            val count =
                                runCatching {
                                    context.contentResolver.delete(uri, null, null)
                                }.getOrDefault(0)
                            deleted += count
                        }
                    }
                }

                DeletePhotosResult.Completed(deleted)
            }

        private suspend fun scanFileForMediaUri(absolutePath: String): Uri? =
            suspendCancellableCoroutine { cont ->
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(absolutePath),
                    null,
                ) { _, uri ->
                    if (cont.isActive) {
                        cont.resume(uri)
                    }
                }
            }

        /** Clears all locally cached photos imported via the Google Photos Picker API. */
        suspend fun clearPickerCache() {
            withContext(Dispatchers.IO) {
                pickerCacheDir.listFiles()?.forEach { it.delete() }
            }
        }

        private companion object {
            val SUPPORTED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
        }
    }
