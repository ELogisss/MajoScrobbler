package dev.elogisss.majoscrobbler.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingScrobbleDao {
    @Insert
    suspend fun insert(scrobble: PendingScrobble): Long

    @Query("SELECT * FROM pending_scrobbles WHERE status = :status ORDER BY time ASC")
    suspend fun listPending(status: ScrobbleStatus = ScrobbleStatus.PENDING): List<PendingScrobble>

    @Query("SELECT * FROM pending_scrobbles WHERE status = :status ORDER BY time ASC")
    suspend fun listByStatus(status: ScrobbleStatus): List<PendingScrobble>

    @Query("SELECT * FROM pending_scrobbles WHERE id = :id")
    suspend fun getById(id: Long): PendingScrobble?

    @Query(
        "UPDATE pending_scrobbles SET status = 'SENT', lastError = NULL, " +
            "lastAttemptAt = :attemptedAtEpochSeconds, attempts = attempts + 1 WHERE id = :id",
    )
    suspend fun markSent(id: Long, attemptedAtEpochSeconds: Long): Int

    @Query(
        "UPDATE pending_scrobbles SET status = 'FAILED', lastError = :reason, " +
            "lastAttemptAt = :attemptedAtEpochSeconds, attempts = attempts + 1 WHERE id = :id",
    )
    suspend fun markFailed(id: Long, reason: String, attemptedAtEpochSeconds: Long): Int

    @Query("SELECT COUNT(*) FROM pending_scrobbles WHERE status = :status")
    suspend fun countPending(status: ScrobbleStatus = ScrobbleStatus.PENDING): Int

    @Query("SELECT COUNT(*) FROM pending_scrobbles WHERE status = :status")
    suspend fun countByStatus(status: ScrobbleStatus): Int

    /** Observa los scrobbles pendientes en orden cronológico. */
    @Query("SELECT * FROM pending_scrobbles WHERE status = 'PENDING' ORDER BY time ASC")
    fun observePending(): Flow<List<PendingScrobble>>

    /** Observa la cola visible en la pantalla de pendientes (pendientes y fallidos). */
    @Query("SELECT * FROM pending_scrobbles WHERE status != 'SENT' ORDER BY time ASC")
    fun observeQueue(): Flow<List<PendingScrobble>>

    /** Anota un intento fallido sin cambiar el estado a FAILED (se reintentará). */
    @Query(
        "UPDATE pending_scrobbles SET lastError = :reason, " +
            "lastAttemptAt = :attemptedAtEpochSeconds, attempts = attempts + 1 WHERE id = :id",
    )
    suspend fun recordRetry(id: Long, reason: String, attemptedAtEpochSeconds: Long): Int

    /** Devuelve todos los fallidos a la cola de pendientes. */
    @Query("UPDATE pending_scrobbles SET status = 'PENDING', lastError = NULL WHERE status = 'FAILED'")
    suspend fun resetFailedToPending(): Int

    /** Marca como fallidos los pendientes de un perfil que se va a eliminar. */
    @Query(
        "UPDATE pending_scrobbles SET status = 'FAILED', lastError = :reason " +
            "WHERE profileId = :profileId AND status = 'PENDING'",
    )
    suspend fun markPendingFailedForProfile(profileId: String, reason: String): Int

    /** Descarta un scrobble de la cola. */
    @Query("DELETE FROM pending_scrobbles WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /** Borra enviados antiguos para que la tabla no crezca sin límite. */
    @Query(
        "DELETE FROM pending_scrobbles WHERE status = 'SENT' " +
            "AND lastAttemptAt IS NOT NULL AND lastAttemptAt < :cutoffEpochSeconds",
    )
    suspend fun deleteSentOlderThan(cutoffEpochSeconds: Long): Int
}
