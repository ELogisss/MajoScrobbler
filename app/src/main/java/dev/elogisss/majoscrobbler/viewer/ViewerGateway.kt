package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaImageResult
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import okhttp3.OkHttpClient

/**
 * Gateway de solo lectura del viewer. Desacopla los repositorios de [MalojaClient] para poder
 * sustituirlo por fakes en tests.
 */
interface ViewerGateway {
    suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse>
    suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse>
    suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse>
    suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse>
    suspend fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String? = null,
        title: String? = null,
    ): MalojaResult<ScrobblesResponse>
    suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo>
    suspend fun trackInfo(trackArtists: List<String>, title: String): MalojaResult<TrackInfo>
    suspend fun albumInfo(albumArtists: List<String>, albumTitle: String): MalojaResult<AlbumInfo>
    suspend fun resolveImage(type: ImageType, id: Long): ImageResolution
}

/** Implementación real sobre [MalojaClient]. Las lecturas no llevan API key. */
class MalojaClientGateway(private val client: MalojaClient) : ViewerGateway {
    override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
        client.pulse(inRange = inRange, step = step)

    override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
        client.chartArtists(inRange = inRange)

    override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
        client.chartAlbums(inRange = inRange)

    override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
        client.chartTracks(inRange = inRange)

    override suspend fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String?,
        title: String?,
    ): MalojaResult<ScrobblesResponse> =
        client.scrobbles(page = page, perpage = perpage, artist = artist, title = title)

    override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
        client.artistInfo(artist)

    override suspend fun trackInfo(
        trackArtists: List<String>,
        title: String,
    ): MalojaResult<TrackInfo> = client.trackInfo(trackArtists = trackArtists, title = title)

    override suspend fun albumInfo(
        albumArtists: List<String>,
        albumTitle: String,
    ): MalojaResult<AlbumInfo> = client.albumInfo(albumArtists = albumArtists, albumTitle = albumTitle)

    override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution =
        when (val result = client.resolveImage(type = type, id = id)) {
            is MalojaImageResult.Url -> ImageResolution.Url(
                url = result.url,
                fromCache = false,
                external = result.external,
            )

            MalojaImageResult.Placeholder -> ImageResolution.Placeholder
            MalojaImageResult.Error -> ImageResolution.Error
        }
}

/** Crea el gateway del viewer con la URL guardada en ajustes, sin API key. */
class ViewerGatewayProvider(
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient,
    private val externalImageClient: OkHttpClient? = null,
    private val imageLogger: (code: Int, host: String) -> Unit = { _, _ -> },
) {
    suspend fun currentGateway(): ViewerGateway? {
        val url = settingsRepository.currentServerUrl()
        if (url.isBlank()) return null
        return runCatching {
            MalojaClientGateway(
                MalojaClient(
                    baseUrl = url,
                    apiKey = null,
                    okHttpClient = okHttpClient,
                    externalImageClient = externalImageClient,
                    allowExternalImages = settingsRepository.loadExternalImagesEnabled(),
                    imageLogger = imageLogger,
                ),
            )
        }.getOrNull()
    }
}
