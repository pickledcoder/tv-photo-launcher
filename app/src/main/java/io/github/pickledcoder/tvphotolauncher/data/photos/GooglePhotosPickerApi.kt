package io.github.pickledcoder.tvphotolauncher.data.photos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Session created by the Google Photos Picker API (`pickerUri` is shown as a QR code). */
@Serializable
data class PickerSession(
    @SerialName("id") val id: String,
    @SerialName("pickerUri") val pickerUri: String,
    @SerialName("mediaItemsSet") val mediaItemsSet: Boolean = false,
)

@Serializable
private data class PickerMediaItemsResponse(
    @SerialName("mediaItems") val mediaItems: List<PickedMediaItem> = emptyList(),
)

@Serializable
private data class PickedMediaItem(
    @SerialName("id") val id: String,
    @SerialName("type") val type: String? = null,
    @SerialName("mediaFile") val mediaFile: PickedMediaFile? = null,
)

@Serializable
private data class PickedMediaFile(
    @SerialName("baseUrl") val baseUrl: String? = null,
    @SerialName("filename") val filename: String? = null,
)

/** Integrates with the Google Photos Picker API to import user-selected photos locally. */
@Singleton
class GooglePhotosPickerApi
    constructor(
        private val httpClient: OkHttpClient,
        private val json: Json,
        private val baseUrl: String = DEFAULT_BASE_URL,
    ) {
        @Inject
        constructor(
            httpClient: OkHttpClient,
            json: Json,
        ) : this(httpClient, json, DEFAULT_BASE_URL)

        /** Creates a new Google Photos Picker session whose `pickerUri` can be scanned via QR code. */
        suspend fun createSession(accessToken: String): Result<PickerSession> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val emptyBody = "{}".toRequestBody("application/json".toMediaType())
                    val request =
                        Request
                            .Builder()
                            .url("$baseUrl/v1/sessions")
                            .header("Authorization", "Bearer $accessToken")
                            .post(emptyBody)
                            .build()
                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            error("Picker session creation failed (${response.code}): $raw")
                        }
                        json.decodeFromString<PickerSession>(raw)
                    }
                }
            }

        /** Polls the Picker session until the user finishes selecting photos on their phone. */
        suspend fun awaitSelectionAndDownload(
            accessToken: String,
            sessionId: String,
            targetDir: File,
            timeoutMillis: Long = 180_000L,
        ): Result<Int> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val deadline = System.currentTimeMillis() + timeoutMillis
                    var ready = false
                    while (System.currentTimeMillis() < deadline) {
                        val sessionReq =
                            Request
                                .Builder()
                                .url("$baseUrl/v1/sessions/$sessionId")
                                .header("Authorization", "Bearer $accessToken")
                                .build()
                        val session =
                            httpClient.newCall(sessionReq).execute().use { response ->
                                val raw = response.body?.string().orEmpty()
                                if (!response.isSuccessful) {
                                    error("Picker poll failed (${response.code}): $raw")
                                }
                                json.decodeFromString<PickerSession>(raw)
                            }
                        if (session.mediaItemsSet) {
                            ready = true
                            break
                        }
                        delay(3000L)
                    }
                    if (!ready) error("Google Photos selection timed out.")

                    val itemsReq =
                        Request
                            .Builder()
                            .url("$baseUrl/v1/mediaItems?sessionId=$sessionId")
                            .header("Authorization", "Bearer $accessToken")
                            .build()
                    val items =
                        httpClient.newCall(itemsReq).execute().use { response ->
                            val raw = response.body?.string().orEmpty()
                            if (!response.isSuccessful) {
                                error("Listing picked items failed (${response.code}): $raw")
                            }
                            json.decodeFromString<PickerMediaItemsResponse>(raw).mediaItems
                        }

                    targetDir.mkdirs()
                    var downloaded = 0
                    for (item in items) {
                        if (item.type != null && item.type != "PHOTO") continue
                        val base = item.mediaFile?.baseUrl ?: continue
                        val downloadUrl = "$base=w1920-h1080"
                        val fileName =
                            (item.mediaFile.filename ?: "${item.id}.jpg")
                                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val outFile = File(targetDir, "${item.id.take(8)}_$fileName")
                        val dlReq =
                            Request
                                .Builder()
                                .url(downloadUrl)
                                .header("Authorization", "Bearer $accessToken")
                                .build()
                        httpClient.newCall(dlReq).execute().use { dlResp ->
                            if (dlResp.isSuccessful) {
                                dlResp.body?.byteStream()?.use { input ->
                                    outFile.outputStream().use { output -> input.copyTo(output) }
                                }
                                downloaded++
                            }
                        }
                    }
                    downloaded
                }
            }

        companion object {
            const val DEFAULT_BASE_URL = "https://photospicker.googleapis.com"
        }
    }
