package dev.elogisss.majoscrobbler.maloja

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Resultado de `GET /test`. */
@Serializable
public data class TestResponse(
    public val status: String = "ok",
)

/** Sesión admin devuelta por `POST /auth/authenticate`. */
@Serializable
public data class AdminSession(
    public val token: String,
    @SerialName("cookie_name")
    public val cookieName: String = "maloja_sessiontoken",
)

/** Respuesta de éxito genérica de operaciones de administrador. */
@Serializable
public data class AdminActionResponse(
    public val status: String = "",
    public val desc: String? = null,
)

/** Información del servidor Maloja (`GET /serverinfo`). */
@Serializable
public data class ServerInfo(
    public val name: String = "",
    public val version: List<String> = emptyList(),
    @SerialName("versionstring")
    public val versionString: String = "",
    @SerialName("db_status")
    public val dbStatus: DbStatus = DbStatus(),
)

/** Estado de la base de datos informado por [ServerInfo]. */
@Serializable
public data class DbStatus(
    public val healthy: Boolean? = null,
    @SerialName("rebuildinprogress")
    public val rebuildInProgress: Boolean? = null,
    public val complete: Boolean? = null,
)

/** Álbum simplificado que aparece dentro de un [Track]. */
@Serializable
public data class Album(
    public val artists: List<String> = emptyList(),
    public val albumtitle: String = "",
    @SerialName("display_artist")
    public val displayArtist: String? = null,
)

/** Track tal como lo devuelve la API nativa. */
@Serializable
public data class Track(
    public val artists: List<String> = emptyList(),
    public val title: String = "",
    public val album: Album? = null,
    public val length: Int? = null,
)

/** Artista devuelto por `GET /search`. */
@Serializable
public data class SearchArtist(
    public val artist: String = "",
    public val link: String = "",
    public val image: String? = null,
)

/** Track devuelto por `GET /search`. */
@Serializable
public data class SearchTrack(
    public val track: Track = Track(),
    public val link: String = "",
    public val image: String? = null,
)

/** Álbum devuelto por `GET /search`. */
@Serializable
public data class SearchAlbum(
    public val album: Album = Album(),
    public val link: String = "",
    public val image: String? = null,
)

/** Respuesta de `GET /search`. */
@Serializable
public data class SearchResponse(
    public val status: String = "ok",
    public val artists: List<SearchArtist> = emptyList(),
    public val tracks: List<SearchTrack> = emptyList(),
    public val albums: List<SearchAlbum> = emptyList(),
)

/** Scrobble individual devuelto por `GET /scrobbles`. */
@Serializable
public data class Scrobble(
    public val time: Long = 0,
    public val track: Track = Track(),
    public val duration: Int? = null,
    public val origin: String? = null,
)

/** Bloque de paginación de `GET /scrobbles`. */
@Serializable
public data class Pagination(
    public val page: Int = 0,
    public val perpage: Int? = null,
    @SerialName("next_page")
    public val nextPage: String? = null,
    @SerialName("prev_page")
    public val prevPage: String? = null,
)

/** Respuesta de `GET /scrobbles`. */
@Serializable
public data class ScrobblesResponse(
    public val status: String = "ok",
    public val list: List<Scrobble> = emptyList(),
    public val pagination: Pagination? = null,
)

/** Respuesta de `GET /numscrobbles`. */
@Serializable
public data class NumScrobblesResponse(
    public val status: String = "ok",
    public val amount: Int = 0,
)

/** Entrada de `GET /charts/artists`. */
@Serializable
public data class ChartArtist(
    public val scrobbles: Int = 0,
    @SerialName("real_scrobbles")
    public val realScrobbles: Int = 0,
    public val artist: String = "",
    @SerialName("artist_id")
    public val artistId: Long? = null,
    public val rank: Int = 0,
    @SerialName("associated_artists")
    public val associatedArtists: List<String> = emptyList(),
)

/** Respuesta de `GET /charts/artists`. */
@Serializable
public data class ChartsArtistsResponse(
    public val status: String = "ok",
    public val list: List<ChartArtist> = emptyList(),
)

/** Entrada de `GET /charts/tracks`. */
@Serializable
public data class ChartTrack(
    public val scrobbles: Int = 0,
    public val track: Track = Track(),
    @SerialName("track_id")
    public val trackId: Long? = null,
    public val rank: Int = 0,
)

/** Respuesta de `GET /charts/tracks`. */
@Serializable
public data class ChartsTracksResponse(
    public val status: String = "ok",
    public val list: List<ChartTrack> = emptyList(),
)

/** Entrada de `GET /charts/albums`. */
@Serializable
public data class ChartAlbum(
    public val scrobbles: Int = 0,
    public val album: Album = Album(),
    @SerialName("album_id")
    public val albumId: Long? = null,
    public val rank: Int = 0,
)

