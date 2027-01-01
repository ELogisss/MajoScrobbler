package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.Medals
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PulsePeriodRow
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressivePressScale
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.rememberMotionCrossfadeMillis
import dev.elogisss.majoscrobbler.ui.home.pulsePointHistoryRange
import dev.elogisss.majoscrobbler.ui.insights.InsightsRow
import dev.elogisss.majoscrobbler.ui.insights.RankTier
import dev.elogisss.majoscrobbler.ui.insights.pulseRows
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.OverlayUpdatingIndicator
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSectionPlaceholder
import dev.elogisss.majoscrobbler.ui.viewer.formatScrobbleTime
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError

/**
 * Cabecera de las fichas de detalle: delega en [PageHeader] para compartir el botón de volver
 * en círculo tonal y el refresco con `LoadingIndicator` del resto de pantallas.
 */
@Composable
fun DetailHeader(
    title: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    refreshEnabled: Boolean = true,
) {
    PageHeader(
        title = title,
        onBack = onBack,
        onRefresh = onRefresh,
        refreshing = refreshing,
        refreshEnabled = refreshEnabled,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerEntityImage(
    image: DetailImageState,
    contentDescription: String,
    placeholderIcon: ImageVector,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    val contentAlpha by animateFloatAsState(
        targetValue = if (image is DetailImageState.Url) 1f else 0.85f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "detailImageAlpha",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .alpha(contentAlpha),
        contentAlignment = Alignment.Center,
    ) {
        when (image) {
            DetailImageState.Loading -> {
                Icon(
                    imageVector = placeholderIcon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(56.dp),
                )
            }

            DetailImageState.Placeholder -> {
                Icon(
                    imageVector = placeholderIcon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(56.dp),
                )
            }

            DetailImageState.Error -> {
                DetailImageError(
                    placeholderIcon = placeholderIcon,
                    contentDescription = contentDescription,
                    onRetry = onRetry,
                )
            }

            is DetailImageState.Url -> {
                val context = androidx.compose.ui.platform.LocalContext.current
                val crossfadeMillis = rememberMotionCrossfadeMillis()
                val request = coil.request.ImageRequest.Builder(context)
                    .data(image.url)
                    .memoryCacheKey("${image.url}#${image.cacheTag}")
                    .diskCacheKey("${image.url}#${image.cacheTag}")
                    .crossfade(crossfadeMillis)
                    .build()
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {
                        if (image.fromCache) {
                            Icon(
                                imageVector = placeholderIcon,
                                contentDescription = contentDescription,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(56.dp),
                            )
                        } else {
                            LoadingIndicator(
                                modifier = Modifier.size(48.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    error = {
                        DetailImageError(
                            placeholderIcon = placeholderIcon,
                            contentDescription = contentDescription,
                            onRetry = onRetry,
                        )
                    },
                    success = { SubcomposeAsyncImageContent() },
                )
            }
        }
    }
}

@Composable
private fun DetailImageError(
    placeholderIcon: ImageVector,
    contentDescription: String,
    onRetry: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = placeholderIcon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(44.dp),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.retry),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
fun DetailStats(
    scrobbles: Int,
    position: Int?,
    topweeks: Int,
    medals: Medals,
    modifier: Modifier = Modifier,
    onScrobblesClick: (() -> Unit)? = null,
    onPositionClick: (() -> Unit)? = null,
    onTopWeeksClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionLabel(stringResource(R.string.detail_stats_section))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard(
                label = stringResource(R.string.detail_scrobbles),
                value = scrobbles.toString(),
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
                onClick = onScrobblesClick,
            )
            StatCard(
                label = stringResource(R.string.detail_position),
                value = position?.let {
                    stringResource(R.string.detail_position_value, it)
                } ?: stringResource(R.string.detail_position_none),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
                onClick = onPositionClick,
            )
        }
        StatCard(
            label = stringResource(R.string.detail_topweeks),
            value = topweeks.toString(),
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
            onClick = onTopWeeksClick,
        )
        val gold = medals.gold.size
        val silver = medals.silver.size
        val bronze = medals.bronze.size
        if (gold + silver + bronze > 0) {
            SectionLabel(stringResource(R.string.detail_medals))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MedalChip(stringResource(R.string.detail_medal_gold, gold), Modifier.weight(1f))
                MedalChip(stringResource(R.string.detail_medal_silver, silver), Modifier.weight(1f))
                MedalChip(stringResource(R.string.detail_medal_bronze, bronze), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = container,
            contentColor = content,
        ) {
            body()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.extraLarge,
            color = container,
        ) {
            body()
        }
    }
}

@Composable
private fun MedalChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun DetailEntityText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Cabecera de sección extra de una ficha: etiqueta en primary y acción opcional de abrir con
 * IconButton de chevron y descripción accesible. [flushStart] evita doble sangría dentro de cards.
 */
@Composable
fun DetailSectionHeader(
    title: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    flushStart: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionLabel(
            text = title,
            modifier = Modifier.weight(1f),
            startPadding = if (flushStart) 0.dp else 16.dp,
        )
        if (onClick != null) {
            val openDescription = stringResource(R.string.detail_section_open_named, title)
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = openDescription },
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/** Estados loading/empty/error/offline aislados para una sección extra de ficha. */
@Composable
fun <T> DetailSectionViewer(
    section: ViewerSection<T>,
    emptyTitle: String,
    emptyMessage: String?,
    onRetry: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    isEmpty: (T) -> Boolean,
    modifier: Modifier = Modifier,
    placeholderHeight: androidx.compose.ui.unit.Dp = 160.dp,
    content: @Composable (T) -> Unit,
) {
    val data = section.data
    when {
        data != null && !isEmpty(data) -> content(data)
        section.error != null -> ViewerErrorState(
            error = section.error ?: ViewerError.Network,
            onRetry = onRetry,
            onOpenSettings = onOpenSettings,
        )
        section.loading -> ViewerSectionPlaceholder(
            modifier = modifier,
            height = placeholderHeight,
        )
        else -> ViewerEmptyState(title = emptyTitle, message = emptyMessage)
    }
}

/**
 * Expressive plan (secciones extra de fichas):
 * - Formas: portadas con MaterialShapes.Cookie9Sided mediante EntityImageBadge; filas unidas con
 *   listGroupShape y tarjetas TonalCard; selector de periodo como OptionToggleGroup conectado.
 * - Movimiento: LinearWavyProgressIndicator animada con el motionScheme y velocidad nula si el
 *   sistema quita animaciones; EntityImageBadge usa LoadingIndicator en carga.
 * - Componentes: DetailSectionHeader, TonalCard, OptionToggleGroup, ListGroup/ListRow,
 *   EntityImageBadge, botones de texto de 48dp y estados del viewer.
 * - Énfasis: títulos de sección en primary, conteos/rangos en titleLarge teñidos por rol o tier y
 *   etiquetas de periodo en labelMedium.
 * - Ajustes: solo tokens de color, tipografía y formas del tema; textos en strings.xml.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumShowcaseRow(
    albums: List<ChartAlbum>,
    onOpenAlbum: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier,
    images: Map<Long, ImageResolution> = emptyMap(),
    onRetryAlbumImage: (Long) -> Unit = {},
) {
    val coverShape = MaterialShapes.Cookie9Sided.toShape()
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val visible = albums.take(10)
        itemsIndexed(
            items = visible,
            key = { index, album ->
                "${album.albumId ?: album.album.albumtitle}:${album.rank}:$index"
            },
        ) { _, album ->
            val albumId = album.albumId?.takeIf { it > 0L }
            val title = album.album.albumtitle.ifBlank { "—" }
            val artists = album.album.artists.joinToString(", ")
            Surface(
                onClick = { onOpenAlbum(album.album.artists, album.album.albumtitle) },
                modifier = Modifier.width(156.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EntityImageBadge(
                        resolution = albumId?.let { images[it] },
                        hasImageId = albumId != null,
                        contentDescription = title,
                        shape = coverShape,
                        modifier = Modifier.size(132.dp),
                        loadingSize = 28.dp,
                        placeholder = {
                            Icon(
                                imageVector = Icons.Filled.Album,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(40.dp),
                            )
                        },
                        onRetry = albumId?.let { id -> { onRetryAlbumImage(id) } },
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = artists.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TopTracksRows(
    tracks: List<ChartTrack>,
    onOpenTrack: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier,
    images: Map<Long, ImageResolution> = emptyMap(),
    onRetryTrackImage: (Long) -> Unit = {},
    primaryArtist: String? = null,
    placeholderHeight: androidx.compose.ui.unit.Dp = 160.dp,
) {
    val visible = tracks.take(10)
    if (visible.isEmpty()) return
    val maxScrobbles = visible.maxOfOrNull { it.scrobbles }?.coerceAtLeast(1) ?: 1
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val waveSpeed = if (animationsEnabled) {
        WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    } else {
        0.dp
    }
    val coverShape = MaterialShapes.Cookie9Sided.toShape()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        visible.forEachIndexed { index, track ->
            val trackId = track.trackId?.takeIf { it > 0L }
            ListRow(
                icon = null,
                title = track.track.title.ifBlank { "—" },
                summary = trackArtistsSummary(track.track.artists, primaryArtist),
                shape = listGroupShape(index = index, count = visible.size),
                badgeShape = badgeShapeFor(index),
                tone = badgeToneFor(index),
                onClick = { onOpenTrack(track.track.artists, track.track.title) },
                leading = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (track.rank > 0) {
                                stringResource(R.string.charts_rank, track.rank)
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(32.dp),
                        )
                        EntityImageBadge(
                            resolution = trackId?.let { images[it] },
                            hasImageId = trackId != null,
                            contentDescription = track.track.title,
                            shape = coverShape,
                            modifier = Modifier.size(48.dp),
                            loadingSize = 20.dp,
                            placeholder = {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            },
                            onRetry = trackId?.let { id -> { onRetryTrackImage(id) } },
                        )
                    }
                },
                trailing = {
                    Text(
                        text = track.scrobbles.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                },
                extra = {
                    LinearWavyProgressIndicator(
                        progress = {
                            (track.scrobbles.toFloat() / maxScrobbles.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        waveSpeed = waveSpeed,
                    )
                },
            )
        }
    }
}

/** Bloque de artistas de una ficha: lista vertical en móvil y rejilla en pantallas anchas. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ArtistLinksSection(
    artists: List<String>,
    images: Map<String, ImageResolution>,
    onOpenArtist: (String) -> Unit,
    onRetryImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (artists.isEmpty()) return
    val avatarShape = MaterialShapes.Cookie4Sided.toShape()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        if (!wide) {
            ListGroup(
                entries = artists.mapIndexed { index, artist ->
                    ListGroupEntry(
                        icon = null,
                        title = artist,
                        onClick = { onOpenArtist(artist) },
                        badgeShape = avatarShape,
                        tone = badgeToneFor(index),
                        leading = {
                            ArtistAvatarBadge(
                                artist = artist,
                                resolution = images[artist],
                                shape = avatarShape,
                                onRetry = { onRetryImage(artist) },
                            )
                        },
                    )
                },
            )
        } else {
            val columns = if (maxWidth >= 760.dp) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                artists.chunked(columns).forEachIndexed { rowIndex, rowArtists ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        rowArtists.forEach { artist ->
                            ArtistGridTile(
                                artist = artist,
                                resolution = images[artist],
                                shape = MaterialTheme.shapes.large,
                                badgeShape = avatarShape,
                                onClick = { onOpenArtist(artist) },
                                onRetry = { onRetryImage(artist) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowArtists.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistAvatarBadge(
    artist: String,
    resolution: ImageResolution?,
    shape: androidx.compose.ui.graphics.Shape,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EntityImageBadge(
        resolution = resolution,
        hasImageId = true,
        contentDescription = artist,
        shape = shape,
        modifier = modifier.size(48.dp),
        placeholder = {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(24.dp),
            )
        },
        onRetry = onRetry,
    )
}

@Composable
private fun ArtistGridTile(
    artist: String,
    resolution: ImageResolution?,
    shape: androidx.compose.ui.graphics.Shape,
    badgeShape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 72.dp)
            .expressivePressScale(interactionSource),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArtistAvatarBadge(
                artist = artist,
                resolution = resolution,
                shape = badgeShape,
                onRetry = onRetry,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Artistas de una canción para el summary; en la ficha de artista solo colaboradores. */
internal fun trackArtistsSummary(
    artists: List<String>,
    primaryArtist: String?,
): String? = artists
    .filterNot { artist ->
        primaryArtist != null && artist.equals(primaryArtist, ignoreCase = true)
    }
    .joinToString(", ")
    .takeIf { it.isNotBlank() }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InsightsPair(
    pulseSection: ViewerSection<PulseResponse>,
    performanceSection: ViewerSection<PerformanceResponse>,
    period: DetailInsightsPeriod,
    onSelectPeriod: (DetailInsightsPeriod) -> Unit,
    onOpenPulse: () -> Unit,
    onOpenPerformance: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onOpenPulseRange: (HistoryRange) -> Unit = {},
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        val pulsePeriod = period.toHomePulsePeriod()
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PulsePeriodRow(
                selected = pulsePeriod,
                onSelect = { onSelectPeriod(it.toDetailInsightsPeriod()) },
                onOpen = onOpenPulse,
            )
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InsightsWidgetBlock(
                        title = stringResource(R.string.insights_title_pulse),
                        section = pulseSection,
                        isPerformance = false,
                        rowsFor = { response -> pulseRows(latestWidgetPoints(response.list)) },
                        pulsePointsFor = { response -> latestWidgetPoints(response.list) },
                        onPulsePointClick = { point ->
                            pulsePointHistoryRange(point.range, pulsePeriod)?.let(onOpenPulseRange)
                        },
                        onOpen = onOpenPulse,
                        onRetry = onRetry,
                        modifier = Modifier.weight(1f),
                    )
                    InsightsWidgetBlock(
                        title = stringResource(R.string.insights_title_performance),
                        section = performanceSection,
                        isPerformance = true,
                        rowsFor = { response -> performanceWidgetRows(response.list) },
                        onOpen = onOpenPerformance,
                        onRetry = onRetry,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                InsightsWidgetBlock(
                    title = stringResource(R.string.insights_title_pulse),
                    section = pulseSection,
                    isPerformance = false,
                    rowsFor = { response -> pulseRows(latestWidgetPoints(response.list)) },
                    pulsePointsFor = { response -> latestWidgetPoints(response.list) },
                    onPulsePointClick = { point ->
                        pulsePointHistoryRange(point.range, pulsePeriod)?.let(onOpenPulseRange)
                    },
                    onOpen = onOpenPulse,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
                InsightsWidgetBlock(
                    title = stringResource(R.string.insights_title_performance),
                    section = performanceSection,
                    isPerformance = true,
                    rowsFor = { response -> performanceWidgetRows(response.list) },
                    onOpen = onOpenPerformance,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> InsightsWidgetBlock(
    title: String,
    section: ViewerSection<T>,
    isPerformance: Boolean,
    rowsFor: (T) -> List<InsightsRow>,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    pulsePointsFor: ((T) -> List<PulsePoint>)? = null,
    onPulsePointClick: ((PulsePoint) -> Unit)? = null,
) {
    TonalCard(modifier = modifier) {
        DetailSectionHeader(title = title, onClick = onOpen, flushStart = true)
        val data = section.data
        Box(modifier = Modifier.fillMaxWidth()) {
            when {
                data != null -> {
                    val rows = rowsFor(data)
                    if (rows.isEmpty() && !section.loading) {
                        Text(
                            text = stringResource(R.string.detail_insights_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (rows.isNotEmpty()) {
                        val points = pulsePointsFor?.invoke(data).orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEachIndexed { index, row ->
                                val point = points.getOrNull(index)
                                val click = if (onPulsePointClick != null && point != null) {
                                    { onPulsePointClick(point) }
                                } else {
                                    null
                                }
                                if (click != null) {
                                    Surface(
                                        onClick = click,
                                        shape = MaterialTheme.shapes.medium,
                                        color = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            InsightsWidgetRow(
                                                row = row,
                                                isPerformance = isPerformance,
                                            )
                                        }
                                    }
                                } else {
                                    InsightsWidgetRow(row = row, isPerformance = isPerformance)
                                }
                            }
                        }
                    }
                }
                section.loading -> ViewerSectionPlaceholder(
                    modifier = Modifier.fillMaxWidth(),
                    height = 160.dp,
                )
                section.error != null -> ViewerErrorState(
                    error = section.error ?: ViewerError.Network,
                    onRetry = onRetry,
                )
                else -> Text(
                    text = stringResource(R.string.detail_insights_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OverlayUpdatingIndicator(
                visible = section.loading && data != null && !section.fromCache,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightsWidgetRow(
    row: InsightsRow,
    isPerformance: Boolean,
) {
    val tierColor = when (row.tier) {
        RankTier.GOLD -> MaterialTheme.colorScheme.primary
        RankTier.SILVER -> MaterialTheme.colorScheme.secondary
        RankTier.BRONZE -> MaterialTheme.colorScheme.tertiary
        RankTier.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tint = if (isPerformance) tierColor else MaterialTheme.colorScheme.primary
    val trailing = if (isPerformance) {
        row.rank?.let { stringResource(R.string.charts_rank, it) }
            ?: stringResource(R.string.insights_na)
    } else {
        row.count.toString()
    }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val waveSpeed = if (animationsEnabled) {
        WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    } else {
        0.dp
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = row.label.ifBlank { "—" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.32f),
        )
        LinearWavyProgressIndicator(
            progress = { row.barFraction.coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f),
            color = tint,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            waveSpeed = waveSpeed,
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.titleMedium,
            color = tint,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecentScrobblesSection(
    section: ViewerSection<ScrobblesResponse>,
    onOpenTrack: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier,
    images: Map<Track, ImageResolution> = emptyMap(),
    onOpenHistory: (() -> Unit)? = null,
    onRetry: () -> Unit = {},
    placeholderHeight: androidx.compose.ui.unit.Dp = 320.dp,
) {
    val coverShape = MaterialShapes.Cookie9Sided.toShape()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DetailSectionHeader(
            title = stringResource(R.string.detail_last_scrobbles),
            onClick = onOpenHistory,
        )
        DetailSectionViewer(
            section = section,
            emptyTitle = stringResource(R.string.detail_last_scrobbles),
            emptyMessage = stringResource(R.string.detail_last_scrobbles_empty),
            onRetry = onRetry,
            isEmpty = { it.list.isEmpty() },
            placeholderHeight = placeholderHeight,
        ) { data ->
            val entries = data.list.take(16).mapIndexed { index, scrobble ->
                val title = scrobble.track.title.ifBlank { "—" }
                val artists = scrobble.track.artists.joinToString(", ")
                val time = formatScrobbleTime(scrobble.time)
                val summary = listOf(time, artists)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                val image = images[scrobble.track]
                ListGroupEntry(
                    icon = null,
                    title = title,
                    summary = summary.takeIf { it.isNotBlank() },
                    onClick = { onOpenTrack(scrobble.track.artists, scrobble.track.title) },
                    leading = {
                        EntityImageBadge(
                            resolution = image,
                            hasImageId = image != null,
                            contentDescription = title,
                            shape = coverShape,
                            modifier = Modifier.size(48.dp),
                            placeholder = {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            },
                        )
                    },
                    badgeShape = coverShape,
                    tone = badgeToneFor(index),
                )
            }
            ListGroup(entries = entries)
        }
    }
}
