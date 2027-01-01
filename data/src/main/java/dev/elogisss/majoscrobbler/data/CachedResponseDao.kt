package dev.elogisss.majoscrobbler.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CachedResponseDao {
    @Query("SELECT * FROM cached_responses WHERE cacheKey = :cacheKey")
    suspend fun getByKey(cacheKey: String): CachedResponse?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(response: CachedResponse)

    @Query("DELETE FROM cached_responses WHERE cacheKey = :cacheKey")
    suspend fun deleteByKey(cacheKey: String): Int

    @Query("DELETE FROM cached_responses WHERE fetchedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query("SELECT * FROM cached_responses ORDER BY fetchedAt ASC")
    suspend fun listOldestFirst(): List<CachedResponse>

    @Query("SELECT COUNT(*) FROM cached_responses")
    suspend fun count(): Int

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM cached_responses")
    suspend fun totalSizeBytes(): Long

    @Query("DELETE FROM cached_responses")
    suspend fun clear()

    /** Borra respuestas de datos (no imágenes) tras una mutación en el servidor. */
    @Query("DELETE FROM cached_responses WHERE kind NOT IN ('IMAGE', 'IMAGE_PLACEHOLDER')")
    suspend fun deleteDataEntries(): Int
}
