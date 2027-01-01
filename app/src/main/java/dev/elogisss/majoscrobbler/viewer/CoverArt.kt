package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository
import kotlinx.coroutines.CancellationException

/**
 * Resolución compartida de portadas para fichas, Historial y Buscar.
 *
 * La portada del álbum se intenta antes que la imagen propia del track: Maloja suele responder
 * `202` durante mucho tiempo para imágenes de track inexistentes y bloquearía la portada buena.
 */
suspend fun resolveAlbumCoverArt(
    artists: List<String>,
    title: String,
    repository: ViewerRepository,
    imageRepository: ViewerImageRepository,
    metadataFallback: MetadataFallbackRepository? = null,
    forceRefresh: Boolean = false,
): ImageResolution {
    val cleanArtists = artists.map { it.trim() }.filter { it.isNotEmpty() }
    val cleanTitle = title.trim()
    if (cleanArtists.isEmpty() || cleanTitle.isEmpty()) return ImageResolution.Placeholder
    val albumId = try {
        when (
            val result = repository.albumDetail(
                artists = cleanArtists,
                title = cleanTitle,
                forceRefresh = forceRefresh,
            )
        ) {
            is ViewerResult.Success -> result.data.id
            is ViewerResult.Failure -> result.cachedData?.id
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }?.takeIf { it > 0L }

    var resolution: ImageResolution = ImageResolution.Placeholder
    if (albumId != null) {
        resolution = imageRepository.resolve(ImageType.ALBUM, albumId)
        if (resolution is ImageResolution.Url) return resolution
    }
    metadataFallback
        ?.resolveAlbumImage(cleanArtists, cleanTitle, forceRefresh = forceRefresh)
        ?.let { return it }
    return resolution
}

/** Resuelve la portada de un track/álbum usando su álbum y, si falta, la imagen propia. */
suspend fun resolveTrackCoverArt(
    track: Track,
    repository: ViewerRepository,
    imageRepository: ViewerImageRepository,
    metadataFallback: MetadataFallbackRepository? = null,
    trackId: Long? = null,
    forceRefresh: Boolean = false,
): ImageResolution {
    val album = track.album?.takeIf { it.albumtitle.isNotBlank() }
    val albumArtists = album?.artists?.filter { it.isNotBlank() }.orEmpty()
        .ifEmpty { track.artists.filter { it.isNotBlank() } }
    var best: ImageResolution = ImageResolution.Placeholder
    if (album != null && albumArtists.isNotEmpty()) {
        val albumCover = resolveAlbumCoverArt(
            artists = albumArtists,
            title = album.albumtitle,
            repository = repository,
            imageRepository = imageRepository,
            metadataFallback = metadataFallback,
            forceRefresh = forceRefresh,
        )
        if (albumCover is ImageResolution.Url) return albumCover
        if (albumCover is ImageResolution.Error) best = albumCover
    }
    val resolvedTrackId = trackId?.takeIf { it > 0L } ?: try {
        when (
            val result = repository.trackDetail(
                artists = track.artists,
                title = track.title,
                forceRefresh = forceRefresh,
            )
        ) {
            is ViewerResult.Success -> result.data.id
            is ViewerResult.Failure -> result.cachedData?.id
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }?.takeIf { it > 0L }
    if (resolvedTrackId != null) {
        val own = imageRepository.resolve(ImageType.TRACK, resolvedTrackId)
        if (own is ImageResolution.Url) return own
        if (own is ImageResolution.Error) best = own
    }
    return best
}

/** Resuelve la imagen de un artista por su nombre usando el detalle de Maloja. */
suspend fun resolveArtistCoverArt(
    artist: String,
    repository: ViewerRepository,
    imageRepository: ViewerImageRepository,
): ImageResolution {
    val name = artist.trim()
    if (name.isEmpty()) return ImageResolution.Placeholder
    val id = try {
        when (
            val result = repository.artistDetail(
                artist = name,
                forceRefresh = false,
            )
        ) {
            is ViewerResult.Success -> result.data.id
            is ViewerResult.Failure -> result.cachedData?.id
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }?.takeIf { it > 0L } ?: return ImageResolution.Placeholder
    return imageRepository.resolve(ImageType.ARTIST, id)
}
