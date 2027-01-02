package dev.elogisss.majoscrobbler.ui.search

import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** Petición de imagen para una sugerencia de filtro del buscador. */
internal data class SuggestionImageRequest(
    val ref: ImageReference,
    val albumArtists: List<String>,
    val albumTitle: String,
    val albumFirst: Boolean,
)

/** Convierte las rutas `/image?...` de `/search` en peticiones de imagen resueltas. */
internal fun buildSuggestionImageRequests(
    data: SearchResponse,
    includeTracks: Boolean = true,
): List<SuggestionImageRequest> = buildList {
    data.artists.take(2).forEach { artist ->
        MalojaImages.parseImageReference(artist.image)?.let { ref ->
            add(
                SuggestionImageRequest(
                    ref = ref,
                    albumArtists = emptyList(),
                    albumTitle = "",
                    albumFirst = false,
                ),
            )
        }
    }
    if (includeTracks) {
        data.tracks.take(2).forEach { result ->
            val track = result.track
            val album = track.album
            MalojaImages.parseImageReference(result.image)?.let { ref ->
                add(
                    SuggestionImageRequest(
                        ref = ref,
                        albumArtists = album?.artists.orEmpty().ifEmpty { track.artists },
                        albumTitle = album?.albumtitle.orEmpty(),
                        albumFirst = true,
                    ),
                )
            }
        }
    }
    data.albums.take(2).forEach { result ->
        val album = result.album
        MalojaImages.parseImageReference(result.image)?.let { ref ->
            add(
                SuggestionImageRequest(
                    ref = ref,
                    albumArtists = album.artists,
                    albumTitle = album.albumtitle,
                    albumFirst = false,
                ),
            )
        }
    }
}.distinctBy { it.ref }

internal suspend fun resolveSuggestionImage(
    request: SuggestionImageRequest,
    resolveImage: suspend (ImageType, Long) -> ImageResolution,
    loadAlbumCover: suspend (List<String>, String) -> ImageResolution?,
): ImageResolution {
    val hasAlbum = request.albumArtists.any { it.isNotBlank() } && request.albumTitle.isNotBlank()
    val albumCover = if (hasAlbum) {
        withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
            try {
                loadAlbumCover(request.albumArtists, request.albumTitle)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    } else {
        null
    }
    if (request.albumFirst && albumCover is ImageResolution.Url) return albumCover
    val own = try {
        resolveImage(request.ref.type, request.ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ImageResolution.Error
    }
    if (own is ImageResolution.Url) return own
    if (!request.albumFirst && albumCover is ImageResolution.Url) return albumCover
    return own
}
