package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.viewer.EntityFilter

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

/** Chip de filtro activo con X para quitar; se muestra dentro del buscador. */
@Composable
fun ActiveFilterChip(
    filter: EntityFilter,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    InputChip(
        selected = false,
        onClick = { onClear?.invoke() },
        label = {
            Text(
                text = entityFilterDescription(filter),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingIcon = if (onClear != null) {
            {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.history_filter_clear),
                )
            }
        } else {
            null
        },
        modifier = modifier.widthIn(max = 280.dp),
    )
}

/**
 * Buscador de entidad compartido por Historial y Charts:
 * - Con filtro activo, el filtro se muestra como InputChip dentro del campo.
 * - Sin filtro, escribe para pedir sugerencias al endpoint `/search` y elige una para
 *   aplicar el mismo filtro de entidad que abriría una ficha.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: EntityFilter?,
    onClearFilter: () -> Unit,
    onSelectSuggestion: (EntityFilter) -> Unit,
    searchSection: ViewerSection<SearchResponse>?,
    placeholder: String,
    modifier: Modifier = Modifier,
    includeTrackSuggestions: Boolean = true,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (filter != null) {
            OutlinedTextField(
                value = "",
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                leadingIcon = {
                    ActiveFilterChip(filter = filter, onClear = onClearFilter)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(placeholder) },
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
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isNotBlank()) {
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
                                entries = suggestions.map { suggestion ->
                                    val icon = when (suggestion.kind) {
                                        SearchSuggestionKind.ARTIST -> Icons.Filled.Person
                                        SearchSuggestionKind.TRACK -> Icons.Filled.MusicNote
                                        SearchSuggestionKind.ALBUM -> Icons.Filled.Album
                                    }
                                    ListGroupEntry(
                                        icon = icon,
                                        title = suggestion.title,
                                        summary = suggestion.subtitle,
                                        onClick = {
                                            onSelectSuggestion(suggestion.filter)
                                        },
                                    )
                                },
                            )
                        }
                    }

                    section != null && section.error != null && onRetry != null -> {
                        Text(
                            text = stringResource(R.string.state_error_network_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
