package io.github.pickledcoder.tvphotolauncher.data.auth

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryTokenStore(
    private var tokens: StoredTokens? = null,
) : OAuthTokenStore {
    override fun read(): StoredTokens? = tokens

    override fun save(tokens: StoredTokens) {
        this.tokens = tokens
    }

    override fun clear() {
        tokens = null
    }
}

/** Unit tests for [GoogleAuthRepository] covering Device Flow and token refresh. */
class GoogleAuthRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var tokenStore: InMemoryTokenStore
    private lateinit var repo: GoogleAuthRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tokenStore = InMemoryTokenStore()
        val baseUrl = server.url("").toString().trimEnd('/')
        repo =
            GoogleAuthRepository(
                httpClient = OkHttpClient(),
                json = Json { ignoreUnknownKeys = true },
                tokenStore = tokenStore,
                clientId = "test-client-id",
                clientSecret = "test-secret",
                oauthBaseUrl = baseUrl,
                userInfoUrl = "$baseUrl/userinfo",
            )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun deviceFlow_pollsThroughPendingAndSavesTokens() =
        runTest {
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "device_code": "dev-123",
                      "user_code": "ABCD-EFGH",
                      "verification_url": "https://www.google.com/device",
                      "expires_in": 60,
                      "interval": 1
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(
                MockResponse().setBody("""{"error": "authorization_pending"}"""),
            )
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "access_token": "access-xyz",
                      "refresh_token": "refresh-xyz",
                      "expires_in": 3600
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(
                MockResponse().setBody("""{"email": "family@example.com"}"""),
            )

            val codeResp = repo.requestDeviceCode().getOrThrow()
            assertEquals("ABCD-EFGH", codeResp.userCode)

            val tokens = repo.pollForToken(codeResp).getOrThrow()
            assertEquals("access-xyz", tokens.accessToken)
            assertEquals("refresh-xyz", tokens.refreshToken)
            assertEquals("family@example.com", tokens.email)
            assertTrue(repo.accountState.value.isSignedIn)
        }

    @Test
    fun getValidAccessToken_refreshesWhenExpired() =
        runTest {
            tokenStore.save(
                StoredTokens(
                    accessToken = "old-token",
                    refreshToken = "refresh-123",
                    expiresAtEpochMillis = 0L,
                    email = "family@example.com",
                ),
            )
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "access_token": "new-token",
                      "expires_in": 3600
                    }
                    """.trimIndent(),
                ),
            )

            val refreshed = repo.getValidAccessToken()
            assertEquals("new-token", refreshed)
            assertEquals("new-token", tokenStore.read()?.accessToken)
            assertEquals("refresh-123", tokenStore.read()?.refreshToken)
        }
}
