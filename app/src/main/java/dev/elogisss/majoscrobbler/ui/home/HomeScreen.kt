package dev.elogisss.majoscrobbler.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.HeaderIconAction
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.SearchHeaderAction
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.formatScrobbleTime
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.random.Random

/**
 * Expressive plan (Inicio):
 * - Formas: BrandMark en la cabecera, insignia de cola con MaterialShapes.Cookie9Sided,
 *   avatares de artistas Cookie4Sided y portadas de canciones/álbumes Cookie9Sided, tarjetas
 *   tonales del tema y barras onduladas con extremos redondeados.
 * - Movimiento: onda animada de LinearWavyProgressIndicator (velocidad 0 si el sistema quita
 *   animaciones), PathPullToRefreshBox, shapes() de botones al pulsar y háptico al terminar.
 * - Componentes: PageHeader, tarjeta tonal compacta clicable con FilledTonalButton shapes(),
 *   ToggleButton conectado para Pulse, PeriodDropdown para el Top, ListGroup/ListRow,
 *   LinearWavyProgressIndicator, LoadingIndicator, EntityImageBadge y chips de conteo con
 *   FilledTonalButton shapes().
 * - Énfasis: logo teñido, contador de cola en headlineSmall sobre insignia primary, resumen
 *   pendiente/fallido; Pulse en filas periodo/barra/contador proporcional al máximo con split
 *   primary/tertiary; contadores por periodo en titleMedium dentro de cada chip.
 * - Ajustes: colores, tipografía y formas del tema; BrandMark usa primary y sigue el color dinámico.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenPending: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit = { _, _ -> },
    onOpenPulse: (ReportStep) -> Unit = {},
    onOpenHistory: (HistoryFilterRequest) -> Unit = {},
    onOpenSearch: (() -> Unit)? = null,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val topPanelHeight = remember(density.fontScale) { homeTopPanelHeight(density.fontScale) }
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
    val refreshController = rememberUserRefreshController(isRefreshing = state.refreshing)
    val motionScheme = MaterialTheme.motionScheme
    val startRefresh: (Boolean) -> Unit = { pull ->
        greetingRotation += 1
        refreshController.start(pull)
        viewModel.refresh()
    }

    val searchAction: (@Composable () -> Unit)? = if (onOpenSearch != null) {
        { SearchHeaderAction(onClick = onOpenSearch) }
    } else {
        null
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        PathPullToRefreshBox(
            isRefreshing = state.refreshing && refreshController.fromPull,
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
                refreshing = state.refreshing && refreshController.headerRefreshing,
                actions = searchAction,
                titleStyle = MaterialTheme.typography.titleLarge,
                titleMaxLines = 2,
            )

            ExpressiveAnimatedVisibility(visible = state.anyOffline || state.hasCachedError) {
                if (state.anyOffline) {
                    OfflineBanner(onRetry = { startRefresh(false) })
                } else {
                    OfflineBanner(
                        onRetry = { startRefresh(false) },
                        notice = stringResource(R.string.state_error_cached_notice),
                    )
                }
            }

            ExpressiveAnimatedVisibility(visible = state.showAuthWarning) {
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

            ExpressiveAnimatedVisibility(visible = state.showProxyAuthWarning) {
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

            ExpressiveAnimatedVisibility(visible = state.pendingCountLoaded && state.queueCount > 0) {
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionLabel(stringResource(R.string.home_pulse_title))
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
                            selected = state.pulsePeriod,
                            onSelect = viewModel::selectPulsePeriod,
                            modifier = Modifier.weight(1f),
                            compact = true,
                            contentDescription = stringResource(R.string.home_pulse_title),
                        )
                        HeaderIconAction(
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.home_open_pulse),
                            onClick = { onOpenPulse(state.pulsePeriod.reportStep) },
                        )
                    }
                    HomeViewerSection(
                        section = state.pulse,
                        title = stringResource(R.string.home_pulse_title),
                        emptyMessage = stringResource(R.string.home_pulse_empty),
                        onRetry = viewModel::retryPulse,
                        onOpenSettings = onOpenSettings,
                        isEmpty = { it.list.isEmpty() },
                    ) { pulse ->
                        PulseCard(
                            points = pulse.list.takeLast(HomePulsePeriod.PULSE_PERIODS),
                            period = state.pulsePeriod,
                            onOpenHistory = { range ->
                                onOpenHistory(HistoryFilterRequest(range = range))
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionLabel(stringResource(R.string.home_top_title))
                        PeriodDropdown(
                            options = ChartPeriod.entries.map { period ->
                                PeriodOption(
                                    value = period,
                                    label = stringResource(period.labelRes()),
                                    icon = period.icon(),
                                )
                            },
                            selected = state.topPeriod,
                            onSelect = viewModel::selectTopPeriod,
                            modifier = Modifier.weight(1f),
                            compact = true,
                            contentDescription = stringResource(R.string.home_top_title),
                        )
                    }

                    OptionToggleGroup(
                        labels = HomeTopTab.entries.map { tab ->
                            stringResource(tab.labelRes)
                        },
                        icons = HomeTopTab.entries.map { it.icon },
                        selectedIndex = state.topTab.ordinal,
                        onSelect = { index ->
                            HomeTopTab.entries.getOrNull(index)?.let(viewModel::selectTopTab)
                        },
                    )

                    // Altura fija para las tres subpestañas: «Últimos scrobbles» no se mueve al
                    // cambiar entre artistas, canciones y álbumes.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(topPanelHeight),
                    ) {
                        AnimatedContent(
                            targetState = state.topTab,
                            transitionSpec = {
                                fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                                    fadeOut(motionScheme.defaultEffectsSpec())
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "homeTopTab",
                        ) { topTab ->
                            when (topTab) {
                                HomeTopTab.ARTISTS -> HomeTopSection(
                                    section = state.topArtists,
                                    title = stringResource(R.string.home_top_artists_title),
                                    emptyMessage = stringResource(R.string.home_top_empty),
                                    onRetry = viewModel::retryTop,
                                    onOpenSettings = onOpenSettings,
                                    isEmpty = { it.list.isEmpty() },
                                ) { data ->
                                    TopArtistsCard(
                                        artists = data.list.take(5),
                                        images = state.topArtistImages,
                                        onOpenArtist = onOpenArtist,
                                        onRetryArtistImage = viewModel::retryArtistImage,
                                    )
                                }

                                HomeTopTab.TRACKS -> HomeTopSection(
                                    section = state.topTracks,
                                    title = stringResource(R.string.home_top_tracks_title),
                                    emptyMessage = stringResource(R.string.home_top_tracks_empty),
                                    onRetry = viewModel::retryTop,
                                    onOpenSettings = onOpenSettings,
                                    isEmpty = { it.list.isEmpty() },
                                ) { data ->
                                    TopTracksCard(
                                        tracks = data.list.take(5),
                                        images = state.topTrackImages,
                                        onOpenTrack = onOpenTrack,
                                        onRetryTrackImage = viewModel::retryTrackImage,
                                    )
                                }

                                HomeTopTab.ALBUMS -> HomeTopSection(
                                    section = state.topAlbums,
                                    title = stringResource(R.string.home_top_albums_title),
                                    emptyMessage = stringResource(R.string.home_top_albums_empty),
                                    onRetry = viewModel::retryTop,
                                    onOpenSettings = onOpenSettings,
                                    isEmpty = { it.list.isEmpty() },
                                ) { data ->
                                    TopAlbumsCard(
                                        albums = data.list.take(5),
                                        images = state.topAlbumImages,
                                        onOpenAlbum = onOpenAlbum,
                                        onRetryAlbumImage = viewModel::retryAlbumImage,
                                    )
                                }
                            }
                        }
                    }

                    SectionLabel(stringResource(R.string.home_recent_title))
                    ScrobbleCountsCard(
                        counts = state.scrobbleCounts,
                        loading = state.countsLoading,
                        onOpenHistory = { period ->
                            onOpenHistory(
                                HistoryFilterRequest(
                                    range = HistoryRange.current(period, today),
                                ),
                            )
                        },
                    )
                    HomeViewerSection(
                        section = state.recentScrobbles,
                        title = stringResource(R.string.home_recent_title),
                        emptyMessage = stringResource(R.string.home_recent_empty),
                        onRetry = viewModel::retryRecent,
                        onOpenSettings = onOpenSettings,
                        isEmpty = { it.list.isEmpty() },
                    ) { data ->
                        RecentScrobblesCard(
                            scrobbles = data.list.take(ViewerRepository.HOME_SCROBBLES_LIMIT),
                            images = state.recentImages,
                            onOpenTrack = onOpenTrack,
                        )
                    }
                }
        }
    
        }}
}

/** Altura fija del bloque de Top (5 filas de 72 dp + separaciones de 2 dp + margen). */
internal val HomeTopPanelHeight = 384.dp

