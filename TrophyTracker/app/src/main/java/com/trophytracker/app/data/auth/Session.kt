package com.trophytracker.app.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.trophytracker.app.data.psn.PsnAuth
import com.trophytracker.app.data.psn.PsnAuthException
import com.trophytracker.app.data.psn.SessionExpiredException
import com.trophytracker.app.data.psn.TokenProvider
import com.trophytracker.app.data.psn.TokenResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class AuthTokens(
    val accessToken: String,
    val accessExpiresAt: Long,
    val refreshToken: String?,
    val refreshExpiresAt: Long,
)

/** Where tokens live. The Android implementation encrypts them with a hardware-backed key. */
interface TokenStorage {
    fun load(): AuthTokens?
    fun save(tokens: AuthTokens)
    fun clear()
}

class KeystoreTokenStorage(context: Context) : TokenStorage {
    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): AuthTokens? {
        val blob = prefs.getString(KEY_BLOB, null) ?: return null
        return runCatching {
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, IV_LEN)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(bytes, IV_LEN, bytes.size - IV_LEN)
            json.decodeFromString(AuthTokens.serializer(), plain.decodeToString())
        }.getOrNull()
    }

    override fun save(tokens: AuthTokens) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(json.encodeToString(AuthTokens.serializer(), tokens).encodeToByteArray())
        val blob = cipher.iv + encrypted
        prefs.edit().putString(KEY_BLOB, Base64.encodeToString(blob, Base64.NO_WRAP)).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_BLOB).apply()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ALIAS = "trophy_tracker_tokens"
        const val KEY_BLOB = "tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LEN = 12
    }
}

/** Holds the signed-in session and refreshes the access token when it runs out. */
class SessionManager(
    private val auth: PsnAuth,
    private val storage: TokenStorage,
    private val clock: () -> Long = System::currentTimeMillis,
) : TokenProvider {
    private val mutex = Mutex()
    private var tokens: AuthTokens? = storage.load()
    private val _signedIn = MutableStateFlow(tokens != null)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    suspend fun signInWithCode(code: String) {
        store(auth.exchangeCodeForTokens(code))
    }

    suspend fun signInWithNpsso(npsso: String) {
        val code = auth.exchangeNpssoForCode(npsso)
        signInWithCode(code)
    }

    fun signOut() {
        tokens = null
        storage.clear()
        _signedIn.value = false
    }

    override suspend fun accessToken(): String = mutex.withLock {
        val current = tokens ?: throw SessionExpiredException()
        if (current.accessExpiresAt - EXPIRY_MARGIN_MS > clock()) current.accessToken else refreshLocked()
    }

    override suspend fun refresh(): String = mutex.withLock { refreshLocked() }

    private suspend fun refreshLocked(): String {
        val current = tokens ?: throw SessionExpiredException()
        val refreshToken = current.refreshToken
        if (refreshToken == null || current.refreshExpiresAt <= clock()) {
            signOut()
            throw SessionExpiredException()
        }
        val response = try {
            auth.refresh(refreshToken)
        } catch (e: PsnAuthException) {
            signOut()
            throw SessionExpiredException()
        }
        return store(response, previousRefresh = current)
    }

    private fun store(response: TokenResponse, previousRefresh: AuthTokens? = null): String {
        val now = clock()
        val newTokens = AuthTokens(
            accessToken = response.accessToken,
            accessExpiresAt = now + response.expiresIn * 1000,
            refreshToken = response.refreshToken ?: previousRefresh?.refreshToken,
            refreshExpiresAt = response.refreshTokenExpiresIn?.let { now + it * 1000 }
                ?: previousRefresh?.refreshExpiresAt
                ?: (now + DEFAULT_REFRESH_LIFETIME_MS),
        )
        tokens = newTokens
        storage.save(newTokens)
        _signedIn.value = true
        return newTokens.accessToken
    }

    private companion object {
        const val EXPIRY_MARGIN_MS = 60_000L
        const val DEFAULT_REFRESH_LIFETIME_MS = 30L * 24 * 3600 * 1000
    }
}
