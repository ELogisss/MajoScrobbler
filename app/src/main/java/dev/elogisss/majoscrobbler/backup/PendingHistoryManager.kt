package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.settings.DEFAULT_SERVER_PROFILE_ID
import kotlinx.coroutines.flow.first

sealed interface PendingHistoryImportOutcome {
    data class Success(val imported: Int, val skippedDuplicates: Int) :
        PendingHistoryImportOutcome

    data class Error(val message: String) : PendingHistoryImportOutcome
}

/** Exporta e importa la cola pendiente en JSONL sin duplicar scrobbles ya existentes. */
class PendingHistoryManager(
    private val dao: PendingScrobbleDao,
    private val activeProfileId: suspend () -> String = { DEFAULT_SERVER_PROFILE_ID },
) {
    suspend fun export(): String =
        PendingHistoryJsonl.export(dao.observeQueue().first())

    suspend fun import(text: String): PendingHistoryImportOutcome {
        val entries = when (val parsed = PendingHistoryJsonl.parse(text)) {
            is PendingHistoryParseResult.Failure -> return PendingHistoryImportOutcome.Error(
                "Línea ${parsed.line}: ${parsed.message}",
            )

            is PendingHistoryParseResult.Success -> parsed.entries
        }
        val existingKeys = dao.observeQueue().first()
            .mapTo(mutableSetOf()) { item -> duplicateKey(item.time, item.artists, item.title) }
        val profileId = activeProfileId()
        var imported = 0
        var skipped = 0
        for (entry in entries) {
            val key = duplicateKey(entry.time, entry.artists, entry.title)
            if (key in existingKeys) {
                skipped += 1
                continue
            }
            existingKeys += key
            dao.insert(
                PendingScrobble(
                    artists = entry.artists,
                    title = entry.title,
                    album = entry.album,
                    albumArtists = entry.albumArtists,
                    durationSeconds = entry.durationSeconds,
                    lengthSeconds = entry.lengthSeconds,
                    time = entry.time,
                    status = ScrobbleStatus.PENDING,
                    lastError = null,
                    lastAttemptAt = null,
                    attempts = 0,
                    profileId = profileId,
                ),
            )
            imported += 1
        }
        return PendingHistoryImportOutcome.Success(
            imported = imported,
            skippedDuplicates = skipped,
        )
    }

    private fun duplicateKey(time: Long, artists: List<String>, title: String): String =
        "$time|${artists.joinToString("\u001F") { it.trim() }}|${title.trim()}"
}
