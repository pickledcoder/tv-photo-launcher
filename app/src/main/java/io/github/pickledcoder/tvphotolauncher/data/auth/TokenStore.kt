package io.github.pickledcoder.tvphotolauncher.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Stored OAuth 2.0 credentials for the signed-in Google account. */
data class StoredTokens(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochMillis: Long,
    val email: String? = null,
)

/** Abstraction for persisting OAuth tokens securely. */
interface OAuthTokenStore {
    fun read(): StoredTokens?

    fun save(tokens: StoredTokens)

    fun clear()
}

/** EncryptedSharedPreferences implementation of [OAuthTokenStore]. */
@Singleton
class EncryptedTokenStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : OAuthTokenStore {
        private val prefs: SharedPreferences by lazy {
            val masterKey =
                MasterKey
                    .Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
            EncryptedSharedPreferences.create(
                context,
                "google_oauth_tokens",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        override fun read(): StoredTokens? {
            val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
            val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
            val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
            val email = prefs.getString(KEY_EMAIL, null)
            return StoredTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochMillis = expiresAt,
                email = email,
            )
        }

        override fun save(tokens: StoredTokens) {
            prefs
                .edit()
                .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
                .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
                .putLong(KEY_EXPIRES_AT, tokens.expiresAtEpochMillis)
                .putString(KEY_EMAIL, tokens.email)
                .apply()
        }

        override fun clear() {
            prefs.edit().clear().apply()
        }

        private companion object {
            const val KEY_ACCESS_TOKEN = "access_token"
            const val KEY_REFRESH_TOKEN = "refresh_token"
            const val KEY_EXPIRES_AT = "expires_at"
            const val KEY_EMAIL = "email"
        }
    }
