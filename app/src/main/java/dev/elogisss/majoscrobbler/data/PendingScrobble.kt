package dev.elogisss.majoscrobbler.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.elogisss.majoscrobbler.settings.DEFAULT_SERVER_PROFILE_ID

const val PROFILE_DELETED_REASON = "perfil eliminado"

/**
 * Scrobble pendiente de enviar (o ya enviado / fallido) en la cola local.
 *
 * [durationSeconds] son los segundos escuchados y [lengthSeconds] la duración total
 * de la pista, como espera `POST /apis/mlj_1/newscrobble` de Maloja. [time] es el
 * timestamp original de reproducción en segundos Unix y nunca se modifica al reintentar.
 */
@Entity(tableName = "pending_scrobbles")
data class PendingScrobble(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val artists: List<String>,
    val title: String,
    val album: String? = null,
    val durationSeconds: Long? = null,
    val lengthSeconds: Long? = null,
    val time: Long,
    val status: ScrobbleStatus = ScrobbleStatus.PENDING,
    val lastError: String? = null,
    val lastAttemptAt: Long? = null,
    val attempts: Int = 0,
    @ColumnInfo(defaultValue = "'[]'")
    val albumArtists: List<String> = emptyList(),
    @ColumnInfo(defaultValue = "'default'")
    val profileId: String = DEFAULT_SERVER_PROFILE_ID,
)
