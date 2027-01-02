package dev.elogisss.majoscrobbler.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution

enum class SearchSuggestionKind {
    ARTIST,
    TRACK,
    ALBUM,
}

data class SearchSuggestion(
    val filter: EntityFilter,
    val title: String,
    val subtitle: String?,
    val kind: SearchSuggestionKind,
    val image: String? = null,
)

/** Convierte la respuesta de `/search` en sugerencias aplicables como filtro de entidad. */
fun SearchResponse.toFilterSuggestions(
    includeTracks: Boolean = true,
    maxPerKind: Int = 2,
): List<SearchSuggestion> {
    val artists = artists.map { result ->
        SearchSuggestion(
            filter = EntityFilter.Artist(result.artist),
            title = result.artist.ifBlank { "—" },
            subtitle = null,
            kind = SearchSuggestionKind.ARTIST,
            image = result.image,
        )
    }.take(maxPerKind)
    val tracks = if (includeTracks) {
        tracks.map { result ->
            SearchSuggestion(
                filter = EntityFilter.Track(
                    artists = result.track.artists,
                    title = result.track.title,
                ),
                title = result.track.title.ifBlank { "—" },
                subtitle = result.track.artists.joinToString(", ").takeIf { it.isNotBlank() },
                kind = SearchSuggestionKind.TRACK,
                image = result.image,
            )
        }.take(maxPerKind)
    } else {
        emptyList()
    }
    val albums = albums.map { result ->
        SearchSuggestion(
            filter = EntityFilter.Album(
                artists = result.album.artists,
                title = result.album.albumtitle,
            ),
            title = result.album.albumtitle.ifBlank { "—" },
            subtitle = (result.album.displayArtist?.takeIf { it.isNotBlank() }
                ?: result.album.artists.joinToString(", ")).takeIf { it.isNotBlank() },
            kind = SearchSuggestionKind.ALBUM,
            image = result.image,
        )
    }.take(maxPerKind)
    val interleaved = buildList {
        for (index in 0 until maxPerKind) {
            artists.getOrNull(index)?.let(::add)
            tracks.getOrNull(index)?.let(::add)
            albums.getOrNull(index)?.let(::add)
        }
    }
    return interleaved
}

@Composable
fun entityFilterDescription(filter: EntityFilter): String = when (filter) {
    is EntityFilter.Artist -> stringResource(R.string.charts_filter_artist, filter.name)
    is EntityFilter.Track -> stringResource(
        R.string.charts_filter_track,
        filter.artists.joinToString(", "),
        filter.title,
    )

    is EntityFilter.Album -> stringResource(
        R.string.charts_filter_album,
        filter.artists.joinToString(", "),
        filter.title,
    )
}

/** Chip de filtro activo: sin onClear es solo informativo; con onClear solo la X borra. */
@Composable
fun ActiveFilterChip(
    filter: EntityFilter,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.widthIn(max = 280.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(32.dp),
        ) {
            Text(
                text = entityFilterDescription(filter),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 12.dp, end = if (onClear == null) 12.dp else 0.dp),
            )
            if (onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.history_filter_clear),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Barra tonal de ancho completo para el filtro activo, con su botón de quitar. */
@Composable
fun ActiveFilterBar(
    filter: EntityFilter,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = entityFilterDescription(filter),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.history_filter_clear),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Campo de búsqueda común para Historial, Charts, Búsqueda global y Scrobble manual. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    filter: EntityFilter? = null,
    onClearFilter: (() -> Unit)? = null,
    label: String? = null,
    onSearch: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    if (filter != null) {
        ActiveFilterBar(
            filter = filter,
            onClear = onClearFilter,
            modifier = modifier,
        )
    } else {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder) },
            label = label?.let { { Text(it) } },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.history_filter_clear),
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                    onSearch?.invoke()
                },
            ),
            modifier = modifier.fillMaxWidth(),
        )
    }
}