/** Escala la altura fija con el tamaño de fuente del sistema para no recortar filas. */
internal fun homeTopPanelHeight(fontScale: Float): Dp =
    HomeTopPanelHeight * fontScale.coerceAtLeast(1f)

enum class HomeTopTab(val labelRes: Int, val icon: ImageVector) {
    ARTISTS(R.string.home_top_tab_artists, Icons.Filled.Person),
    TRACKS(R.string.home_top_tab_tracks, Icons.Filled.MusicNote),
    ALBUMS(R.string.home_top_tab_albums, Icons.Filled.Album),
}

private fun ChartPeriod.labelRes(): Int = when (this) {
    ChartPeriod.TODAY -> R.string.charts_period_today
    ChartPeriod.WEEK -> R.string.charts_period_week
    ChartPeriod.MONTH -> R.string.charts_period_month
    ChartPeriod.YEAR -> R.string.charts_period_year
    ChartPeriod.ALL -> R.string.charts_period_all
}

private fun ChartPeriod.icon(): ImageVector = when (this) {
    ChartPeriod.TODAY -> Icons.Filled.Today
    ChartPeriod.WEEK -> Icons.Filled.ViewWeek
    ChartPeriod.MONTH -> Icons.Filled.CalendarMonth
    ChartPeriod.YEAR -> Icons.Filled.DateRange
    ChartPeriod.ALL -> Icons.Filled.AllInclusive
}