/** Respuesta de `GET /charts/albums`. */
@Serializable
public data class ChartsAlbumsResponse(
    public val status: String = "ok",
    public val list: List<ChartAlbum> = emptyList(),
)

/** Rango temporal normalizado por Maloja. */
@Serializable
public data class RangeInfo(
    @SerialName("fromstring")
    public val fromString: String = "",
    @SerialName("tostr")
    public val toStr: String = "",
    @SerialName("fromstamp")
    public val fromStamp: Long = 0,
    @SerialName("tostamp")
    public val toStamp: Long = 0,
    public val description: String = "",
)

/** Punto devuelto por `GET /pulse`. */
@Serializable
public data class PulsePoint(
    public val range: RangeInfo = RangeInfo(),
    public val scrobbles: Int = 0,
    @SerialName("real_scrobbles")
    public val realScrobbles: Int = 0,
)

/** Respuesta de `GET /pulse`. */
@Serializable
public data class PulseResponse(
    public val status: String = "ok",
    public val list: List<PulsePoint> = emptyList(),
)

/** Punto devuelto por `GET /performance`. */
@Serializable
public data class PerformancePoint(
    public val range: RangeInfo = RangeInfo(),
    public val rank: Int? = null,
)

/** Respuesta de `GET /performance`. */
@Serializable
public data class PerformanceResponse(
    public val status: String = "ok",
    public val list: List<PerformancePoint> = emptyList(),
)

/** Punto devuelto por `GET /top/artists`. */
@Serializable
public data class TopArtistsPoint(
    public val range: RangeInfo = RangeInfo(),
    public val artist: String? = null,
    public val scrobbles: Int = 0,
    @SerialName("real_scrobbles")
    public val realScrobbles: Int = 0,
    @SerialName("associated_artists")
    public val associatedArtists: List<String> = emptyList(),
)

/** Respuesta de `GET /top/artists`. */
@Serializable
public data class TopArtistsResponse(
    public val status: String = "ok",
    public val list: List<TopArtistsPoint> = emptyList(),
)

/** Punto devuelto por `GET /top/tracks`. */
@Serializable
public data class TopTracksPoint(
    public val range: RangeInfo = RangeInfo(),
    public val track: Track? = null,
    public val scrobbles: Int = 0,
)

/** Respuesta de `GET /top/tracks`. */
@Serializable
public data class TopTracksResponse(
    public val status: String = "ok",
    public val list: List<TopTracksPoint> = emptyList(),
)

/** Punto devuelto por `GET /top/albums`. */
@Serializable
public data class TopAlbumsPoint(
    public val range: RangeInfo = RangeInfo(),
    public val album: Album? = null,
    public val scrobbles: Int = 0,
)

/** Respuesta de `GET /top/albums`. */
@Serializable
public data class TopAlbumsResponse(
    public val status: String = "ok",
    public val list: List<TopAlbumsPoint> = emptyList(),
)

/** Medallas de una entidad; el contenido de cada lista se conserva sin tipar. */
@Serializable
public data class Medals(
    public val gold: List<JsonElement> = emptyList(),
    public val silver: List<JsonElement> = emptyList(),
    public val bronze: List<JsonElement> = emptyList(),
)

/** Respuesta de `GET /artistinfo`. */
@Serializable
public data class ArtistInfo(
    public val artist: String = "",
    public val scrobbles: Int = 0,
    public val id: Long? = null,
    @SerialName("isalbumartist")
    public val isAlbumArtist: Boolean? = null,
    public val certification: JsonElement? = null,
    public val position: Int? = null,
    public val associated: List<String> = emptyList(),
    public val medals: Medals = Medals(),
    public val topweeks: Int = 0,
    public val replace: JsonElement? = null,
)

/** Respuesta de `GET /trackinfo`. */
@Serializable
public data class TrackInfo(
    public val track: Track = Track(),
    public val scrobbles: Int = 0,
    public val position: Int? = null,
    public val medals: Medals = Medals(),
    public val certification: JsonElement? = null,
    public val topweeks: Int = 0,
    public val id: Long? = null,
)

/** Respuesta de `GET /albuminfo`. */
@Serializable
public data class AlbumInfo(
    public val album: Album = Album(),
    public val scrobbles: Int = 0,
    public val certification: JsonElement? = null,
    public val id: Long? = null,
    public val position: Int? = null,
    public val medals: Medals = Medals(),
    public val topweeks: Int = 0,
)

/** Warning devuelto por la API, por ejemplo `scrobble_exists`. */
@Serializable
public data class ScrobbleWarning(
    public val type: String = "",
    public val value: JsonElement? = null,
    public val desc: String? = null,
)

/** Respuesta de `POST /newscrobble`. */
@Serializable
public data class NewScrobbleResponse(
    public val status: String = "",
    public val desc: String? = null,
    public val track: Track = Track(),
    public val warnings: List<ScrobbleWarning> = emptyList(),
)
