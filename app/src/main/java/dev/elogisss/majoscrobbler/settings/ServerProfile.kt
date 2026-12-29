package dev.elogisss.majoscrobbler.settings

import dev.elogisss.majoscrobbler.data.DEFAULT_SERVER_PROFILE_ID
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Perfil de servidor Maloja; sus secretos viven cifrados en [dev.elogisss.majoscrobbler.security.ApiKeyStore]. */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val url: String,
)

internal data class ServerProfilesState(
    val profiles: List<ServerProfile>,
    val activeProfileId: String,
)

private val profilesJson = Json { ignoreUnknownKeys = true }

internal fun parseServerProfiles(
    rawProfiles: String?,
    legacyUrl: String,
    savedActiveId: String?,
): ServerProfilesState {
    val parsed = rawProfiles?.let { raw ->
        runCatching {
            profilesJson.decodeFromString(
                ListSerializer(ServerProfile.serializer()),
                raw,
            )
        }.getOrNull()
    }
    val profiles = parsed
        .orEmpty()
        .filter { it.id.isNotBlank() }
        .distinctBy { it.id }
    if (profiles.isEmpty()) {
        val fallback = ServerProfile(
            id = DEFAULT_SERVER_PROFILE_ID,
            name = "Principal",
            url = legacyUrl.trim(),
        )
        return ServerProfilesState(
            profiles = listOf(fallback),
            activeProfileId = DEFAULT_SERVER_PROFILE_ID,
        )
    }
    val active = savedActiveId?.takeIf { id -> profiles.any { it.id == id } }
        ?: profiles.first().id
    return ServerProfilesState(profiles = profiles, activeProfileId = active)
}

internal fun encodeServerProfiles(profiles: List<ServerProfile>): String =
    profilesJson.encodeToString(ListSerializer(ServerProfile.serializer()), profiles)
