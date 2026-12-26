package dev.elogisss.majoscrobbler.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.SearchAlbum
import dev.elogisss.majoscrobbler.maloja.SearchArtist
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SearchField
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ImageResolution

/**
 * Expressive plan (Búsqueda global):
 * - Formas: avatares de artistas con MaterialShapes.Cookie4Sided y portadas de canciones y
 *   álbumes con Cookie9Sided en EntityImageBadge; filas agrupadas con esquinas grandes solo en
 *   los extremos (ListGroup/ListRow) y tarjetas/estados del tema.
 * - Movimiento: estados de carga con LoadingIndicator y aparición de resultados con los estados
 *   del viewer; háptico no forzado y formas de iconos desde motionScheme cuando aplica.
 * - Componentes: PageHeader con volver, OutlinedTextField con icono de lupa, SectionLabel,
 *   ListGroup/ListRow, OfflineBanner, ViewerLoading, ViewerEmptyState y ViewerErrorState.
 * - Énfasis: título headlineMedium, etiquetas de sección en primary y agrupación por tipo de
 *   entidad (artistas, canciones, álbumes) con contraste tonal.
 * - Ajustes: roles de color, tipografía y formas del tema; fondo transparente, imePadding para el
 *   teclado y LocalBottomBarInset como padding inferior de la lista.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: SearchViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(enabled = state.query.isNotBlank()) {
        focusManager.clearFocus()
        keyboard?.hide()
        viewModel.onQueryChange("")
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = Color.Transparent,
    ) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "header") {
                    PageHeader(
                        title = stringResource(R.string.search_title),
                        onBack = onBack,
                    )
                }
                item(key = "query") {
                    SearchField(
                        query = state.query,
                        onQueryChange = viewModel::onQueryChange,
                        placeholder = stringResource(R.string.search_placeholder),
                        modifier = Modifier.fillMaxWidth(),
                        onSearch = {
                            if (state.query.isNotBlank()) viewModel.retry()
                        },
                    )
                }

                val section = state.section
                when (section) {
                    null -> item(key = "prompt") {
                        ViewerEmptyState(
                            title = stringResource(R.string.search_empty_prompt_title),
                        )
                    }

                    else -> {
                        val data = section.data
                        val sectionError = section.error
                        when {
                            section.loading && data == null -> item(key = "loading") {
                                ViewerLoading()
                            }

                            sectionError != null && data == null -> item(key = "error") {
                                ViewerErrorState(
                                    error = sectionError,
                                    onRetry = viewModel::retry,
                                    onOpenSettings = onOpenSettings,
                                )
                            }

                            data != null -> {
                                if (section.offline) {
                                    item(key = "offline") {
                                        OfflineBanner(onRetry = viewModel::retry)
                                    }
                                } else if (sectionError != null) {
                                    item(key = "offline_cached") {
                                        OfflineBanner(
                                            onRetry = viewModel::retry,
                                            notice = stringResource(R.string.state_error_cached_notice),
                                        )
                                    }
                                }
                                val isEmpty = data.artists.isEmpty() &&
                                    data.tracks.isEmpty() &&
                                    data.albums.isEmpty()
                                if (isEmpty) {
                                    item(key = "empty") {
                                        ViewerEmptyState(
                                            title = stringResource(R.string.search_empty_title),
                                        )
                                    }
                                } else {
                                    if (data.artists.isNotEmpty()) {
                                        item(key = "artists") {
                                            Box(
                                                modifier = Modifier.animateItem(
                                                    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                                    fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                ),
                                            ) {
                                            SearchSection(
                                                label = stringResource(R.string.search_section_artists),
                                            ) {
                                                ArtistsGroup(
                                                    artists = data.artists,
                                                    images = state.images,
                                                    onOpenArtist = { artist ->
                                                        focusManager.clearFocus()
                                                        keyboard?.hide()
                                                        onOpenArtist(artist)
                                                    },
                                                )
                                            }
                                            }
                                        }
                                    }
                                    if (data.tracks.isNotEmpty()) {
                                        item(key = "tracks") {
                                            Box(
                                                modifier = Modifier.animateItem(
                                                    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                                    fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                ),
                                            ) {
                                            SearchSection(
                                                label = stringResource(R.string.search_section_tracks),
                                            ) {
                                                TracksGroup(
                                                    tracks = data.tracks,
                                                    images = state.images,
                                                    onOpenTrack = { artists, title ->
                                                        focusManager.clearFocus()
                                                        keyboard?.hide()
                                                        onOpenTrack(artists, title)
                                                    },
                                                )
                                            }
                                            }
                                        }
                                    }
                                    if (data.albums.isNotEmpty()) {
                                        item(key = "albums") {
                                            Box(
                                                modifier = Modifier.animateItem(
                                                    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                                    fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                ),
                                            ) {
                                            SearchSection(
                                                label = stringResource(R.string.search_section_albums),
                                            ) {
                                                AlbumsGroup(
                                                    albums = data.albums,
                                                    images = state.images,
                                                    onOpenAlbum = { artists, title ->
                                                        focusManager.clearFocus()
                                                        keyboard?.hide()
                                                        onOpenAlbum(artists, title)
                                                    },
                                                )
                                            }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> item(key = "empty_prompt") {
                                ViewerEmptyState(
                                    title = stringResource(R.string.search_empty_prompt_title),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSection(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionLabel(label)
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistsGroup(
    artists: List<SearchArtist>,
    images: Map<ImageReference, ImageResolution>,
    onOpenArtist: (String) -> Unit,
) {
    val shape = MaterialShapes.Cookie4Sided.toShape()
    val entries = artists.map { artist ->
        val imageRef = MalojaImages.parseImageReference(artist.image)
        ListGroupEntry(
            icon = null,
            title = artist.artist.ifBlank { "—" },
            onClick = { onOpenArtist(artist.artist) },
            leading = {
                EntityImageBadge(
                    resolution = imageRef?.let { images[it] },
                    hasImageId = imageRef != null,
                    contentDescription = artist.artist,
                    shape = shape,
                    modifier = Modifier.size(44.dp),
                    loadingSize = 20.dp,
                    placeholder = { InitialBadge(text = artist.artist) },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TracksGroup(
    tracks: List<SearchTrack>,
    images: Map<ImageReference, ImageResolution>,
    onOpenTrack: (List<String>, String) -> Unit,
) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    val entries = tracks.map { result ->
        val track = result.track
        val artists = track.artists.joinToString(", ")
        val imageRef = MalojaImages.parseImageReference(result.image)
        ListGroupEntry(
            icon = null,
            title = track.title.ifBlank { "—" },
            summary = artists.takeIf { it.isNotBlank() },
            onClick = { onOpenTrack(track.artists, track.title) },
            leading = {
                EntityImageBadge(
                    resolution = imageRef?.let { images[it] },
                    hasImageId = imageRef != null,
                    contentDescription = track.title,
                    shape = shape,
                    modifier = Modifier.size(44.dp),
                    loadingSize = 20.dp,
                    placeholder = {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumsGroup(
    albums: List<SearchAlbum>,
    images: Map<ImageReference, ImageResolution>,
    onOpenAlbum: (List<String>, String) -> Unit,
) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    val entries = albums.map { result ->
        val album = result.album
        val artists = album.displayArtist?.takeIf { it.isNotBlank() }
            ?: album.artists.joinToString(", ")
        val imageRef = MalojaImages.parseImageReference(result.image)
        ListGroupEntry(
            icon = null,
            title = album.albumtitle.ifBlank { "—" },
            summary = artists.takeIf { it.isNotBlank() },
            onClick = { onOpenAlbum(album.artists, album.albumtitle) },
            leading = {
                EntityImageBadge(
                    resolution = imageRef?.let { images[it] },
                    hasImageId = imageRef != null,
                    contentDescription = album.albumtitle,
                    shape = shape,
                    modifier = Modifier.size(44.dp),
                    loadingSize = 20.dp,
                    placeholder = {
                        Icon(
                            imageVector = Icons.Filled.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@Composable
private fun InitialBadge(text: String) {
    Text(
        text = text.trim().firstOrNull()?.uppercase() ?: "?",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}
