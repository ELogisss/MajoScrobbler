package dev.elogisss.majoscrobbler.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.ui.viewer.formatScrobbleTime
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.random.Random

/**
 * Expressive plan (Inicio):
 * - Formas: BrandMark en la cabecera, insignia de cola con MaterialShapes.Cookie9Sided,
 *   tarjetas tonales del tema, avatares de artistas Cookie4Sided y barras onduladas con extremos redondeados.
 * - Movimiento: onda animada de LinearWavyProgressIndicator (velocidad 0 si el sistema quita
 *   animaciones), PathPullToRefreshBox y háptico al terminar.
 * - Componentes: PageHeader, tarjeta tonal compacta clicable con FilledTonalButton shapes(),
 *   ToggleButton conectado para Pulse, ListGroup/ListRow, LinearWavyProgressIndicator, LoadingIndicator y EntityImageBadge.
 * - Énfasis: logo teñido, contador de cola en headlineSmall sobre insignia primary, resumen
 *   pendiente/fallido; Pulse en filas periodo/barra/contador proporcional al máximo con split primary/tertiary.
 * - Ajustes: colores, tipografía y formas del tema; BrandMark usa primary y sigue el color dinámico.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenPending: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val haptics = rememberAppHaptics()
    val configuration = LocalConfiguration.current
    val deviceLocale = remember(configuration) {
        configuration.locales[0]?.let { Locale.forLanguageTag(it.toLanguageTag()) } ?: Locale.getDefault()
    }
    val hemisphere = remember(deviceLocale) { deviceHemisphere(deviceLocale) }
    val today = LocalDate.now()
    val dayPart = dayPartFor(LocalTime.now())
    // Cada apertura de la app parte de una rotación distinta; recargar Inicio también avanza
    // una posición para que el encabezado no repita siempre el mismo mensaje.
    var greetingRotation by rememberSaveable { mutableIntStateOf(Random.nextInt(997)) }
    val greeting = remember(today, dayPart, hemisphere, greetingRotation) {
        selectHomeGreeting(today, when (dayPart) {
            DayPart.MADRUGADA -> LocalTime.of(3, 0)
            DayPart.MANANA -> LocalTime.of(9, 0)
            DayPart.MEDIODIA -> LocalTime.of(13, 0)
            DayPart.TARDE -> LocalTime.of(18, 0)
            DayPart.NOCHE -> LocalTime.of(22, 0)
        }, hemisphere, rotation = greetingRotation)
    }
    var refreshFromPull by remember { mutableStateOf(false) }
    var refreshFromUser by remember { mutableStateOf(false) }
    val startRefresh: (Boolean) -> Unit = { pull ->
        greetingRotation += 1
        refreshFromPull = pull
        refreshFromUser = true
        viewModel.refresh()
    }
    LaunchedEffect(state.refreshing) {
        if (!state.refreshing && refreshFromUser) {
            haptics.light()
            refreshFromUser = false
            refreshFromPull = false
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        PathPullToRefreshBox(
            isRefreshing = state.refreshing && refreshFromPull,
            onRefresh = { startRefresh(true) },
            modifier = Modifier.fillMaxSize(),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PageHeader(
                title = greeting,
                leading = { BrandMark(size = 44.dp) },
                onRefresh = { startRefresh(false) },
                refreshing = state.refreshing && refreshFromUser && !refreshFromPull,
                titleStyle = MaterialTheme.typography.titleLarge,
                titleMaxLines = 2,
            )

            if (state.anyOffline) {
                OfflineBanner(onRetry = { startRefresh(false) })
            } else if (state.hasCachedError) {
                OfflineBanner(
                    onRetry = { startRefresh(false) },
                    notice = stringResource(R.string.state_error_cached_notice),
                )
            }

            if (state.showAuthWarning) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = stringResource(R.string.home_auth_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (state.showProxyAuthWarning) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = stringResource(R.string.home_proxy_auth_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (state.pendingCountLoaded && state.queueCount > 0) {
                val queueShape = MaterialShapes.Cookie9Sided.toShape()
                val pendingSummary = if (state.pendingCount > 0) {
                    pluralStringResource(
                        R.plurals.home_queue_pending,
                        state.pendingCount,
                        state.pendingCount,
                    )
                } else {
                    null
                }
                val failedSummary = if (state.failedCount > 0) {
                    pluralStringResource(
                        R.plurals.home_queue_failed,
                        state.failedCount,
                        state.failedCount,
                    )
                } else {
                    null
                }
                val queueSummary = listOfNotNull(pendingSummary, failedSummary).joinToString(" · ")
                Surface(
                    onClick = onOpenPending,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(MaterialTheme.colorScheme.primary, queueShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = state.queueCount.toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_pending_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = queueSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenPending,
                            modifier = Modifier.height(ButtonDefaults.ExtraSmallContainerHeight),
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.ExtraSmallContainerHeight,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.home_open_pending),
                                style = ButtonDefaults.textStyleFor(
                                    ButtonDefaults.ExtraSmallContainerHeight,
                                ),
                            )
                        }
                    }
                }
            }

            when {
                !state.hasAnyData && state.anyLoading -> {
                    ViewerLoading()
                }

                !state.hasAnyData && state.firstError != null -> {
                    ViewerErrorState(
                        error = state.firstError ?: ViewerError.Network,
                        onRetry = { startRefresh(false) },
                        onOpenSettings = onOpenSettings,
                    )
                }

                else -> {
                    SectionLabel(stringResource(R.string.home_pulse_title))
                    TonalCard {
                        HomePulsePeriodSelector(
                            selected = state.pulsePeriod,
                            onSelect = viewModel::selectPulsePeriod,
                        )
                    }
                    when {
                        state.pulse.data != null && state.pulse.data!!.list.isNotEmpty() -> {
                            PulseCard(
                                points = state.pulse.data!!.list,
                                subtitle = stringResource(state.pulsePeriod.subtitleRes),
                            )
                        }

                        state.pulse.loading -> ViewerLoading()

                        state.pulse.error != null && state.pulse.data == null -> ViewerErrorState(
                            error = state.pulse.error ?: ViewerError.Network,
                            onRetry = { startRefresh(false) },
                            onOpenSettings = onOpenSettings,
                        )

                        state.pulse.data != null -> ViewerEmptyState(
                            title = stringResource(R.string.home_pulse_title),
                            message = stringResource(R.string.home_pulse_empty),
                        )
                    }

                    SectionLabel(stringResource(R.string.home_top_title))
                    when {
                        state.topArtists.data != null && state.topArtists.data!!.list.isNotEmpty() -> {
                            TopArtistsCard(
                                artists = state.topArtists.data!!.list.take(5),
                                images = state.topArtistImages,
                                onOpenArtist = onOpenArtist,
                                onRetryArtistImage = viewModel::retryArtistImage,
                            )
                        }

                        state.topArtists.loading -> ViewerLoading()

                        state.topArtists.error != null && state.topArtists.data == null -> ViewerErrorState(
                            error = state.topArtists.error ?: ViewerError.Network,
                            onRetry = { startRefresh(false) },
                            onOpenSettings = onOpenSettings,
                        )

                        state.topArtists.data != null -> ViewerEmptyState(
                            title = stringResource(R.string.home_top_title),
                            message = stringResource(R.string.home_top_empty),
                        )
                    }

                    SectionLabel(stringResource(R.string.home_recent_title))
                    when {
                        state.recentScrobbles.data != null &&
                            state.recentScrobbles.data!!.list.isNotEmpty() -> {
                            RecentScrobblesCard(
                                scrobbles = state.recentScrobbles.data!!.list.take(5),
                                onOpenTrack = onOpenTrack,
                            )
                        }

                        state.recentScrobbles.loading -> ViewerLoading()

                        state.recentScrobbles.error != null && state.recentScrobbles.data == null -> ViewerErrorState(
                            error = state.recentScrobbles.error ?: ViewerError.Network,
                            onRetry = { startRefresh(false) },
                            onOpenSettings = onOpenSettings,
                        )

                        state.recentScrobbles.data != null -> ViewerEmptyState(
                            title = stringResource(R.string.home_recent_title),
                            message = stringResource(R.string.home_recent_empty),
                        )
                    }
                }
            }
        }
        }
    
        }}
}

@Composable
private fun HomePulsePeriodSelector(
    selected: HomePulsePeriod,
    onSelect: (HomePulsePeriod) -> Unit,
) {
    PeriodDropdown(
        options = HomePulsePeriod.entries.map { period ->
            PeriodOption(
                value = period,
                label = stringResource(period.labelRes),
                icon = when (period) {
                    HomePulsePeriod.DAY -> Icons.Filled.Today
                    HomePulsePeriod.WEEK -> Icons.Filled.ViewWeek
                    HomePulsePeriod.MONTH -> Icons.Filled.CalendarMonth
                    HomePulsePeriod.YEAR -> Icons.Filled.DateRange
                },
            )
        },
        selected = selected,
        onSelect = onSelect,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PulseCard(
    points: List<PulsePoint>,
    subtitle: String,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val countColor = MaterialTheme.colorScheme.onSurface
    val maxValue = points.maxOfOrNull { it.scrobbles }?.coerceAtLeast(1) ?: 1
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    val waveSpeed = if (animationsEnabled) wavelength else 0.dp
    val configuration = LocalConfiguration.current
    // La app solo incluye textos en español (values por defecto); el formato de fecha sigue
    // ese idioma aunque el dispositivo tenga otro locale.
    val appLocale = remember(configuration) {
        val deviceLocale = configuration.locales[0]?.toLanguageTag().orEmpty()
        if (deviceLocale.startsWith("es")) Locale.forLanguageTag(deviceLocale) else Locale.forLanguageTag("es")
    }
    val labels = remember(points, appLocale) {
        points.map { point -> formatPulseRangeLabel(point.range, appLocale) }
    }
    val summary = subtitle + ": " +
        points.zip(labels).joinToString(", ") { (point, label) -> "$label: ${point.scrobbles}" }

    TonalCard {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = summary },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            points.forEachIndexed { index, point ->
                val totalFraction = (point.scrobbles.toFloat() / maxValue.toFloat())
                    .coerceIn(0f, 1f)
                val realFraction = if (point.scrobbles > 0) {
                    (point.realScrobbles.toFloat() / maxValue.toFloat())
                        .coerceIn(0f, totalFraction)
                } else {
                    0f
                }
                PulseRow(
                    label = labels[index],
                    scrobbles = point.scrobbles,
                    totalFraction = totalFraction,
                    realFraction = realFraction,
                    waveSpeed = waveSpeed,
                    primary = primary,
                    tertiary = tertiary,
                    track = track,
                    countColor = countColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PulseRow(
    label: String,
    scrobbles: Int,
    totalFraction: Float,
    realFraction: Float,
    waveSpeed: Dp,
    primary: Color,
    tertiary: Color,
    track: Color,
    countColor: Color,
) {
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.28f),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            // La capa terciaria marca el total (reales + extra); la primaria se superpone
            // solo sobre la parte real. Ambas comparten onda y amplitud, incluso al 100 %.
            LinearWavyProgressIndicator(
                progress = { totalFraction },
                modifier = Modifier.fillMaxWidth(),
                color = tertiary,
                trackColor = track,
                amplitude = { 1f },
                wavelength = wavelength,
                waveSpeed = waveSpeed,
                stopSize = 0.dp,
            )
            LinearWavyProgressIndicator(
                progress = { realFraction },
                modifier = Modifier.fillMaxWidth(),
                color = primary,
                trackColor = Color.Transparent,
                amplitude = { 1f },
                wavelength = wavelength,
                waveSpeed = waveSpeed,
                stopSize = 0.dp,
            )
        }
        Text(
            text = scrobbles.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = countColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 40.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopArtistsCard(
    artists: List<ChartArtist>,
    images: Map<Long, ImageResolution>,
    onOpenArtist: (String) -> Unit,
    onRetryArtistImage: (Long) -> Unit,
) {
    val entries = artists.map { artist ->
        val image = artist.artistId?.let { images[it] }
        ListGroupEntry(
            icon = null,
            title = artist.artist,
            summary = stringResource(
                R.string.home_artist_rank_summary,
                artist.rank,
                stringResource(R.string.charts_scrobbles, artist.scrobbles),
            ),
            onClick = { onOpenArtist(artist.artist) },
            leading = {
                TopArtistAvatar(
                    artist = artist,
                    image = image,
                    onRetry = { artist.artistId?.let(onRetryArtistImage) },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopArtistAvatar(
    artist: ChartArtist,
    image: ImageResolution?,
    onRetry: () -> Unit,
) {
    val badgeShape = MaterialShapes.Cookie4Sided.toShape()
    val hasImageId = artist.artistId?.let { it > 0L } ?: false
    EntityImageBadge(
        resolution = image,
        hasImageId = hasImageId,
        contentDescription = artist.artist,
        shape = badgeShape,
        modifier = Modifier.size(44.dp),
        loadingSize = 20.dp,
        placeholder = { ArtistInitial(name = artist.artist) },
        onRetry = onRetry,
    )
}

@Composable
private fun ArtistInitial(name: String) {
    Text(
        text = name.trim().firstOrNull()?.uppercase() ?: "?",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecentScrobblesCard(
    scrobbles: List<Scrobble>,
    onOpenTrack: (List<String>, String) -> Unit,
) {
    val entries = scrobbles.map { scrobble ->
        val artists = scrobble.track.artists.joinToString(", ")
        val album = scrobble.track.album?.albumtitle?.takeIf { it.isNotBlank() }
        val supporting = listOfNotNull(
            formatScrobbleTime(scrobble.time).takeIf { it.isNotBlank() },
            artists.takeIf { it.isNotBlank() },
            album,
        ).joinToString(" · ")
        ListGroupEntry(
            icon = Icons.Filled.PlayArrow,
            title = scrobble.track.title.ifBlank { "—" },
            summary = supporting.takeIf { it.isNotBlank() },
            onClick = { onOpenTrack(scrobble.track.artists, scrobble.track.title) },
        )
    }
    ListGroup(entries = entries)
}

