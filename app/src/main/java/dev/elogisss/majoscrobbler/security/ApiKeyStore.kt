package dev.elogisss.majoscrobbler.security

import android.content.Context
import dev.elogisss.majoscrobbler.network.CustomHeader
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Guarda la API key y las cabeceras personalizadas cifradas en SharedPreferences privadas.
 * Los nombres de las cabeceras quedan en claro; sus valores se cifran con la clave AES de
 * Android Keystore, así que el archivo de preferencias no sirve fuera del dispositivo.
 *
 * Cada perfil de servidor usa sus propias claves; el perfil `default` conserva los nombres
 * históricos para migrar sin perder secretos del servidor único.
 */
/** Cabeceras leídas y cuántas no se pudieron descifrar. */
data class LoadedCustomHeaders(
    val headers: List<CustomHeader>,
    val unreadableCount: Int,
)

class ApiKeyStore(
    context: Context,
    private val cipher: ApiKeyCipher,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    // Las cachés se indexan por el valor cifrado persistido: si las preferencias cambian fuera
    // de este store, la clave no coincide y se vuelve a descifrar.
    @Volatile
    private var cachedApiKey: CachedSecret? = null

    @Volatile
    private var cachedAdminPassword: CachedSecret? = null

    @Volatile
    private var cachedLastfmApiKey: CachedSecret? = null

    @Volatile
    private var cachedSpotifyClientSecret: CachedSecret? = null

    @Volatile
    private var cachedCustomHeaders: CachedHeaders? = null

    fun saveApiKey(apiKey: String, profileId: String = DEFAULT_PROFILE_ID) {
        synchronized(lock) {
            val encoded = cipher.encrypt(apiKey)
            prefs.edit().putString(scopedKey(KEY_API_KEY, profileId), encoded).apply()
            cachedApiKey = CachedSecret(encoded, apiKey)
        }
    }

    /** Devuelve la key guardada o `null` si no hay o no se puede descifrar. */
    fun loadApiKey(profileId: String = DEFAULT_PROFILE_ID): String? = synchronized(lock) {
        val encoded = prefs.getString(scopedKey(KEY_API_KEY, profileId), null)
        if (encoded == null) {
            cachedApiKey = null
            return null
        }
        cachedApiKey?.takeIf { it.encoded == encoded }?.let { return it.value }
        val decrypted = runCatching { cipher.decrypt(encoded) }.getOrNull()
        cachedApiKey = CachedSecret(encoded, decrypted)
        decrypted
    }

    fun saveCustomHeaders(
        headers: List<CustomHeader>,
        profileId: String = DEFAULT_PROFILE_ID,
    ) {
        synchronized(lock) {
            val snapshot = headers.toList()
            val stored = snapshot.map { header ->
                StoredHeader(
                    name = header.name,
                    encryptedValue = cipher.encrypt(header.value),
                )
            }
            val raw = json.encodeToString(stored)
            prefs.edit()
                .putString(scopedKey(KEY_CUSTOM_HEADERS, profileId), raw)
                .apply()
            cachedCustomHeaders = CachedHeaders(
                raw = raw,
                loaded = LoadedCustomHeaders(headers = snapshot, unreadableCount = 0),
            )
        }
    }

    /** Devuelve las cabeceras guardadas y cuántas no se pudieron descifrar. */
    fun loadCustomHeaders(profileId: String = DEFAULT_PROFILE_ID): LoadedCustomHeaders =
        synchronized(lock) {
            val raw = prefs.getString(scopedKey(KEY_CUSTOM_HEADERS, profileId), null)
            if (raw == null) {
                cachedCustomHeaders = null
                return LoadedCustomHeaders(headers = emptyList(), unreadableCount = 0)
            }
            cachedCustomHeaders?.takeIf { it.raw == raw }?.let { return it.loaded }
            val loaded = parseCustomHeaders(raw)
            cachedCustomHeaders = CachedHeaders(raw = raw, loaded = loaded)
            loaded
        }

    private fun parseCustomHeaders(raw: String): LoadedCustomHeaders {
        val stored = runCatching {
            json.decodeFromString<List<StoredHeader>>(raw)
        }.getOrElse {
            return LoadedCustomHeaders(headers = emptyList(), unreadableCount = 1)
        }
        val headers = mutableListOf<CustomHeader>()
        var unreadable = 0
        for (header in stored) {
            val decrypted = runCatching { cipher.decrypt(header.encryptedValue) }.getOrNull()
            if (decrypted == null) {
                unreadable += 1
            } else {
                headers += CustomHeader(header.name, decrypted)
            }
        }
        return LoadedCustomHeaders(headers = headers, unreadableCount = unreadable)
    }

    fun saveAdminPassword(password: String, profileId: String = DEFAULT_PROFILE_ID) {
        synchronized(lock) {
            val encoded = cipher.encrypt(password)
            prefs.edit()
                .putString(scopedKey(KEY_ADMIN_PASSWORD, profileId), encoded)
                .apply()
            cachedAdminPassword = CachedSecret(encoded, password)
        }
    }

    /** Devuelve la contraseña de admin guardada o `null` si no hay o no se puede descifrar. */
    fun loadAdminPassword(profileId: String = DEFAULT_PROFILE_ID): String? =
        synchronized(lock) {
            val encoded = prefs.getString(scopedKey(KEY_ADMIN_PASSWORD, profileId), null)
            if (encoded == null) {
                cachedAdminPassword = null
                return null
            }
            cachedAdminPassword?.takeIf { it.encoded == encoded }?.let { return it.value }
            val decrypted = runCatching { cipher.decrypt(encoded) }.getOrNull()
            cachedAdminPassword = CachedSecret(encoded, decrypted)
            decrypted
        }

    fun saveLastfmApiKey(apiKey: String) {
        synchronized(lock) {
            val encoded = cipher.encrypt(apiKey)
            prefs.edit().putString(KEY_LASTFM_API_KEY, encoded).apply()
            cachedLastfmApiKey = CachedSecret(encoded, apiKey)
        }
    }

    /** Devuelve la API key de Last.fm guardada o `null` si no hay o no se puede descifrar. */
    fun loadLastfmApiKey(): String? = synchronized(lock) {
        val encoded = prefs.getString(KEY_LASTFM_API_KEY, null)
        if (encoded == null) {
            cachedLastfmApiKey = null
            return null
        }
        cachedLastfmApiKey?.takeIf { it.encoded == encoded }?.let { return it.value }
        val decrypted = runCatching { cipher.decrypt(encoded) }.getOrNull()
        cachedLastfmApiKey = CachedSecret(encoded, decrypted)
        decrypted
    }

    fun clearLastfmApiKey() {
        synchronized(lock) {
            prefs.edit().remove(KEY_LASTFM_API_KEY).apply()
            cachedLastfmApiKey = null
        }
    }

    fun saveSpotifyClientSecret(secret: String) {
        synchronized(lock) {
            val encoded = cipher.encrypt(secret)
            prefs.edit().putString(KEY_SPOTIFY_CLIENT_SECRET, encoded).apply()
            cachedSpotifyClientSecret = CachedSecret(encoded, secret)
        }
    }

    /** Devuelve el Client Secret de Spotify guardado o `null` si falta o no se puede descifrar. */
    fun loadSpotifyClientSecret(): String? = synchronized(lock) {
        val encoded = prefs.getString(KEY_SPOTIFY_CLIENT_SECRET, null)
        if (encoded == null) {
            cachedSpotifyClientSecret = null
            return null
        }
        cachedSpotifyClientSecret?.takeIf { it.encoded == encoded }?.let { return it.value }
        val decrypted = runCatching { cipher.decrypt(encoded) }.getOrNull()
        cachedSpotifyClientSecret = CachedSecret(encoded, decrypted)
        decrypted
    }

    fun clearSpotifyClientSecret() {
        synchronized(lock) {
            prefs.edit().remove(KEY_SPOTIFY_CLIENT_SECRET).apply()
            cachedSpotifyClientSecret = null
        }
    }

    fun clearAdminPassword(profileId: String = DEFAULT_PROFILE_ID) {
        synchronized(lock) {
            prefs.edit().remove(scopedKey(KEY_ADMIN_PASSWORD, profileId)).apply()
            cachedAdminPassword = null
        }
    }

    fun clear(profileId: String = DEFAULT_PROFILE_ID) {
        synchronized(lock) {
            prefs.edit().remove(scopedKey(KEY_API_KEY, profileId)).apply()
            cachedApiKey = null
        }
    }

    /** Borra todos los secretos de un perfil eliminado (API key, contraseña y cabeceras). */
    fun clearProfileSecrets(profileId: String) {
        synchronized(lock) {
            prefs.edit()
                .remove(scopedKey(KEY_API_KEY, profileId))
                .remove(scopedKey(KEY_ADMIN_PASSWORD, profileId))
                .remove(scopedKey(KEY_CUSTOM_HEADERS, profileId))
                .apply()
            cachedApiKey = null
            cachedAdminPassword = null
            cachedCustomHeaders = null
        }
    }

    private fun scopedKey(base: String, profileId: String): String =
        if (profileId == DEFAULT_PROFILE_ID) base else "${base}_$profileId"

    private data class CachedSecret(
        val encoded: String,
        val value: String?,
    )

    private data class CachedHeaders(
        val raw: String,
        val loaded: LoadedCustomHeaders,
    )

    @Serializable
    private data class StoredHeader(
        val name: String,
        val encryptedValue: String,
    )

    private companion object {
        const val PREFS_NAME = "majoscrobbler_secrets"
        const val KEY_API_KEY = "maloja_api_key"
        const val KEY_LASTFM_API_KEY = "lastfm_metadata_api_key"
        const val KEY_SPOTIFY_CLIENT_SECRET = "spotify_metadata_client_secret"
        const val KEY_CUSTOM_HEADERS = "custom_headers"
        const val KEY_ADMIN_PASSWORD = "maloja_admin_password"
        const val DEFAULT_PROFILE_ID = "default"
        val json = Json { ignoreUnknownKeys = true }
    }
}
