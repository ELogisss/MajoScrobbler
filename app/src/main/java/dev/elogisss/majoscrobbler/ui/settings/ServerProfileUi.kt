package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.settings.ServerProfile

data class ServerProfileItem(
    val id: String,
    val name: String,
    val url: String,
    val active: Boolean,
)

internal fun List<ServerProfile>.toUiItems(activeId: String): List<ServerProfileItem> =
    map { profile ->
        ServerProfileItem(
            id = profile.id,
            name = profile.name,
            url = profile.url,
            active = profile.id == activeId,
        )
    }

internal fun isValidProfileDraft(name: String, url: String): Boolean =
    name.trim().isNotEmpty() && isValidServerUrl(url)

internal fun canDeleteProfile(profiles: List<ServerProfileItem>): Boolean =
    profiles.size > 1