@Composable
private fun <T> HomeTopSection(
    section: ViewerSection<T>,
    title: String,
    emptyMessage: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    isEmpty: (T) -> Boolean,
    content: @Composable (T) -> Unit,
) {
    val data = section.data
    when {
        data != null && !isEmpty(data) -> content(data)
        section.loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            ViewerLoading()
        }
        section.error != null && data == null -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            ViewerErrorState(
                error = section.error ?: ViewerError.Network,
                onRetry = onRetry,
                onOpenSettings = onOpenSettings,
            )
        }
        data != null -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            ViewerEmptyState(title = title, message = emptyMessage)
        }
        else -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            ViewerLoading()
        }
    }
}

@Composable
private fun <T> HomeViewerSection(
    section: ViewerSection<T>,
    title: String,
    emptyMessage: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    isEmpty: (T) -> Boolean,
    content: @Composable (T) -> Unit,
) {
    val data = section.data
    Box(modifier = Modifier.fillMaxWidth().expressiveContentSize()) {
        when {
            data != null && !isEmpty(data) -> content(data)
            section.loading -> ViewerLoading()
            section.error != null && data == null -> ViewerErrorState(
                error = section.error ?: ViewerError.Network,
                onRetry = onRetry,
                onOpenSettings = onOpenSettings,
            )
            data != null -> ViewerEmptyState(title = title, message = emptyMessage)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScrobbleCountsCard(
    counts: Map<ChartPeriod, Int>,
    loading: Boolean,
    onOpenHistory: (ChartPeriod) -> Unit,
) {
    TonalCard {
        Box(modifier = Modifier.fillMaxWidth()) {
            ButtonGroup(
                modifier = Modifier.fillMaxWidth(),
                overflowIndicator = { state ->
                    ButtonGroupDefaults.OverflowIndicator(state)
                },
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val periods = ChartPeriod.entries
                val groupScope = this
                periods.forEachIndexed { index, period ->
                    customItem(
                        buttonGroupContent = {
                            val toggleShapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                periods.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                            FilledTonalButton(
                                onClick = { onOpenHistory(period) },
                                shapes = ButtonShapes(
                                    shape = toggleShapes.shape,
                                    pressedShape = toggleShapes.pressedShape,
                                ),
                                modifier = with(groupScope) {
                                    Modifier.weight(1f)
                                }.heightIn(min = ButtonDefaults.MinHeight),
                                contentPadding = PaddingValues(
                                    horizontal = 0.dp,
                                    vertical = 4.dp,
                                ),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = stringResource(period.labelRes()),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.sp,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        text = counts[period]?.toString() ?: "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        },
                        menuContent = { state ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(period.labelRes())) },
                                onClick = {
                                    onOpenHistory(period)
                                    state.dismiss()
                                },
                            )
                        },
                    )
                }
            }
            if (loading && counts.isEmpty()) {
                LoadingIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PulseCard(
    points: List<PulsePoint>,
    period: HomePulsePeriod,
    onOpenHistory: (HistoryRange) -> Unit,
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

    TonalCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                val targetRange = remember(point.range, period) {
                    pulsePointHistoryRange(point.range, period)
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
                    onClick = targetRange?.let { range -> { onOpenHistory(range) } },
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
    onClick: (() -> Unit)?,
) {
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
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
                pluralStringResource(
                    R.plurals.charts_scrobbles,
                    artist.scrobbles,
                    artist.scrobbles,
                ),
            ),
            titleMaxLines = 1,
            summaryMaxLines = 1,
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
private fun TopTracksCard(
    tracks: List<ChartTrack>,
    images: Map<Long, ImageResolution>,
    onOpenTrack: (List<String>, String) -> Unit,
    onRetryTrackImage: (Long) -> Unit,
) {
    val entries = tracks.map { track ->
        val image = track.trackId?.let { images[it] }
        val artists = track.track.artists.joinToString(", ")
        val summary = listOfNotNull(
            artists.takeIf { it.isNotBlank() },
            stringResource(
                R.string.home_artist_rank_summary,
                track.rank,
                pluralStringResource(
                    R.plurals.charts_scrobbles,
                    track.scrobbles,
                    track.scrobbles,
                ),
            ),
        ).joinToString(" · ")
        ListGroupEntry(
            icon = null,
            title = track.track.title.ifBlank { "—" },
            summary = summary,
            titleMaxLines = 1,
            summaryMaxLines = 1,
            onClick = { onOpenTrack(track.track.artists, track.track.title) },
            leading = {
                EntityImageBadge(
                    resolution = image,
                    hasImageId = track.trackId?.let { it > 0L } ?: false,
                    contentDescription = track.track.title,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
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
                    onRetry = { track.trackId?.let(onRetryTrackImage) },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopAlbumsCard(
    albums: List<ChartAlbum>,
    images: Map<Long, ImageResolution>,
    onOpenAlbum: (List<String>, String) -> Unit,
    onRetryAlbumImage: (Long) -> Unit,
) {
    val entries = albums.map { album ->
        val image = album.albumId?.let { images[it] }
        val artists = album.album.artists.joinToString(", ")
        val summary = listOfNotNull(
            artists.takeIf { it.isNotBlank() },
            stringResource(
                R.string.home_artist_rank_summary,
                album.rank,
                pluralStringResource(
                    R.plurals.charts_scrobbles,
                    album.scrobbles,
                    album.scrobbles,
                ),
            ),
        ).joinToString(" · ")
        ListGroupEntry(
            icon = null,
            title = album.album.albumtitle.ifBlank { "—" },
            summary = summary,
            titleMaxLines = 1,
            summaryMaxLines = 1,
            onClick = { onOpenAlbum(album.album.artists, album.album.albumtitle) },
            leading = {
                EntityImageBadge(
                    resolution = image,
                    hasImageId = album.albumId?.let { it > 0L } ?: false,
                    contentDescription = album.album.albumtitle,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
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
                    onRetry = { album.albumId?.let(onRetryAlbumImage) },
                )
            },
        )
    }
    ListGroup(entries = entries)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecentScrobblesCard(
    scrobbles: List<Scrobble>,
    images: Map<Track, ImageResolution>,
    onOpenTrack: (List<String>, String) -> Unit,
) {
    val coverShape = MaterialShapes.Cookie9Sided.toShape()
    val entries = scrobbles.map { scrobble ->
        val artists = scrobble.track.artists.joinToString(", ")
        val album = scrobble.track.album?.albumtitle?.takeIf { it.isNotBlank() }
        val supporting = listOfNotNull(
            formatScrobbleTime(scrobble.time).takeIf { it.isNotBlank() },
            artists.takeIf { it.isNotBlank() },
            album,
        ).joinToString(" · ")
        val image = images[scrobble.track]
        ListGroupEntry(
            icon = null,
            title = scrobble.track.title.ifBlank { "—" },
            summary = supporting.takeIf { it.isNotBlank() },
            onClick = { onOpenTrack(scrobble.track.artists, scrobble.track.title) },
            leading = {
                EntityImageBadge(
                    resolution = image,
                    hasImageId = image != null,
                    contentDescription = scrobble.track.title,
                    shape = coverShape,
                    modifier = Modifier.size(44.dp),
                    loadingSize = 20.dp,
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
        )
    }
    ListGroup(entries = entries)
}