/**
 * Buscador de entidad compartido por Historial y Charts:
 * - Con filtro activo, se muestra una barra tonal de ancho completo con su X para quitarlo.
 * - Opcionalmente, al escribir pide sugerencias al endpoint `/search` y elige una para
 *   aplicar el mismo filtro de entidad que abriría una ficha.
 * - Las sugerencias se animan con motionScheme, Atrás las cierra primero y la X limpia el texto.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FilterSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: EntityFilter?,
    onClearFilter: (() -> Unit)?,
    onSelectSuggestion: (EntityFilter) -> Unit,
    searchSection: ViewerSection<SearchResponse>?,
    placeholder: String,
    modifier: Modifier = Modifier,
    includeTrackSuggestions: Boolean = true,
    showSuggestions: Boolean = true,
    suggestionImages: Map<ImageReference, ImageResolution> = emptyMap(),
    onRetry: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val bringIntoView = remember { BringIntoViewRequester() }
    var suggestionsDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(query) {
        suggestionsDismissed = false
    }
    val suggestionsVisible = showSuggestions && filter == null && query.isNotBlank() &&
        !suggestionsDismissed
    BackHandler(enabled = suggestionsVisible) {
        suggestionsDismissed = true
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(suggestionsVisible, query) {
        if (suggestionsVisible) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (filter != null) {
            ActiveFilterBar(filter = filter, onClear = onClearFilter)
        }
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = placeholder,
            filter = null,
            onSearch = onRetry,
            modifier = Modifier.onFocusChanged { focusState ->
                if (focusState.isFocused) suggestionsDismissed = false
            },
        )
        AnimatedVisibility(
            visible = suggestionsVisible,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val section = searchSection
                when {
                    section != null && section.loading && section.data == null -> {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    section != null && section.data != null -> {
                        val suggestions = section.data.toFilterSuggestions(
                            includeTracks = includeTrackSuggestions,
                        )
                        if (suggestions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_empty_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp),
                            )
                        } else {
                            ListGroup(
                                entries = suggestions.mapIndexed { index, suggestion ->
                                    val icon = when (suggestion.kind) {
                                        SearchSuggestionKind.ARTIST -> Icons.Filled.Person
                                        SearchSuggestionKind.TRACK -> Icons.Filled.MusicNote
                                        SearchSuggestionKind.ALBUM -> Icons.Filled.Album
                                    }
                                    val imageRef = MalojaImages.parseImageReference(suggestion.image)
                                    val shape = when (suggestion.kind) {
                                        SearchSuggestionKind.ARTIST -> MaterialShapes.Cookie4Sided.toShape()
                                        SearchSuggestionKind.TRACK,
                                        SearchSuggestionKind.ALBUM -> MaterialShapes.Cookie9Sided.toShape()
                                    }
                                    ListGroupEntry(
                                        icon = if (imageRef == null) icon else null,
                                        title = suggestion.title,
                                        summary = suggestion.subtitle,
                                        badgeShape = badgeShapeFor(index),
                                        onClick = {
                                            suggestionsDismissed = true
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                            onSelectSuggestion(suggestion.filter)
                                        },
                                        leading = if (imageRef != null) {
                                            {
                                                EntityImageBadge(
                                                    resolution = suggestionImages[imageRef],
                                                    hasImageId = true,
                                                    contentDescription = suggestion.title,
                                                    shape = shape,
                                                    modifier = Modifier.size(44.dp),
                                                    loadingSize = 20.dp,
                                                    placeholder = {
                                                        Icon(
                                                            imageVector = icon,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                },
                            )
                        }
                    }

                    section != null && section.error != null && onRetry != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.state_error_network_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f).padding(start = 16.dp),
                            )
                            FilledTonalButton(
                                onClick = onRetry,
                                modifier = Modifier.height(ButtonDefaults.MinHeight),
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = ButtonDefaults.contentPaddingFor(
                                    ButtonDefaults.MinHeight,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.retry),
                                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
