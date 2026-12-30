package io.github.pickledcoder.tvphotolauncher.data.auth

import io.github.pickledcoder.tvphotolauncher.BuildConfig
import io.github.pickledcoder.tvphotolauncher.model.GoogleAccountState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/** Response returned when starting a Google OAuth 2.0 Device Authorization session. */
@Serializable
data class DeviceCodeResponse(
    @SerialName("device_code") val deviceCode: String,
    @SerialName("user_code") val userCode: String,
    @SerialName("verification_url") val verificationUrl: String,
    @SerialName("expires_in") val expiresIn: Int,
    @SerialName("interval") val interval: Int = 5,
)

@Serializable
private data class TokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long = 3600L,
    @SerialName("error") val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
)

@Serializable
private data class UserInfoResponse(
    @SerialName("email") val email: String? = null,
)

/** Manages Google OAuth 2.0 Device Flow authentication and token refresh for TV. */
@Singleton
class GoogleAuthRepository
    constructor(
        private val httpClient: OkHttpClient,
        private val json: Json,
        private val tokenStore: OAuthTokenStore,
        private val clientId: String,
        private val clientSecret: String,
        private val oauthBaseUrl: String = DEFAULT_OAUTH_BASE_URL,
        private val userInfoUrl: String = DEFAULT_USER_INFO_URL,
    ) {
        @Inject
        constructor(
            httpClient: OkHttpClient,
            json: Json,
            tokenStore: OAuthTokenStore,
        ) : this(
            httpClient = httpClient,
            json = json,
            tokenStore = tokenStore,
            clientId = BuildConfig.GOOGLE_CLIENT_ID,
            clientSecret = BuildConfig.GOOGLE_CLIENT_SECRET,
        )

        private val _accountState = MutableStateFlow(buildAccountState())
        val accountState: StateFlow<GoogleAccountState> = _accountState.asStateFlow()

        private fun buildAccountState(): GoogleAccountState {
            val tokens = tokenStore.read()
            return GoogleAccountState(
                isSignedIn = tokens != null,
                email = tokens?.email,
                isConfigured = clientId.isNotBlank() && clientSecret.isNotBlank(),
            )
        }

        /** Starts OAuth 2.0 Device Authorization Grant for Calendar and Photos Picker scopes. */
        suspend fun requestDeviceCode(): Result<DeviceCodeResponse> =
            withContext(Dispatchers.IO) {
                if (clientId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "GOOGLE_CLIENT_ID is not configured in local.properties",
                        ),
                    )
                }
                runCatching {
                    val body =
                        FormBody
                            .Builder()
                            .add("client_id", clientId)
                            .add("scope", SCOPES)
                            .build()
                    val request =
                        Request
                            .Builder()
                            .url("$oauthBaseUrl/device/code")
                            .post(body)
                            .build()
                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            error("Device code request failed (${response.code}): $raw")
                        }
                        json.decodeFromString<DeviceCodeResponse>(raw)
                    }
                }
            }

        /** Polls Google's token endpoint until the user completes sign-in or the code expires. */
        suspend fun pollForToken(deviceCodeResponse: DeviceCodeResponse): Result<StoredTokens> =
            withContext(Dispatchers.IO) {
                runCatching {
                    var pollIntervalMs = (deviceCodeResponse.interval.coerceAtLeast(1)) * 1000L
                    val deadline = System.currentTimeMillis() + deviceCodeResponse.expiresIn * 1000L

                    while (System.currentTimeMillis() < deadline) {
                        delay(pollIntervalMs)
                        val form =
                            FormBody
                                .Builder()
                                .add("client_id", clientId)
                                .apply {
                                    if (clientSecret.isNotBlank()) {
                                        add("client_secret", clientSecret)
                                    }
                                }
                                .add("device_code", deviceCodeResponse.deviceCode)
                                .add("grant_type", DEVICE_GRANT_TYPE)
                                .build()

                        val request =
                            Request
                                .Builder()
                                .url("$oauthBaseUrl/token")
                                .post(form)
                                .build()

                        val tokenResp =
                            httpClient.newCall(request).execute().use { response ->
                                val raw = response.body?.string().orEmpty()
                                json.decodeFromString<TokenResponse>(raw)
                            }

                        when (tokenResp.error) {
                            null -> {
                                val access =
                                    tokenResp.accessToken
                                        ?: error("Missing access_token in response")
                                val email = fetchEmail(access)
                                val stored =
                                    StoredTokens(
                                        accessToken = access,
                                        refreshToken = tokenResp.refreshToken,
                                        expiresAtEpochMillis =
                                            System.currentTimeMillis() + (tokenResp.expiresIn - 60) * 1000L,
                                        email = email,
                                    )
                                tokenStore.save(stored)
                                _accountState.value = buildAccountState()
                                return@runCatching stored
                            }

                            "authorization_pending" -> continue
                            "slow_down" -> {
                                pollIntervalMs += 5000L
                                continue
                            }

                            else -> error(tokenResp.errorDescription ?: tokenResp.error)
                        }
                    }
                    error("Sign-in code expired. Please try again.")
                }
            }

        /** Returns a valid access token, refreshing it automatically if expired. */
        suspend fun getValidAccessToken(): String? =
            withContext(Dispatchers.IO) {
                val current = tokenStore.read() ?: return@withContext null
                if (System.currentTimeMillis() < current.expiresAtEpochMillis) {
                    return@withContext current.accessToken
                }
                val refreshToken = current.refreshToken ?: return@withContext null
                refreshAccessToken(refreshToken, current.email)
            }

        private fun refreshAccessToken(
            refreshToken: String,
            existingEmail: String?,
        ): String? =
            runCatching {
                val form =
                    FormBody
                        .Builder()
                        .add("client_id", clientId)
                        .apply {
                            if (clientSecret.isNotBlank()) {
                                add("client_secret", clientSecret)
                            }
                        }
                        .add("refresh_token", refreshToken)
                        .add("grant_type", "refresh_token")
                        .build()

                val request =
                    Request
                        .Builder()
                        .url("$oauthBaseUrl/token")
                        .post(form)
                        .build()

                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) return null
                    val parsed = json.decodeFromString<TokenResponse>(raw)
                    val access = parsed.accessToken ?: return null
                    val updated =
                        StoredTokens(
                            accessToken = access,
                            refreshToken = parsed.refreshToken ?: refreshToken,
                            expiresAtEpochMillis =
                                System.currentTimeMillis() + (parsed.expiresIn - 60) * 1000L,
                            email = existingEmail,
                        )
                    tokenStore.save(updated)
                    _accountState.value = buildAccountState()
                    access
                }
            }.getOrNull()

        private fun fetchEmail(accessToken: String): String? =
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url(userInfoUrl)
                        .header("Authorization", "Bearer $accessToken")
                        .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return null
                    val raw = response.body?.string().orEmpty()
                    json.decodeFromString<UserInfoResponse>(raw).email
                }
            }.getOrNull()

        fun signOut() {
            tokenStore.clear()
            _accountState.value = buildAccountState()
        }

        companion object {
            const val DEFAULT_OAUTH_BASE_URL = "https://oauth2.googleapis.com"
            const val DEFAULT_USER_INFO_URL = "https://www.googleapis.com/oauth2/v2/userinfo"
            const val DEVICE_GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
            const val SCOPES =
                "email https://www.googleapis.com/auth/calendar.readonly " +
                    "https://www.googleapis.com/auth/photospicker.mediaitems.readonly"
        }
    }
