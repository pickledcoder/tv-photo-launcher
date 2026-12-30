package io.github.pickledcoder.tvphotolauncher.data.photos

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

/** Unit tests for [GooglePhotosPickerApi] session creation and local photo download. */
class GooglePhotosPickerApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: GooglePhotosPickerApi
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = createTempDirectory("picker_test").toFile()
        api =
            GooglePhotosPickerApi(
                httpClient = OkHttpClient(),
                json = Json { ignoreUnknownKeys = true },
                baseUrl = server.url("").toString().trimEnd('/'),
            )
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        server.shutdown()
    }

    @Test
    fun createSessionAndDownloadPickedPhotos_downloadsPhotosOnly() =
        runTest {
            val baseUrl = server.url("").toString().trimEnd('/')
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "id": "sess-1",
                      "pickerUri": "https://photos.google.com/picker/sess-1",
                      "mediaItemsSet": false
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "id": "sess-1",
                      "pickerUri": "https://photos.google.com/picker/sess-1",
                      "mediaItemsSet": true
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "mediaItems": [
                        {
                          "id": "photo12345",
                          "type": "PHOTO",
                          "mediaFile": {
                            "baseUrl": "$baseUrl/img/1",
                            "filename": "beach.jpg"
                          }
                        },
                        {
                          "id": "video99999",
                          "type": "VIDEO",
                          "mediaFile": {
                            "baseUrl": "$baseUrl/vid/1",
                            "filename": "clip.mp4"
                          }
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(MockResponse().setBody("fake-jpeg-bytes"))

            val session = api.createSession("token").getOrThrow()
            assertEquals("sess-1", session.id)

            val count = api.awaitSelectionAndDownload("token", session.id, tempDir).getOrThrow()
            assertEquals(1, count)
            assertEquals(1, tempDir.listFiles()?.size)
        }
}
