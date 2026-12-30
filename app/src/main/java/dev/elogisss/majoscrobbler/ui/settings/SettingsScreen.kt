package dev.elogisss.majoscrobbler.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.random.Random
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.effectiveMotionStyle
import dev.elogisss.majoscrobbler.appearance.randomCustomSeed
import dev.elogisss.majoscrobbler.backup.ImportMode
import dev.elogisss.majoscrobbler.backup.ImportOutcome
import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.ui.admin.AlbumlessTracksScreen
import dev.elogisss.majoscrobbler.ui.admin.ManualScrobbleScreen
import dev.elogisss.majoscrobbler.ui.home.HomePulsePeriod
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.appearance.AppearanceColorContent
import dev.elogisss.majoscrobbler.ui.appearance.AppearanceOptionsContent
import dev.elogisss.majoscrobbler.ui.appearance.AppearanceViewModel
import dev.elogisss.majoscrobbler.ui.appearance.CustomThemeScreen
import dev.elogisss.majoscrobbler.ui.appearance.rememberThemeIsDark
import dev.elogisss.majoscrobbler.ui.appearance.OptionSelectorContent
import dev.elogisss.majoscrobbler.ui.apps.AppSelector
import dev.elogisss.majoscrobbler.ui.apps.rememberInstalledApps
import dev.elogisss.majoscrobbler.ui.components.BrandLogo
import dev.elogisss.majoscrobbler.ui.components.BrandLogoBadge
import dev.elogisss.majoscrobbler.ui.components.BrandSectionLabel
import dev.elogisss.majoscrobbler.ui.components.CompactButtonRow
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.OptionCard
import dev.elogisss.majoscrobbler.ui.components.OptionCardGroup
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PagedTabs
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.brandLogo
import dev.elogisss.majoscrobbler.ui.components.contentColor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.optionCardShape
import dev.elogisss.majoscrobbler.ui.nav.CapsuleNavBar
import dev.elogisss.majoscrobbler.ui.nav.horizontalEnter
import dev.elogisss.majoscrobbler.ui.nav.horizontalExit
import dev.elogisss.majoscrobbler.ui.nav.LocalNavBarVisibilityController
import dev.elogisss.majoscrobbler.ui.nav.NavRoutes
import dev.elogisss.majoscrobbler.ui.nav.mainTabIndex
import dev.elogisss.majoscrobbler.ui.nav.settingsBackProgressToOverlay
import dev.elogisss.majoscrobbler.ui.nav.settingsMainClipTopY
import dev.elogisss.majoscrobbler.ui.nav.settingsMainFadeAlpha
import dev.elogisss.majoscrobbler.ui.nav.settingsOverlayMotionSpec
import dev.elogisss.majoscrobbler.ui.nav.settingsOverlayOffsetY
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.pending.PendingQueueTransfer
import dev.elogisss.majoscrobbler.ui.pending.PendingScreen
import dev.elogisss.majoscrobbler.ui.rules.RulesScreen
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

internal enum class SettingsSection(val titleRes: Int) {
    MAIN(R.string.settings_title),
    CONNECTION(R.string.settings_label_connection),
    METADATA(R.string.settings_metadata_title),
    METADATA_LASTFM(R.string.settings_metadata_provider_lastfm),
    METADATA_SPOTIFY(R.string.settings_metadata_provider_spotify),
    SCROBBLING(R.string.settings_scrobble_title),
    APPS(R.string.settings_apps_title),
    APPEARANCE(R.string.appearance_title),
    APPEARANCE_COLOR(R.string.appearance_color_title),
    APPEARANCE_CUSTOM(R.string.appearance_custom_theme_title),
    SCREENS(R.string.settings_screens_title),
    DATA(R.string.settings_group_data),
    ABOUT(R.string.settings_about_title),
    RULES(R.string.rules_title),
    PENDING(R.string.pending_title),
    MANUAL_SCROBBLE(R.string.manual_scrobble_title),
    ALBUMLESS_TRACKS(R.string.albumless_tracks_title),
}

private val settingsSectionOrder = listOf(
    SettingsSection.CONNECTION,
    SettingsSection.METADATA,
    SettingsSection.METADATA_LASTFM,
    SettingsSection.METADATA_SPOTIFY,
    SettingsSection.SCROBBLING,
    SettingsSection.APPS,
    SettingsSection.RULES,
    SettingsSection.PENDING,
    SettingsSection.MANUAL_SCROBBLE,
    SettingsSection.ALBUMLESS_TRACKS,
    SettingsSection.APPEARANCE,
    SettingsSection.APPEARANCE_COLOR,
    SettingsSection.APPEARANCE_CUSTOM,
    SettingsSection.SCREENS,
    SettingsSection.DATA,
    SettingsSection.ABOUT,
)

internal fun isMetadataConfigSection(section: SettingsSection): Boolean =
    section == SettingsSection.METADATA_LASTFM || section == SettingsSection.METADATA_SPOTIFY

internal fun isAppearanceCustomSection(section: SettingsSection): Boolean =
    section == SettingsSection.APPEARANCE_CUSTOM

internal fun isAppearanceColorSection(section: SettingsSection): Boolean =
    section == SettingsSection.APPEARANCE_COLOR

/** Destino de atrás dentro de Ajustes: un submenú vuelve a su padre. */
internal fun settingsBackTarget(section: SettingsSection): SettingsSection = when (section) {
    SettingsSection.APPEARANCE_COLOR,
    SettingsSection.APPEARANCE_CUSTOM,
    -> SettingsSection.APPEARANCE
    SettingsSection.METADATA_LASTFM,
    SettingsSection.METADATA_SPOTIFY,
    -> SettingsSection.METADATA

    else -> SettingsSection.MAIN
}

internal enum class SettingsBackAction {
    CLOSE_COLOR_PICKER,
    CLOSE_APPEARANCE_CUSTOM,
    CLOSE_SECTION,
    CLOSE_MAIN,
}

internal fun settingsBackAction(
    section: SettingsSection,
    colorPickerOpen: Boolean,
): SettingsBackAction = when {
    section == SettingsSection.APPEARANCE_CUSTOM && colorPickerOpen -> SettingsBackAction.CLOSE_COLOR_PICKER
    section == SettingsSection.APPEARANCE_CUSTOM -> SettingsBackAction.CLOSE_APPEARANCE_CUSTOM
    section == SettingsSection.MAIN -> SettingsBackAction.CLOSE_MAIN
    else -> SettingsBackAction.CLOSE_SECTION
}

/** +1 si el destino va después en la lista, -1 si va antes, 0 si es la misma sección. */
internal fun settingsDirection(from: SettingsSection, to: SettingsSection): Int {
    if (from == to) return 0
    val fromOrder = settingsSectionOrder.indexOf(from)
    val toOrder = settingsSectionOrder.indexOf(to)
    if (fromOrder < 0 || toOrder < 0) return 1
    return if (toOrder > fromOrder) 1 else -1
}

internal enum class ConnectionProfileTab(val labelRes: Int) {
    SERVER(R.string.settings_section_server),
    HEADERS(R.string.settings_tab_headers),
    ADMIN(R.string.settings_tab_session),
}

private enum class AppearanceTab(val labelRes: Int) {
    THEME(R.string.settings_tab_theme),
    BACKGROUND(R.string.settings_tab_background),
    NAVIGATION(R.string.settings_tab_bar),
}

private enum class DataTab(val labelRes: Int) {
    CACHE(R.string.settings_tab_cache),
    BACKUP(R.string.settings_tab_backup),
}

private enum class AppsFilterTab(val labelRes: Int) {
    ALLOWED(R.string.settings_apps_tab_allowed),
    BLOCKED(R.string.settings_apps_tab_blocked),
}

/**
 * Expressive plan (Ajustes):
 * - Formas: ListGroup con filas unidas y ShapedIconBadge con formas de MaterialShapes distintas por fila;
 *   PageHeader con botón de volver en círculo tonal; TonalCard para campos; ButtonDefaults.shapes().
 * - Movimiento: AnimatedContent entre la lista y cada subpantalla con fastSpatialSpec/fastEffectsSpec
 *   (derecha→izquierda y vuelta al revés); sin desplazamiento con movimiento estándar o animaciones off.
 * - Componentes: PageHeader, SectionLabel, TonalCard, ListGroup, ToggleButton conectados, Switch,
 *   OutlinedTextField, AlertDialog, LoadingIndicator (en pruebas de conexión/admin); en ancho,
 *   Reglas y Cola se integran en el panel derecho con su propio scroll y sin flecha de volver.
 * - Énfasis: etiquetas de sección en primary, filas titleMedium + descripción bodyMedium, titulares
 *   headlineMedium y papelera/cola con números destacados.
 * - Ajustes: todos los ajustes leen/escriben DataStore (SettingsRepository y AppearanceRepository);
 *   tema, color, formas, densidad, movimiento, fondo, navegación, pantallas, umbrales y datos.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    onBack: (() -> Unit)? = null,
    onOpenPending: (() -> Unit)? = null,
    onOpenRules: (() -> Unit)? = null,
    onOpenOnboarding: (() -> Unit)? = null,
    onOpenManualScrobble: (() -> Unit)? = null,
    onOpenAlbumlessTracks: (() -> Unit)? = null,
    onOpenTrack: (List<String>, String) -> Unit = { _, _ -> },
    sectionName: String = SettingsSection.MAIN.name,
    onSectionNameChange: ((String) -> Unit)? = null,
    viewModel: SettingsViewModel = viewModel(),
    appearanceViewModel: AppearanceViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance by appearanceViewModel.options.collectAsStateWithLifecycle()
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val context = LocalContext.current
    val versionName = remember(context) { packageVersionName(context) }
    val bottomInset = LocalBottomBarInset.current
    val navBarController = LocalNavBarVisibilityController.current

    val isHttp = normalizeServerUrl(state.serverUrl).startsWith("http://", ignoreCase = true)
    val serverUrlValid = isValidServerUrl(state.serverUrl)
    val showServerUrlError = state.serverUrl.isNotEmpty() && !serverUrlValid

    var internalSectionName by rememberSaveable { mutableStateOf(SettingsSection.MAIN.name) }
    val resolvedSectionName = if (onSectionNameChange != null) sectionName else internalSectionName
    val updateSection: (String) -> Unit = { value ->
        if (onSectionNameChange != null) {
            onSectionNameChange(value)
        } else {
            internalSectionName = value
        }
    }
    val section = runCatching { SettingsSection.valueOf(resolvedSectionName) }
        .getOrDefault(SettingsSection.MAIN)
    var connectionProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var connectionProfileTabName by rememberSaveable {
        mutableStateOf(ConnectionProfileTab.SERVER.name)
    }
    val connectionProfileTab = runCatching {
        ConnectionProfileTab.valueOf(connectionProfileTabName)
    }.getOrDefault(ConnectionProfileTab.SERVER)
    var appearanceTabName by rememberSaveable { mutableStateOf(AppearanceTab.THEME.name) }
    val appearanceTab = runCatching { AppearanceTab.valueOf(appearanceTabName) }
        .getOrDefault(AppearanceTab.THEME)
    var appearanceColorPickerOpen by rememberSaveable { mutableStateOf(false) }
    val appearanceIsDark = rememberThemeIsDark(appearance.themeMode)
    var dataTabName by rememberSaveable { mutableStateOf(DataTab.CACHE.name) }
    val dataTab = runCatching { DataTab.valueOf(dataTabName) }
        .getOrDefault(DataTab.CACHE)
    val mainScrollState = rememberScrollState()
    var pendingHttpAdminLogin by rememberSaveable { mutableStateOf(false) }
    var showClearQueueDialog by rememberSaveable { mutableStateOf(false) }
    val overlayProgress = remember {
        Animatable(if (section != SettingsSection.MAIN) 1f else 0f)
    }
    var overlaySection by remember { mutableStateOf<SettingsSection?>(null) }
    val childOverlayProgress = remember { Animatable(0f) }
    var childOverlaySection by remember { mutableStateOf<SettingsSection?>(null) }
    val overlayStateHolder = rememberSaveableStateHolder()

    val connectionProfileOpen =
        section == SettingsSection.CONNECTION && connectionProfileId != null
    val nestedChild = when {
        isMetadataConfigSection(section) -> section
        isAppearanceCustomSection(section) -> section
        isAppearanceColorSection(section) -> section
        else -> null
    }
    // Predictive back: un submenú hijo vuelve a su padre (Metadatos o Apariencia); el picker
    // de color tiene prioridad y corre dentro de Tema personalizado.
    val childBackEnabled = nestedChild != null &&
        !connectionProfileOpen &&
        settingsBackAction(section, appearanceColorPickerOpen) != SettingsBackAction.CLOSE_COLOR_PICKER
    PredictiveBackHandler(enabled = childBackEnabled) { backEvent ->
        val child = nestedChild ?: return@PredictiveBackHandler
        try {
            backEvent.collect { event ->
                if (childOverlaySection != null && animationsEnabled) {
                    childOverlayProgress.snapTo(settingsBackProgressToOverlay(event.progress))
                }
            }
            updateSection(settingsBackTarget(child).name)
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (childOverlaySection != null) {
                    if (animationsEnabled) {
                        childOverlayProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = settingsOverlayMotionSpec(),
                        )
                    } else {
                        childOverlayProgress.snapTo(1f)
                    }
                }
            }
        }
    }
    PredictiveBackHandler(
        enabled = settingsBackAction(section, appearanceColorPickerOpen) ==
            SettingsBackAction.CLOSE_SECTION &&
            nestedChild == null &&
            !connectionProfileOpen,
    ) { backEvent ->
        if (section != SettingsSection.MAIN) {
            try {
                backEvent.collect { event ->
                    if (overlaySection != null && animationsEnabled) {
                        overlayProgress.snapTo(settingsBackProgressToOverlay(event.progress))
                    }
                }
                updateSection(settingsBackTarget(section).name)
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    if (overlaySection != null) {
                        if (animationsEnabled) {
                            overlayProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = settingsOverlayMotionSpec(),
                            )
                        } else {
                            overlayProgress.snapTo(1f)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(section) {
        if (!isAppearanceCustomSection(section)) appearanceColorPickerOpen = false
        val child = nestedChild
        if (section != SettingsSection.MAIN) {
            overlaySection = if (child != null) settingsBackTarget(child) else section
            if (!animationsEnabled) {
                overlayProgress.snapTo(1f)
            } else if (overlayProgress.value < 1f) {
                overlayProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = settingsOverlayMotionSpec(),
                )
            }
        } else if (overlaySection != null) {
            if (!animationsEnabled) {
                overlayProgress.snapTo(0f)
            } else {
                overlayProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = settingsOverlayMotionSpec(),
                )
            }
            if (section == SettingsSection.MAIN) overlaySection = null
        }
        if (child != null) {
            if (childOverlaySection == null) {
                childOverlaySection = child
                if (!animationsEnabled) {
                    childOverlayProgress.snapTo(1f)
                } else {
                    childOverlayProgress.snapTo(0f)
                    childOverlayProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = settingsOverlayMotionSpec(),
                    )
                }
            } else if (childOverlaySection != child) {
                childOverlaySection = child
            }
        } else if (childOverlaySection != null) {
            if (!animationsEnabled) {
                childOverlayProgress.snapTo(0f)
            } else if (childOverlayProgress.value > 0f) {
                childOverlayProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = settingsOverlayMotionSpec(),
                )
            }
            if (!isMetadataConfigSection(section) && !isAppearanceCustomSection(section) &&
                !isAppearanceColorSection(section)
            ) {
                childOverlaySection = null
            }
        }
    }
    LaunchedEffect(section, dataTab) {
        navBarController?.show()
        when (section) {
            SettingsSection.APPS -> viewModel.refreshApps()
            SettingsSection.DATA -> if (dataTab == DataTab.CACHE) viewModel.refreshDataStats()
            else -> Unit
        }
    }

    val goMain = { updateSection(SettingsSection.MAIN.name) }
    val openSection: (SettingsSection) -> Unit = { target ->
        when (target) {
            SettingsSection.CONNECTION -> {
                connectionProfileId = null
                connectionProfileTabName = ConnectionProfileTab.SERVER.name
            }
            SettingsSection.DATA -> dataTabName = DataTab.CACHE.name
            else -> Unit
        }
        updateSection(target.name)
    }
    // Reglas y Cola viven dentro de Ajustes como cualquier otro submenú: así conservan el
    // espacio de la barra de navegación (o se ocultan con ella en retrato) en cualquier ancho.
    val openRulesInSettings: (() -> Unit)? = onOpenRules?.let {
        { openSection(SettingsSection.RULES) }
    }
    val openPendingInSettings: (() -> Unit)? = onOpenPending?.let {
        { openSection(SettingsSection.PENDING) }
    }
    val openManualScrobbleInSettings: (() -> Unit)? = onOpenManualScrobble?.let {
        { openSection(SettingsSection.MANUAL_SCROBBLE) }
    }
    val openAlbumlessTracksInSettings: (() -> Unit)? = onOpenAlbumlessTracks?.let {
        { openSection(SettingsSection.ALBUMLESS_TRACKS) }
    }
    val minimalMotion = !animationsEnabled || appearance.effectiveMotionStyle() == MotionStyle.STANDARD
    val motionScheme = MaterialTheme.motionScheme

    val isPagedSection: (SettingsSection) -> Boolean = { target ->
        target == SettingsSection.APPEARANCE ||
            target == SettingsSection.DATA
    }

    val renderPagedSection: @Composable (SettingsSection, (() -> Unit)?, androidx.compose.ui.unit.Dp) -> Unit =
        { target, panelBack, panelBottomInset ->
            when (target) {
                SettingsSection.APPEARANCE -> SettingsTabbedPage(
                    titleRes = target.titleRes,
                    onBack = panelBack,
                    bottomInset = panelBottomInset,
                    tabs = AppearanceTab.entries.map { stringResource(it.labelRes) },
                    selectedIndex = appearanceTab.ordinal,
                    onSelect = { appearanceTabName = AppearanceTab.entries[it].name },
                    statePrefix = "appearance",
                ) { page ->
                    when (AppearanceTab.entries[page]) {
                        AppearanceTab.THEME -> AppearanceSettingsContent(
                            appearance = appearance,
                            appearanceViewModel = appearanceViewModel,
                            animationsEnabled = animationsEnabled,
                            onOpenColorSettings = {
                                openSection(SettingsSection.APPEARANCE_COLOR)
                            },
                        )

                        AppearanceTab.BACKGROUND -> AmbientSettingsContent(
                            appearance = appearance,
                            appearanceViewModel = appearanceViewModel,
                            animationsEnabled = animationsEnabled,
                        )

                        AppearanceTab.NAVIGATION -> NavigationSettingsContent(
                            appearance = appearance,
                            appearanceViewModel = appearanceViewModel,
                        )
                    }
                }

                SettingsSection.DATA -> SettingsTabbedPage(
                    titleRes = target.titleRes,
                    onBack = panelBack,
                    bottomInset = panelBottomInset,
                    tabs = DataTab.entries.map { stringResource(it.labelRes) },
                    selectedIndex = dataTab.ordinal,
                    onSelect = { dataTabName = DataTab.entries[it].name },
                    statePrefix = "data",
                ) { page ->
                    when (DataTab.entries[page]) {
                        DataTab.CACHE -> DataSettingsContent(
                            state = state,
                            viewModel = viewModel,
                            onRequestClearQueue = { showClearQueueDialog = true },
                        )

                        DataTab.BACKUP -> BackupSettingsContent(
                            viewModel = viewModel,
                        )
                    }
                }

                else -> Unit
            }
        }

    val renderConnectionSection: @Composable (
        (() -> Unit)?,
        androidx.compose.ui.unit.Dp,
    ) -> Unit = { panelBack, panelBottomInset ->
        ConnectionSettingsContent(
            state = state,
            viewModel = viewModel,
            isHttp = isHttp,
            serverUrlValid = serverUrlValid,
            showServerUrlError = showServerUrlError,
            onBack = panelBack,
            bottomInset = panelBottomInset,
            openProfileId = connectionProfileId,
            profileTab = connectionProfileTab,
            onOpenProfile = { id ->
                connectionProfileId = id
                connectionProfileTabName = ConnectionProfileTab.SERVER.name
            },
            onCloseProfile = { connectionProfileId = null },
            onSelectProfileTab = { connectionProfileTabName = it.name },
            onRequestHttpLogin = { pendingHttpAdminLogin = true },
        )
    }

    val renderSectionBody: @Composable (
        SettingsSection,
        (() -> Unit)?,
        androidx.compose.ui.unit.Dp,
    ) -> Unit = { target, panelBack, sectionBottomInset ->
        when (target) {
            SettingsSection.MAIN -> SettingsMainContent(
                state = state,
                versionName = versionName,
                onOpenSection = openSection,
                onOpenPending = openPendingInSettings,
                onOpenRules = openRulesInSettings,
                onOpenOnboarding = onOpenOnboarding,
                onOpenManualScrobble = openManualScrobbleInSettings,
                onOpenAlbumlessTracks = openAlbumlessTracksInSettings,
            )

            SettingsSection.SCROBBLING -> ScrobblingSettingsContent(
                state = state,
                viewModel = viewModel,
            )

            SettingsSection.METADATA -> MetadataSettingsContent(
                state = state,
                viewModel = viewModel,
                onOpenConfig = { provider ->
                    openSection(metadataSectionForProvider(provider))
                },
            )

            SettingsSection.METADATA_LASTFM -> MetadataProviderConfigContent(
                provider = MetadataProvider.LASTFM,
                state = state,
                viewModel = viewModel,
            )

            SettingsSection.METADATA_SPOTIFY -> MetadataProviderConfigContent(
                provider = MetadataProvider.SPOTIFY,
                state = state,
                viewModel = viewModel,
            )

            SettingsSection.APPS -> AppsSettingsContent(
                state = state,
                viewModel = viewModel,
            )

            SettingsSection.SCREENS -> ScreensSettingsContent(
                state = state,
                viewModel = viewModel,
            )

            SettingsSection.ABOUT -> AboutSettingsContent(versionName = versionName)

            SettingsSection.APPEARANCE_COLOR -> AppearanceColorSettingsContent(
                appearance = appearance,
                appearanceViewModel = appearanceViewModel,
                onOpenCustomTheme = {
                    appearanceViewModel.onColorModeChange(ColorMode.CUSTOM)
                    openSection(SettingsSection.APPEARANCE_CUSTOM)
                },
            )

            SettingsSection.APPEARANCE_CUSTOM -> CustomThemeScreen(
                options = appearance,
                isDark = appearanceIsDark,
                animationsEnabled = animationsEnabled,
                isExpressiveMotion = animationsEnabled &&
                    appearance.effectiveMotionStyle() == MotionStyle.EXPRESSIVE,
                colorPickerOpen = appearanceColorPickerOpen,
                onColorPickerOpenChange = { appearanceColorPickerOpen = it },
                onBack = panelBack ?: { updateSection(SettingsSection.APPEARANCE.name) },
                onPaletteStyleChange = appearanceViewModel::onCustomPaletteStyleChange,
                onContrastChange = appearanceViewModel::onCustomContrastChange,
                onColorStyleChange = appearanceViewModel::onCustomColorStyleChange,
                onThemeModeChange = appearanceViewModel::onThemeModeChange,
                onSeedChange = appearanceViewModel::onCustomColorChange,
                onUseSystemColorsChange = appearanceViewModel::onCustomUseSystemColorsChange,
                onRandomSeed = {
                    appearanceViewModel.onCustomColorChange(
                        randomCustomSeed(appearance.customColorArgb, Random.Default),
                    )
                },
                bottomInset = sectionBottomInset,
            )

            SettingsSection.RULES -> RulesScreen(
                onBack = panelBack,
                minimalMotion = minimalMotion,
                animationsEnabled = animationsEnabled,
            )

            SettingsSection.PENDING -> PendingScreen(onBack = panelBack)

            SettingsSection.MANUAL_SCROBBLE -> ManualScrobbleScreen(onBack = panelBack)

            SettingsSection.ALBUMLESS_TRACKS -> AlbumlessTracksScreen(
                onBack = panelBack,
                onOpenTrack = onOpenTrack,
            )

            SettingsSection.CONNECTION,
            SettingsSection.APPEARANCE,
            SettingsSection.DATA,
            -> Unit
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideSettings = maxWidth >= 840.dp
            if (wideSettings) {
                val detailSection = if (section == SettingsSection.MAIN) {
                    SettingsSection.CONNECTION
                } else {
                    section
                }
                val leftWidth = (maxWidth * 0.34f).coerceIn(360.dp, 420.dp)
                val leftScrollState = rememberScrollState()
                val detailStateHolder = rememberSaveableStateHolder()
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(leftWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .verticalScroll(leftScrollState)
                            .padding(start = 24.dp, top = 24.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PageHeader(title = stringResource(R.string.settings_title))
                        SettingsMainContent(
                            state = state,
                            versionName = versionName,
                            onOpenSection = openSection,
                            onOpenPending = openPendingInSettings,
                            onOpenRules = openRulesInSettings,
                            onOpenOnboarding = onOpenOnboarding,
                            onOpenManualScrobble = openManualScrobbleInSettings,
                            onOpenAlbumlessTracks = openAlbumlessTracksInSettings,
                            selectedSection = when {
                                isMetadataConfigSection(detailSection) -> SettingsSection.METADATA
                                isAppearanceCustomSection(detailSection) ||
                                    isAppearanceColorSection(detailSection) -> SettingsSection.APPEARANCE
                                else -> detailSection
                            },
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = detailSection,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val direction = settingsDirection(initialState, targetState)
                                horizontalEnter(
                                    motionScheme = motionScheme,
                                    minimalMotion = minimalMotion,
                                    direction = direction,
                                    animationsEnabled = animationsEnabled,
                                ) togetherWith horizontalExit(
                                    motionScheme = motionScheme,
                                    minimalMotion = minimalMotion,
                                    direction = direction,
                                    animationsEnabled = animationsEnabled,
                                )
                            },
                            label = "settingsDetail",
                        ) { target ->
                            detailStateHolder.SaveableStateProvider(target.name) {
                                val panelOwnsScroll = target == SettingsSection.RULES ||
                                    target == SettingsSection.PENDING ||
                                    target == SettingsSection.MANUAL_SCROBBLE ||
                                    target == SettingsSection.ALBUMLESS_TRACKS ||
                                    isAppearanceCustomSection(target) ||
                                    isPagedSection(target)
                                when {
                                    target == SettingsSection.CONNECTION -> renderConnectionSection(
                                        null,
                                        0.dp,
                                    )

                                    isPagedSection(target) -> renderPagedSection(
                                        target,
                                        null,
                                        0.dp,
                                    )

                                    panelOwnsScroll -> renderSectionBody(target, null, 0.dp)

                                    else -> SettingsPage(
                                        titleRes = target.titleRes,
                                        onBack = when {
                                            isMetadataConfigSection(target) -> {
                                                { openSection(SettingsSection.METADATA) }
                                            }

                                            isAppearanceColorSection(target) -> {
                                                { openSection(SettingsSection.APPEARANCE) }
                                            }

                                            else -> null
                                        },
                                        bottomInset = 0.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        renderSectionBody(target, null, 0.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val isExpressiveMotion = animationsEnabled &&
                    appearance.effectiveMotionStyle() == MotionStyle.EXPRESSIVE
                val blockInputModifier: (Any) -> Modifier = { key ->
                    Modifier
                        .clearAndSetSemantics {}
                        .pointerInput(key) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                }
                val renderOverlayContent: @Composable (SettingsSection) -> Unit = { target ->
                    overlayStateHolder.SaveableStateProvider(target.name) {
                        val panelOwnsScroll = target == SettingsSection.RULES ||
                            target == SettingsSection.PENDING ||
                            target == SettingsSection.MANUAL_SCROBBLE ||
                            target == SettingsSection.ALBUMLESS_TRACKS ||
                            isAppearanceCustomSection(target) ||
                            isPagedSection(target)
                        val backTarget = if (
                            isMetadataConfigSection(target) ||
                            isAppearanceCustomSection(target) ||
                            isAppearanceColorSection(target)
                        ) {
                            { updateSection(settingsBackTarget(target).name) }
                        } else {
                            goMain
                        }
                        when {
                            target == SettingsSection.CONNECTION -> renderConnectionSection(
                                backTarget,
                                bottomInset,
                            )

                            isPagedSection(target) -> renderPagedSection(
                                target,
                                backTarget,
                                bottomInset,
                            )

                            panelOwnsScroll -> renderSectionBody(target, backTarget, bottomInset)

                            else -> SettingsPage(
                                titleRes = target.titleRes,
                                onBack = backTarget,
                                bottomInset = bottomInset,
                            ) {
                                renderSectionBody(target, backTarget, bottomInset)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    val parentOverlay = overlaySection
                    val childOverlay = childOverlaySection
                    // La pantalla principal nunca sale de composición: su scroll y estado quedan
                    // intactos. Mientras hay un submenú encima se oculta (recorte/alfa leído en
                    // fase de dibujo) y se bloquean semántica y toque. Al retroceder con gesto
                    // predictivo se descubre por debajo de `overlayProgress * alto` sin moverla.
                    SettingsPage(
                        titleRes = SettingsSection.MAIN.titleRes,
                        onBack = onBack,
                        bottomInset = bottomInset,
                        scrollState = mainScrollState,
                        modifier = Modifier
                            .then(
                                if (isExpressiveMotion) {
                                    Modifier.drawWithContent {
                                        val clipTop = settingsMainClipTopY(
                                            overlayProgress = overlayProgress.value,
                                            heightPx = size.height,
                                        )
                                        when {
                                            clipTop <= 0f -> drawContent()
                                            clipTop < size.height -> clipRect(
                                                left = 0f,
                                                top = clipTop,
                                                right = size.width,
                                                bottom = size.height,
                                            ) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                    }
                                } else {
                                    Modifier.graphicsLayer {
                                        alpha = settingsMainFadeAlpha(overlayProgress.value)
                                    }
                                },
                            )
                            .then(
                                if (parentOverlay != null) blockInputModifier(parentOverlay) else Modifier,
                            ),
                    ) {
                        SettingsMainContent(
                            state = state,
                            versionName = versionName,
                            onOpenSection = openSection,
                            onOpenPending = openPendingInSettings,
                            onOpenRules = openRulesInSettings,
                            onOpenOnboarding = onOpenOnboarding,
                            onOpenManualScrobble = openManualScrobbleInSettings,
                            onOpenAlbumlessTracks = openAlbumlessTracksInSettings,
                        )
                    }

                    if (parentOverlay != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isExpressiveMotion && childOverlay != null) {
                                        Modifier.drawWithContent {
                                            val clipTop = settingsMainClipTopY(
                                                overlayProgress = childOverlayProgress.value,
                                                heightPx = size.height,
                                            )
                                            when {
                                                clipTop <= 0f -> drawContent()
                                                clipTop < size.height -> clipRect(
                                                    left = 0f,
                                                    top = clipTop,
                                                    right = size.width,
                                                    bottom = size.height,
                                                ) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            }
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .graphicsLayer {
                                    translationY = if (isExpressiveMotion) {
                                        settingsOverlayOffsetY(
                                            overlayProgress.value,
                                            size.height,
                                        )
                                    } else {
                                        0f
                                    }
                                    alpha = if (isExpressiveMotion) {
                                        1f
                                    } else {
                                        overlayProgress.value * if (childOverlay != null) {
                                            settingsMainFadeAlpha(childOverlayProgress.value)
                                        } else {
                                            1f
                                        }
                                    }
                                }
                                .then(
                                    if (childOverlay != null) {
                                        blockInputModifier(parentOverlay)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            renderOverlayContent(parentOverlay)
                        }
                    }

                    if (childOverlay != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = if (isExpressiveMotion) {
                                        settingsOverlayOffsetY(
                                            childOverlayProgress.value,
                                            size.height,
                                        )
                                    } else {
                                        0f
                                    }
                                    alpha = if (isExpressiveMotion) {
                                        1f
                                    } else {
                                        childOverlayProgress.value
                                    }
                                },
                        ) {
                            renderOverlayContent(childOverlay)
                        }
                    }
                }
            }
        }
    }

    if (state.pendingServerChange) {
        ConfirmDialog(
            onDismissRequest = viewModel::dismissServerChange,
            title = stringResource(R.string.settings_server_change_confirm_title),
            message = stringResource(R.string.settings_server_change_confirm_message),
            confirmLabel = stringResource(R.string.settings_server_change_confirm_continue),
            dismissLabel = stringResource(R.string.settings_server_change_confirm_cancel),
            onConfirm = viewModel::confirmServerChange,
            icon = Icons.Filled.Warning,
            destructive = true,
        )
    }
    if (pendingHttpAdminLogin) {
        ConfirmDialog(
            onDismissRequest = { pendingHttpAdminLogin = false },
            title = stringResource(R.string.settings_admin_http_confirm_title),
            message = stringResource(R.string.settings_admin_http_confirm_message),
            confirmLabel = stringResource(R.string.settings_admin_http_confirm_send),
            dismissLabel = stringResource(R.string.settings_admin_http_confirm_cancel),
            onConfirm = {
                pendingHttpAdminLogin = false
                viewModel.loginAdmin()
            },
            icon = Icons.Filled.Warning,
        )
    }
    if (showClearQueueDialog) {
        ConfirmDialog(
            onDismissRequest = { showClearQueueDialog = false },
            title = stringResource(R.string.settings_data_queue_confirm_title),
            message = stringResource(
                R.string.settings_data_queue_confirm_message,
                state.queueCount,
            ),
            confirmLabel = stringResource(R.string.settings_data_queue_confirm_continue),
            dismissLabel = stringResource(R.string.settings_admin_http_confirm_cancel),
            onConfirm = {
                showClearQueueDialog = false
                viewModel.clearPendingQueue()
            },
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }
}

@Composable
private fun SettingsTabbedPage(
    titleRes: Int,
    onBack: (() -> Unit)?,
    bottomInset: androidx.compose.ui.unit.Dp,
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    statePrefix: String,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, top = 24.dp, end = 24.dp),
        ) {
            PageHeader(
                title = stringResource(titleRes),
                onBack = onBack,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
        PagedTabs(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            statePrefix = statePrefix,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 16.dp, bottom = 24.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content(page)
            }
        }
    }
}

@Composable
private fun SettingsPage(
    titleRes: Int,
    onBack: (() -> Unit)?,
    bottomInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                start = 24.dp,
                top = 24.dp,
                end = 24.dp,
                bottom = 24.dp + bottomInset,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageHeader(
            title = stringResource(titleRes),
            onBack = onBack,
        )
        content()
    }
}

@Composable
private fun SettingsMainContent(
    state: SettingsUiState,
    versionName: String,
    onOpenSection: (SettingsSection) -> Unit,
    onOpenPending: (() -> Unit)?,
    onOpenRules: (() -> Unit)?,
    onOpenOnboarding: (() -> Unit)?,
    onOpenManualScrobble: (() -> Unit)? = null,
    onOpenAlbumlessTracks: (() -> Unit)? = null,
    selectedSection: SettingsSection? = null,
) {
    val scheme = MaterialTheme.colorScheme
    fun select(entry: ListGroupEntry, section: SettingsSection): ListGroupEntry =
        if (selectedSection == section) {
            entry.copy(
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            )
        } else {
            entry
        }
    SectionLabel(stringResource(R.string.settings_group_server))
    ListGroup(
        entries = listOf(
            select(
                ListGroupEntry(
                    icon = null,
                    title = stringResource(R.string.settings_row_connection),
                    summary = stringResource(R.string.settings_row_connection_summary),
                    leading = {
                        BrandLogoBadge(
                            logo = BrandLogo.MALOJA,
                            shape = badgeShapeFor(0),
                            tone = badgeToneFor(0),
                            logoSize = 30.dp,
                        )
                    },
                    onClick = { onOpenSection(SettingsSection.CONNECTION) },
                ),
                SettingsSection.CONNECTION,
            ),
            select(
                ListGroupEntry(
                    icon = Icons.Filled.Search,
                    title = stringResource(R.string.settings_metadata_title),
                    summary = metadataFallbackSummary(state),
                    onClick = { onOpenSection(SettingsSection.METADATA) },
                ),
                SettingsSection.METADATA,
            ),
        ),
        firstTone = 0,
    )

    SectionLabel(stringResource(R.string.settings_group_scrobbling))
    val scrobblingEntries = buildList {
        add(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.PlayArrow,
                    title = stringResource(R.string.settings_row_scrobble_thresholds),
                    summary = stringResource(R.string.settings_row_scrobble_thresholds_summary),
                    onClick = { onOpenSection(SettingsSection.SCROBBLING) },
                ),
                SettingsSection.SCROBBLING,
            ),
        )
        add(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.Check,
                    title = stringResource(R.string.settings_row_apps),
                    summary = stringResource(R.string.settings_row_apps_summary),
                    onClick = { onOpenSection(SettingsSection.APPS) },
                ),
                SettingsSection.APPS,
            ),
        )
        onOpenRules?.let { open ->
            add(
                select(
                    ListGroupEntry(
                        icon = Icons.Filled.Edit,
                        title = stringResource(R.string.settings_open_rules),
                        summary = stringResource(R.string.settings_rules_summary),
                        onClick = open,
                    ),
                    SettingsSection.RULES,
                ),
            )
        }
        onOpenPending?.let { open ->
            add(
                select(
                    ListGroupEntry(
                        icon = Icons.AutoMirrored.Filled.List,
                        title = stringResource(R.string.settings_open_pending),
                        summary = stringResource(R.string.settings_pending_summary),
                        onClick = open,
                    ),
                    SettingsSection.PENDING,
                ),
            )
        }
    }
    ListGroup(entries = scrobblingEntries, firstTone = 3)

    if (onOpenManualScrobble != null || onOpenAlbumlessTracks != null) {
        SectionLabel(stringResource(R.string.settings_group_tools))
        val toolsEntries = buildList {
            onOpenManualScrobble?.let { open ->
                add(
                    ListGroupEntry(
                        icon = Icons.Filled.MusicNote,
                        title = stringResource(R.string.settings_row_manual_scrobble),
                        onClick = open,
                    ),
                )
            }
            onOpenAlbumlessTracks?.let { open ->
                add(
                    ListGroupEntry(
                        icon = Icons.Filled.Album,
                        title = stringResource(R.string.settings_row_albumless_tracks),
                        onClick = open,
                    ),
                )
            }
        }
        ListGroup(entries = toolsEntries, firstTone = 5)
    }

    SectionLabel(stringResource(R.string.settings_group_appearance))
    ListGroup(
        entries = listOf(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.Star,
                    title = stringResource(R.string.settings_open_appearance),
                    summary = stringResource(R.string.settings_row_appearance_grouped_summary),
                    onClick = { onOpenSection(SettingsSection.APPEARANCE) },
                ),
                SettingsSection.APPEARANCE,
            ),
        ),
        firstTone = 7,
    )

    SectionLabel(stringResource(R.string.settings_group_screens))
    ListGroup(
        entries = listOf(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.DateRange,
                    title = stringResource(R.string.settings_row_screens),
                    summary = stringResource(R.string.settings_row_screens_summary),
                    onClick = { onOpenSection(SettingsSection.SCREENS) },
                ),
                SettingsSection.SCREENS,
            ),
        ),
        firstTone = 10,
    )

    SectionLabel(stringResource(R.string.settings_group_data))
    ListGroup(
        entries = listOf(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.Delete,
                    title = stringResource(R.string.settings_row_data_grouped),
                    summary = stringResource(R.string.settings_row_data_grouped_summary),
                    onClick = { onOpenSection(SettingsSection.DATA) },
                ),
                SettingsSection.DATA,
            ),
        ),
        firstTone = 11,
    )

    SectionLabel(stringResource(R.string.settings_group_about))
    val systemEntries = buildList {
        add(
            select(
                ListGroupEntry(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.settings_about_title),
                    summary = stringResource(R.string.settings_about_summary, versionName),
                    onClick = { onOpenSection(SettingsSection.ABOUT) },
                ),
                SettingsSection.ABOUT,
            ),
        )
        onOpenOnboarding?.let { open ->
            add(
                ListGroupEntry(
                    icon = Icons.Filled.PlayArrow,
                    title = stringResource(R.string.settings_row_onboarding),
                    summary = stringResource(R.string.settings_onboarding_summary),
                    onClick = open,
                ),
            )
        }
    }
    ListGroup(entries = systemEntries, firstTone = 12)
}

@Composable
private fun ConnectionSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
    onBack: (() -> Unit)?,
    bottomInset: androidx.compose.ui.unit.Dp,
    openProfileId: String?,
    profileTab: ConnectionProfileTab,
    onOpenProfile: (String) -> Unit,
    onCloseProfile: () -> Unit,
    onSelectProfileTab: (ConnectionProfileTab) -> Unit,
    onRequestHttpLogin: () -> Unit,
) {
    val openProfile = openProfileId?.let { id ->
        state.profiles.firstOrNull { it.id == id }
    }
    LaunchedEffect(openProfileId, state.profiles) {
        if (openProfileId != null && state.profiles.isNotEmpty() && openProfile == null) {
            onCloseProfile()
        }
    }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val profileProgress = remember {
        Animatable(if (openProfileId != null) 1f else 0f)
    }
    var displayedProfileId by remember { mutableStateOf(openProfileId) }
    val displayedProfile = displayedProfileId?.let { id ->
        state.profiles.firstOrNull { it.id == id }
    }
    LaunchedEffect(openProfileId) {
        if (openProfileId != null) {
            val wasShowing = displayedProfileId != null
            displayedProfileId = openProfileId
            if (!animationsEnabled) {
                profileProgress.snapTo(1f)
            } else {
                if (!wasShowing) profileProgress.snapTo(0f)
                profileProgress.animateTo(1f, settingsOverlayMotionSpec())
            }
        } else if (displayedProfileId != null) {
            if (!animationsEnabled) {
                profileProgress.snapTo(0f)
            } else {
                profileProgress.animateTo(0f, settingsOverlayMotionSpec())
            }
            displayedProfileId = null
        }
    }
    val profileOpen = openProfile != null
    // Retroceso predictivo del sistema dentro de un perfil: la vista previa descubre la lista
    // de perfiles y al confirmar se vuelve a Conexión con la animación de caída.
    PredictiveBackHandler(enabled = profileOpen) { backEvent ->
        if (profileOpen) {
            try {
                backEvent.collect { event ->
                    if (animationsEnabled) {
                        profileProgress.snapTo(settingsBackProgressToOverlay(event.progress))
                    }
                }
                onCloseProfile()
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    if (animationsEnabled) {
                        profileProgress.animateTo(1f, settingsOverlayMotionSpec())
                    } else {
                        profileProgress.snapTo(1f)
                    }
                }
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (displayedProfile != null) {
                        if (animationsEnabled) {
                            Modifier.drawWithContent {
                                val clipTop = settingsMainClipTopY(
                                    overlayProgress = profileProgress.value,
                                    heightPx = size.height,
                                )
                                when {
                                    clipTop <= 0f -> drawContent()
                                    clipTop < size.height -> clipRect(
                                        left = 0f,
                                        top = clipTop,
                                        right = size.width,
                                        bottom = size.height,
                                    ) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                        } else {
                            Modifier.graphicsLayer {
                                alpha = settingsMainFadeAlpha(profileProgress.value)
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (displayedProfile != null) {
                        Modifier
                            .clearAndSetSemantics {}
                            .pointerInput(displayedProfileId) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
        ) {
            ConnectionProfilesPage(
                state = state,
                viewModel = viewModel,
                onBack = onBack,
                bottomInset = bottomInset,
                onOpenProfile = onOpenProfile,
            )
        }
        if (displayedProfile != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (animationsEnabled) {
                            settingsOverlayOffsetY(profileProgress.value, size.height)
                        } else {
                            0f
                        }
                        alpha = if (animationsEnabled) 1f else profileProgress.value
                    },
            ) {
                ConnectionProfilePage(
                    profile = displayedProfile,
                    profileTab = profileTab,
                    state = state,
                    viewModel = viewModel,
                    isHttp = isHttp,
                    serverUrlValid = serverUrlValid,
                    showServerUrlError = showServerUrlError,
                    bottomInset = bottomInset,
                    onBack = onCloseProfile,
                    onSelectProfileTab = onSelectProfileTab,
                    onRequestHttpLogin = onRequestHttpLogin,
                )
            }
        }
    }
    ConnectionProfileDialogs(state = state, viewModel = viewModel)
}

@Composable
private fun ConnectionProfilesPage(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onBack: (() -> Unit)?,
    bottomInset: androidx.compose.ui.unit.Dp,
    onOpenProfile: (String) -> Unit,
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
            title = stringResource(R.string.settings_label_connection),
            onBack = onBack,
        )
        SectionLabel(stringResource(R.string.settings_profiles_title))
        val canDelete = canDeleteProfile(state.profiles)
        ListGroup(
            entries = state.profiles.map { profile ->
                ListGroupEntry(
                    icon = Icons.Filled.Dns,
                    title = profile.name,
                    summary = if (profile.active) {
                        "${stringResource(R.string.settings_profiles_active)} · ${profile.url}"
                    } else {
                        profile.url
                    },
                    onClick = {
                        if (!profile.active) viewModel.selectProfile(profile.id)
                        onOpenProfile(profile.id)
                    },
                    containerColor = if (profile.active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        null
                    },
                    contentColor = if (profile.active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        null
                    },
                    titleMaxLines = Int.MAX_VALUE,
                    summaryMaxLines = Int.MAX_VALUE,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.openRenameProfileDialog(profile.id) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.settings_profiles_rename),
                                )
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { viewModel.requestDeleteProfile(profile.id) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.settings_profiles_delete),
                                    )
                                }
                            }
                        }
                    },
                )
            },
        )
        FilledTonalButton(
            onClick = viewModel::openAddProfileDialog,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_profiles_add),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (state.profileNotice) {
            Text(
                text = stringResource(R.string.settings_profiles_switched),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ConnectionProfilePage(
    profile: ServerProfileItem,
    profileTab: ConnectionProfileTab,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
    bottomInset: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onSelectProfileTab: (ConnectionProfileTab) -> Unit,
    onRequestHttpLogin: () -> Unit,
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
            title = profile.name,
            onBack = onBack,
        )
        TonalCard {
            OptionToggleGroup(
                labels = ConnectionProfileTab.entries.map { stringResource(it.labelRes) },
                selectedIndex = profileTab.ordinal,
                onSelect = { index ->
                    ConnectionProfileTab.entries.getOrNull(index)?.let(onSelectProfileTab)
                },
            )
        }
        when (profileTab) {
            ConnectionProfileTab.SERVER -> ProfileServerSettingsContent(
                state = state,
                viewModel = viewModel,
                isHttp = isHttp,
                serverUrlValid = serverUrlValid,
                showServerUrlError = showServerUrlError,
            )

            ConnectionProfileTab.HEADERS -> HeadersSettingsContent(
                state = state,
                viewModel = viewModel,
            )

            ConnectionProfileTab.ADMIN -> AdminSettingsContent(
                state = state,
                viewModel = viewModel,
                isHttp = isHttp,
                serverUrlValid = serverUrlValid,
                onRequestHttpLogin = onRequestHttpLogin,
            )
        }
    }
}

@Composable
private fun ConnectionProfileDialogs(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    if (state.showProfileDialog) {
        ConfirmDialog(
            onDismissRequest = viewModel::dismissProfileDialog,
            title = stringResource(
                if (state.editingProfileId == null) {
                    R.string.settings_profiles_new_title
                } else {
                    R.string.settings_profiles_edit_title
                },
            ),
            confirmLabel = stringResource(R.string.settings_profiles_save),
            dismissLabel = stringResource(R.string.settings_profiles_cancel),
            onConfirm = viewModel::saveProfileDialog,
            onDismiss = viewModel::dismissProfileDialog,
            icon = Icons.Filled.Edit,
            content = {
                OutlinedTextField(
                    value = state.profileNameInput,
                    onValueChange = viewModel::onProfileNameChange,
                    label = { Text(stringResource(R.string.settings_profiles_name)) },
                    isError = state.profileDialogError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.editingProfileId == null) {
                    OutlinedTextField(
                        value = state.profileUrlInput,
                        onValueChange = viewModel::onProfileUrlChange,
                        label = { Text(stringResource(R.string.settings_profiles_url)) },
                        placeholder = { Text(stringResource(R.string.settings_server_url_hint)) },
                        isError = state.profileDialogError,
                        supportingText = if (state.profileDialogError) {
                            { Text(stringResource(R.string.settings_profiles_invalid)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }

    state.pendingDeleteProfileId?.let { deleteId ->
        val profileName = state.profiles.firstOrNull { it.id == deleteId }?.name ?: deleteId
        ConfirmDialog(
            onDismissRequest = viewModel::dismissDeleteProfile,
            title = stringResource(R.string.settings_profiles_delete_title),
            message = stringResource(R.string.settings_profiles_delete_message, profileName),
            confirmLabel = stringResource(R.string.settings_profiles_delete_confirm),
            dismissLabel = stringResource(R.string.settings_profiles_cancel),
            onConfirm = viewModel::confirmDeleteProfile,
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }
}

@Composable
internal fun ProfileServerSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
) {
    SectionLabel(stringResource(R.string.settings_label_connection))
    TonalCard {
        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = viewModel::onServerUrlChange,
            label = { Text(stringResource(R.string.settings_server_url)) },
            placeholder = { Text(stringResource(R.string.settings_server_url_hint)) },
            isError = showServerUrlError,
            supportingText = if (showServerUrlError) {
                { Text(stringResource(R.string.settings_server_url_invalid)) }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.apiKeyInput,
            onValueChange = viewModel::onApiKeyChange,
            label = { Text(stringResource(R.string.settings_api_key)) },
            supportingText = if (!state.hasSavedApiKey) {
                { Text(stringResource(R.string.settings_api_key_not_saved)) }
            } else {
                null
            },
            trailingIcon = if (state.hasSavedApiKey) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.settings_api_key_saved_icon),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (isHttp) {
        SettingsInfoCard(
            text = stringResource(R.string.settings_http_warning),
            tone = SettingsInfoTone.WARNING,
        )
    }

    SectionLabel(stringResource(R.string.settings_label_images))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.settings_external_images_title),
                summary = stringResource(R.string.settings_external_images_summary),
                titleMaxLines = Int.MAX_VALUE,
                summaryMaxLines = Int.MAX_VALUE,
                badgeShape = badgeShapeFor(4),
                tone = badgeToneFor(4),
                switchChecked = state.externalImagesEnabled,
                onSwitchChange = viewModel::setExternalImagesEnabled,
            ),
        ),
    )
    when (val connection = state.connectionState) {
        ConnectionState.Idle, ConnectionState.Testing -> Unit
        ConnectionState.Ok -> ResultText(stringResource(R.string.settings_test_ok))
        ConnectionState.AuthFailed -> ResultText(
            stringResource(R.string.settings_test_auth),
            isError = true,
        )
        ConnectionState.ProxyAuthRequired -> ResultText(
            stringResource(R.string.settings_test_proxy_auth),
            isError = true,
        )
        is ConnectionState.ServerError -> ResultText(
            stringResource(R.string.settings_test_server_error, connection.statusCode),
            isError = true,
        )
        ConnectionState.NetworkError -> ResultText(
            stringResource(R.string.settings_test_network),
            isError = true,
        )
        ConnectionState.InvalidUrl -> ResultText(
            stringResource(R.string.settings_test_invalid_url),
            isError = true,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = viewModel::testConnection,
            enabled = serverUrlValid && state.connectionState != ConnectionState.Testing,
            modifier = Modifier
                .weight(1f)
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_test),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        Button(
            onClick = viewModel::save,
            enabled = serverUrlValid,
            modifier = Modifier
                .weight(1f)
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_save),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }
    if (state.savedNotice) {
        Text(
            text = stringResource(R.string.settings_saved),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun HeadersSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    SectionLabel(stringResource(R.string.settings_headers_title))
    if (state.unreadableHeadersCount > 0) {
        SettingsInfoCard(
            text = stringResource(
                R.string.settings_headers_unreadable,
                state.unreadableHeadersCount,
            ),
            tone = SettingsInfoTone.WARNING,
        )
    }
    TonalCard {
        if (state.headers.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_headers_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.headers.forEachIndexed { index, header ->
            HeaderEditor(
                header = header,
                onNameChange = { viewModel.onHeaderNameChange(index, it) },
                onValueChange = { viewModel.onHeaderValueChange(index, it) },
                onRemove = { viewModel.removeHeader(index) },
            )
        }
        Button(
            onClick = viewModel::addHeader,
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(stringResource(R.string.settings_header_add))
        }
    }

    TonalCard {
        OutlinedTextField(
            value = state.basicUserInput,
            onValueChange = viewModel::onBasicUserChange,
            label = { Text(stringResource(R.string.settings_basic_user)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.basicPasswordInput,
            onValueChange = viewModel::onBasicPasswordChange,
            label = { Text(stringResource(R.string.settings_basic_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = viewModel::addBasicAuthHeader,
            enabled = state.basicUserInput.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(stringResource(R.string.settings_basic_add))
        }
    }
}

@Composable
internal fun AdminSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    onRequestHttpLogin: () -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_admin_title))
    if (isHttp) {
        SettingsInfoCard(
            text = stringResource(R.string.settings_admin_http_warning),
            tone = SettingsInfoTone.WARNING,
        )
    }
    TonalCard {
        OutlinedTextField(
            value = state.adminPasswordInput,
            onValueChange = viewModel::onAdminPasswordChange,
            label = { Text(stringResource(R.string.settings_admin_password)) },
            supportingText = if (state.hasSavedAdminPassword && state.adminPasswordInput.isEmpty()) {
                { Text(stringResource(R.string.settings_admin_password_saved_help)) }
            } else {
                null
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Check,
                title = stringResource(R.string.settings_admin_remember),
                titleMaxLines = Int.MAX_VALUE,
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
                switchChecked = state.adminRememberPassword,
                onSwitchChange = viewModel::onAdminRememberChange,
            ),
        ),
    )
    TonalCard {
        if (!state.hasSavedAdminPassword) {
            Text(
                text = stringResource(
                    if (state.adminState == AdminUiState.Active) {
                        R.string.settings_admin_active_not_saved
                    } else {
                        R.string.settings_admin_not_saved
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.adminState == AdminUiState.Active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Button(
            onClick = { if (isHttp) onRequestHttpLogin() else viewModel.loginAdmin() },
            enabled = serverUrlValid &&
                state.adminPasswordInput.isNotEmpty() &&
                state.adminState != AdminUiState.LoggingIn,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_admin_login),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (state.hasSavedAdminPassword || state.adminState == AdminUiState.Active) {
            FilledTonalButton(
                onClick = viewModel::logoutAdmin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(R.string.settings_admin_logout),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
        }
        when (val adminState = state.adminState) {
            AdminUiState.Idle -> Unit
            AdminUiState.LoggingIn -> ResultText(stringResource(R.string.settings_admin_logging_in))
            AdminUiState.Active -> ResultText(stringResource(R.string.settings_admin_active))
            AdminUiState.LoggedOut -> ResultText(stringResource(R.string.settings_admin_logged_out))
            AdminUiState.AccessDenied -> ResultText(
                stringResource(R.string.settings_admin_access_denied),
                isError = true,
            )
            AdminUiState.NetworkError -> ResultText(
                stringResource(R.string.settings_admin_network),
                isError = true,
            )
            AdminUiState.Invalid -> ResultText(
                stringResource(R.string.settings_admin_invalid),
                isError = true,
            )
            is AdminUiState.ServerError -> ResultText(
                stringResource(R.string.settings_admin_server_error, adminState.statusCode),
                isError = true,
            )
        }
    }
}

@Composable
private fun ScrobblingSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    SectionLabel(stringResource(R.string.settings_scrobble_section))
    TonalCard {
        val fractionOptions = listOf(0.25, 0.5, 0.75, 0.9).map { value ->
            value to stringResource(R.string.settings_percent, (value * 100).roundToInt())
        }
        val linkedFraction = fractionOptions
            .minByOrNull { kotlin.math.abs(it.first - state.scrobbleFraction) }
            ?.first ?: state.scrobbleFraction
        Text(
            text = stringResource(R.string.settings_scrobble_fraction_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OptionToggleGroup(
            labels = fractionOptions.map { it.second },
            selectedIndex = fractionOptions.indexOfFirst { it.first == linkedFraction }
                .coerceAtLeast(0),
            onSelect = { index ->
                viewModel.setScrobbleFraction(fractionOptions[index].first)
            },
        )
    }
    TonalCard {
        val durationOptions = listOf(15, 30, 45, 60).map { seconds ->
            seconds to stringResource(R.string.settings_seconds_short, seconds)
        }
        val linkedDuration = durationOptions
            .minByOrNull { kotlin.math.abs(it.first - state.minTrackDurationSeconds) }
            ?.first ?: state.minTrackDurationSeconds
        Text(
            text = stringResource(R.string.settings_scrobble_duration_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OptionToggleGroup(
            labels = durationOptions.map { it.second },
            selectedIndex = durationOptions.indexOfFirst { it.first == linkedDuration }
                .coerceAtLeast(0),
            onSelect = { index ->
                viewModel.setMinTrackDurationSeconds(durationOptions[index].first)
            },
        )
    }
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.PlayArrow,
                title = stringResource(R.string.settings_ignore_remote_title),
                summary = stringResource(R.string.settings_ignore_remote_summary),
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
                switchChecked = state.ignoreRemotePlayback,
                onSwitchChange = viewModel::setIgnoreRemotePlayback,
            ),
        ),
    )
}

@Composable
private fun AppsSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val appsHandle = rememberInstalledApps()
    val tabs = AppsFilterTab.entries
    var selectedTabName by rememberSaveable { mutableStateOf(AppsFilterTab.ALLOWED.name) }
    val selectedTab = runCatching { AppsFilterTab.valueOf(selectedTabName) }
        .getOrDefault(AppsFilterTab.ALLOWED)
    SectionLabel(stringResource(R.string.settings_apps_section))
    TonalCard {
        OptionToggleGroup(
            labels = tabs.map { tab -> stringResource(tab.labelRes) },
            selectedIndex = selectedTab.ordinal,
            onSelect = { index -> selectedTabName = tabs[index].name },
        )
        when (selectedTab) {
            AppsFilterTab.ALLOWED -> AppSelector(
                selected = state.allowedApps,
                onSelectionChange = viewModel::onAllowedAppsChange,
                appsState = appsHandle.state,
                onReload = appsHandle.reload,
                multiple = true,
                limitToPlayerPreview = true,
            )

            AppsFilterTab.BLOCKED -> AppSelector(
                selected = state.blockedApps,
                onSelectionChange = viewModel::onBlockedAppsChange,
                appsState = appsHandle.state,
                onReload = appsHandle.reload,
                multiple = true,
                limitToPlayerPreview = true,
            )
        }
    }
    TonalCard {
        Button(
            onClick = viewModel::saveApps,
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(stringResource(R.string.rules_apps_save))
        }
    }
    if (state.appsSavedNotice) {
        SettingsInfoCard(text = stringResource(R.string.settings_saved))
    }
}

@Composable
private fun NavigationSettingsContent(
    appearance: AppearanceOptions,
    appearanceViewModel: AppearanceViewModel,
) {
    SectionLabel(stringResource(R.string.settings_nav_bar_section))
    OptionCardGroup {
        OptionCard(
            icon = Icons.Filled.Navigation,
            title = stringResource(R.string.settings_nav_style_label),
            summary = stringResource(R.string.settings_nav_style_summary),
            shape = optionCardShape(0, 2),
            badgeShape = badgeShapeFor(0),
            tone = badgeToneFor(0),
        ) {
            OptionToggleGroup(
                labels = listOf(
                    stringResource(R.string.settings_nav_style_capsule),
                    stringResource(R.string.settings_nav_style_legacy),
                ),
                selectedIndex = appearance.navBarStyle.ordinal,
                onSelect = { index ->
                    appearanceViewModel.onNavBarStyleChange(NavBarStyle.entries[index])
                },
            )
        }
        OptionCard(
            icon = Icons.Filled.Palette,
            title = stringResource(R.string.settings_nav_tone_label),
            summary = stringResource(R.string.settings_nav_tone_summary),
            shape = optionCardShape(1, 2),
            badgeShape = badgeShapeFor(1),
            tone = badgeToneFor(1),
        ) {
            OptionToggleGroup(
                labels = listOf(
                    stringResource(R.string.settings_nav_tone_tonal),
                    stringResource(R.string.settings_nav_tone_primary),
                    stringResource(R.string.settings_nav_tone_secondary),
                ),
                selectedIndex = appearance.navBarTone.ordinal,
                onSelect = { index ->
                    appearanceViewModel.onNavBarToneChange(NavBarTone.entries[index])
                },
            )
        }
    }
    SectionLabel(stringResource(R.string.settings_nav_labels_section))
    OptionCardGroup {
        OptionCard(
            icon = Icons.AutoMirrored.Filled.Label,
            title = stringResource(R.string.settings_nav_labels_label),
            summary = stringResource(R.string.settings_nav_labels_summary),
            shape = optionCardShape(0, 1),
            badgeShape = badgeShapeFor(2),
            tone = badgeToneFor(2),
        ) {
            OptionToggleGroup(
                labels = listOf(
                    stringResource(R.string.settings_nav_labels_auto),
                    stringResource(R.string.settings_nav_labels_always),
                    stringResource(R.string.settings_nav_labels_active_only),
                    stringResource(R.string.settings_nav_labels_never),
                ),
                selectedIndex = appearance.tabLabelMode.ordinal,
                onSelect = { index ->
                    appearanceViewModel.onTabLabelModeChange(TabLabelMode.entries[index])
                },
            )
        }
    }
    SectionLabel(stringResource(R.string.settings_nav_scroll_section))
    OptionCardGroup {
        val hideNavInteraction = remember { MutableInteractionSource() }
        val indication = LocalIndication.current
        val hideNavShape = optionCardShape(0, 1)
        OptionCard(
            icon = Icons.Filled.VisibilityOff,
            title = stringResource(R.string.settings_nav_hide_label),
            summary = stringResource(R.string.settings_nav_hide_summary),
            shape = hideNavShape,
            badgeShape = badgeShapeFor(3),
            tone = badgeToneFor(3),
            interactionSource = hideNavInteraction,
            modifier = Modifier.toggleable(
                value = appearance.hideNavOnScroll,
                role = Role.Switch,
                interactionSource = hideNavInteraction,
                indication = indication,
                onValueChange = appearanceViewModel::onHideNavOnScrollChange,
            ),
            trailing = {
                Switch(
                    checked = appearance.hideNavOnScroll,
                    onCheckedChange = null,
                )
            },
        )
    }
    if (appearance.navBarStyle == NavBarStyle.CAPSULE) {
        SectionLabel(stringResource(R.string.settings_nav_preview_section))
        OptionCard(
            icon = Icons.Filled.Visibility,
            title = stringResource(R.string.settings_nav_preview),
            summary = stringResource(R.string.settings_nav_preview_summary),
            shape = optionCardShape(0, 1),
            badgeShape = badgeShapeFor(4),
            tone = badgeToneFor(4),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CapsuleNavBar(
                    selectedPosition = { mainTabIndex(NavRoutes.HOME)?.toFloat() ?: 0f },
                    labelMode = appearance.tabLabelMode,
                    ultraNarrow = false,
                    onTabClick = {},
                    tone = appearance.navBarTone,
                    maxWidth = 340.dp,
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettingsContent(
    appearance: AppearanceOptions,
    appearanceViewModel: AppearanceViewModel,
    animationsEnabled: Boolean,
    onOpenColorSettings: () -> Unit,
) {
    AppearanceOptionsContent(
        options = appearance,
        animationsEnabled = animationsEnabled,
        onOpenColorSettings = onOpenColorSettings,
        onThemeModeChange = appearanceViewModel::onThemeModeChange,
        onShapeIntensityChange = appearanceViewModel::onShapeIntensityChange,
        onDensityScaleChange = appearanceViewModel::onDensityScaleChange,
        onTextScaleChange = appearanceViewModel::onTextScaleChange,
        onSpringIntensityChange = appearanceViewModel::onSpringIntensityChange,
        onAmbientBackgroundChange = appearanceViewModel::onAmbientBackgroundChange,
        onAmbientSpeedChange = appearanceViewModel::onAmbientSpeedChange,
        onFestiveModeChange = appearanceViewModel::onFestiveModeChange,
        onAmbientFigureCountChange = appearanceViewModel::onAmbientFigureCountChange,
        onSnowflakeMultiplierChange = appearanceViewModel::onSnowflakeMultiplierChange,
        onAmbientScaleChange = appearanceViewModel::onAmbientScaleChange,
        onAmbientOpacityChange = appearanceViewModel::onAmbientOpacityChange,
        onAmbientRotationSpeedChange = appearanceViewModel::onAmbientRotationSpeedChange,
        onAmbientRotationDirectionChange = appearanceViewModel::onAmbientRotationDirectionChange,
        onAmbientSwayChange = appearanceViewModel::onAmbientSwayChange,
        onSnowflakeDropSpeedChange = appearanceViewModel::onSnowflakeDropSpeedChange,
        onSnowflakeStyleChange = appearanceViewModel::onSnowflakeStyleChange,
        onHapticStrengthChange = appearanceViewModel::onHapticStrengthChange,
        onAmbientFpsChange = appearanceViewModel::onAmbientFpsChange,
        showAmbient = false,
    )
}

@Composable
private fun AppearanceColorSettingsContent(
    appearance: AppearanceOptions,
    appearanceViewModel: AppearanceViewModel,
    onOpenCustomTheme: () -> Unit,
) {
    AppearanceColorContent(
        options = appearance,
        onColorModeChange = appearanceViewModel::onColorModeChange,
        onOpenCustomTheme = onOpenCustomTheme,
    )
}

@Composable
private fun AmbientSettingsContent(
    appearance: AppearanceOptions,
    appearanceViewModel: AppearanceViewModel,
    animationsEnabled: Boolean,
) {
    AppearanceOptionsContent(
        options = appearance,
        animationsEnabled = animationsEnabled,
        onOpenColorSettings = {},
        onThemeModeChange = appearanceViewModel::onThemeModeChange,
        onShapeIntensityChange = appearanceViewModel::onShapeIntensityChange,
        onDensityScaleChange = appearanceViewModel::onDensityScaleChange,
        onTextScaleChange = appearanceViewModel::onTextScaleChange,
        onSpringIntensityChange = appearanceViewModel::onSpringIntensityChange,
        onAmbientBackgroundChange = appearanceViewModel::onAmbientBackgroundChange,
        onAmbientSpeedChange = appearanceViewModel::onAmbientSpeedChange,
        onFestiveModeChange = appearanceViewModel::onFestiveModeChange,
        onAmbientFigureCountChange = appearanceViewModel::onAmbientFigureCountChange,
        onSnowflakeMultiplierChange = appearanceViewModel::onSnowflakeMultiplierChange,
        onAmbientScaleChange = appearanceViewModel::onAmbientScaleChange,
        onAmbientOpacityChange = appearanceViewModel::onAmbientOpacityChange,
        onAmbientRotationSpeedChange = appearanceViewModel::onAmbientRotationSpeedChange,
        onAmbientRotationDirectionChange = appearanceViewModel::onAmbientRotationDirectionChange,
        onAmbientSwayChange = appearanceViewModel::onAmbientSwayChange,
        onSnowflakeDropSpeedChange = appearanceViewModel::onSnowflakeDropSpeedChange,
        onSnowflakeStyleChange = appearanceViewModel::onSnowflakeStyleChange,
        onHapticStrengthChange = appearanceViewModel::onHapticStrengthChange,
        onAmbientFpsChange = appearanceViewModel::onAmbientFpsChange,
        showPreview = false,
        showBaseAppearance = false,
        showAmbientSectionLabel = false,
    )
}

@Composable
private fun ScreensSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    SectionLabel(stringResource(R.string.settings_screens_section))
    TonalCard {
        Text(
            text = stringResource(R.string.settings_screens_home_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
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
            selected = HomePulsePeriod.fromName(state.homePulsePeriod),
            onSelect = { viewModel.setHomePulsePeriod(it.name) },
        )
    }
    TonalCard {
        val selectedPeriod = ChartPeriod.entries
            .firstOrNull { it.name == state.chartPeriod } ?: ChartPeriod.WEEK
        val selectedEntity = ChartEntity.entries
            .firstOrNull { it.name == state.chartEntity } ?: ChartEntity.ARTISTS
        Text(
            text = stringResource(R.string.settings_screens_charts_period_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        PeriodDropdown(
            options = ChartPeriod.entries.map { period ->
                PeriodOption(
                    value = period,
                    label = stringResource(chartPeriodLabelRes(period)),
                    icon = when (period) {
                        ChartPeriod.TODAY -> Icons.Filled.Today
                        ChartPeriod.WEEK -> Icons.Filled.ViewWeek
                        ChartPeriod.MONTH -> Icons.Filled.CalendarMonth
                        ChartPeriod.YEAR -> Icons.Filled.DateRange
                        ChartPeriod.ALL -> Icons.Filled.AllInclusive
                    },
                )
            },
            selected = selectedPeriod,
            onSelect = { viewModel.setChartPeriod(it.name) },
        )
        OptionSelectorContent(
            title = stringResource(R.string.settings_screens_charts_entity_label),
            options = ChartEntity.entries.map { entity ->
                entity.name to stringResource(chartEntityLabelRes(entity))
            },
            selected = selectedEntity.name,
            onSelect = viewModel::setChartEntity,
            icons = ChartEntity.entries.map { entity ->
                when (entity) {
                    ChartEntity.ARTISTS -> Icons.Filled.Person
                    ChartEntity.ALBUMS -> Icons.Filled.Album
                    ChartEntity.TRACKS -> Icons.Filled.MusicNote
                }
            },
        )
    }
}

private fun chartPeriodLabelRes(period: ChartPeriod): Int = when (period) {
    ChartPeriod.TODAY -> R.string.charts_period_today
    ChartPeriod.WEEK -> R.string.charts_period_week
    ChartPeriod.MONTH -> R.string.charts_period_month
    ChartPeriod.YEAR -> R.string.charts_period_year
    ChartPeriod.ALL -> R.string.charts_period_all
}

private fun chartEntityLabelRes(entity: ChartEntity): Int = when (entity) {
    ChartEntity.ARTISTS -> R.string.charts_entity_artists
    ChartEntity.ALBUMS -> R.string.charts_entity_albums
    ChartEntity.TRACKS -> R.string.charts_entity_tracks
}

@Composable
private fun DataSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onRequestClearQueue: () -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_data_section))
    OptionCardGroup {
    OptionCard(
        icon = Icons.Filled.Delete,
        title = stringResource(R.string.settings_data_cache_label),
        summary = stringResource(
            R.string.settings_data_cache_summary,
            state.cacheEntries,
            cacheSizeText(state.cacheBytes),
        ),
        shape = optionCardShape(0, 2),
        badgeShape = badgeShapeFor(0),
        tone = badgeToneFor(0),
    ) {
        Button(
            onClick = viewModel::clearViewerCache,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_data_cache_clear),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (state.cacheClearedNotice) {
            Text(
                text = stringResource(R.string.settings_data_cache_cleared),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    OptionCard(
        icon = Icons.AutoMirrored.Filled.List,
        title = stringResource(R.string.settings_data_queue_label),
        summary = stringResource(R.string.settings_data_queue_summary, state.queueCount),
        shape = optionCardShape(1, 2),
        badgeShape = badgeShapeFor(1),
        tone = badgeToneFor(1),
    ) {
        FilledTonalButton(
            onClick = onRequestClearQueue,
            enabled = state.queueCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_data_queue_clear),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (state.queueClearedNotice) {
            Text(
                text = stringResource(R.string.settings_data_queue_cleared),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    }
}

@Composable
private fun cacheSizeText(bytes: Long): String = when {
    bytes >= 1024L * 1024L ->
        stringResource(R.string.settings_size_mb, bytes / (1024.0 * 1024.0))

    bytes >= 1024L -> stringResource(R.string.settings_size_kb, bytes / 1024.0)
    else -> stringResource(R.string.settings_size_bytes, bytes)
}

@Composable
private fun BackupSettingsContent(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var includeApiKey by rememberSaveable { mutableStateOf(false) }
    var exportNotice by rememberSaveable { mutableStateOf(false) }
    var exportError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingYaml by remember { mutableStateOf<String?>(null) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var importModeName by rememberSaveable { mutableStateOf(ImportMode.REPLACE.name) }
    val importMode = runCatching { ImportMode.valueOf(importModeName) }
        .getOrDefault(ImportMode.REPLACE)
    var importMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val yaml = pendingYaml
        pendingYaml = null
        if (uri != null && yaml != null) {
            scope.launch {
                val written = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(yaml.toByteArray(Charsets.UTF_8))
                        } ?: error("No se pudo abrir el archivo")
                    }
                }.isSuccess
                exportNotice = written
                exportError = if (written) {
                    null
                } else {
                    resources.getString(R.string.settings_export_file_error)
                }
            }
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() } ?: error("No se pudo abrir el archivo")
                    }
                }
                result.onSuccess { text ->
                    importText = text
                    importError = null
                    importMessage = null
                }.onFailure {
                    importError = resources.getString(R.string.settings_import_file_error)
                    importMessage = null
                }
            }
        }
    }

    SectionLabel(stringResource(R.string.settings_label_backup_export))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Check,
                title = stringResource(R.string.settings_export_include_key),
                badgeShape = badgeShapeFor(0),
                tone = badgeToneFor(0),
                switchChecked = includeApiKey,
                onSwitchChange = { includeApiKey = it },
            ),
        ),
    )
    TonalCard {
        FilledTonalButton(
            onClick = {
                exportNotice = false
                exportError = null
                scope.launch {
                    pendingYaml = viewModel.exportYaml(includeApiKey)
                    exportLauncher.launch("majoscrobbler-backup.yaml")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_export),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (exportNotice) {
            ResultText(stringResource(R.string.settings_export_saved))
        }
        exportError?.let { ResultText(it, isError = true) }
    }
    SectionLabel(stringResource(R.string.settings_label_backup_import))
    TonalCard {
        FilledTonalButton(
            onClick = { showImport = !showImport },
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.settings_import),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        if (showImport) {
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it; importError = null; importMessage = null },
                label = { Text(stringResource(R.string.settings_import_text)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
            )
            OptionToggleGroup(
                labels = listOf(
                    stringResource(R.string.settings_import_replace),
                    stringResource(R.string.settings_import_merge),
                ),
                selectedIndex = if (importMode == ImportMode.REPLACE) 0 else 1,
                onSelect = { index ->
                    importModeName = if (index == 0) {
                        ImportMode.REPLACE.name
                    } else {
                        ImportMode.MERGE.name
                    }
                },
            )
            CompactButtonRow(
                firstLabel = stringResource(R.string.settings_import_from_file),
                secondLabel = stringResource(R.string.settings_import_confirm),
                onFirst = { importFileLauncher.launch(arrayOf("*/*")) },
                onSecond = {
                    scope.launch {
                        when (val outcome = viewModel.importYaml(importText, importMode)) {
                            is ImportOutcome.Success -> {
                                importMessage = resources.getString(
                                    R.string.settings_import_success,
                                    outcome.ruleCount,
                                )
                                importError = null
                                importText = ""
                            }

                            is ImportOutcome.Error -> {
                                importError = outcome.message
                                importMessage = null
                            }
                        }
                    }
                },
            )
            importMessage?.let { ResultText(it) }
            importError?.let { ResultText(it, isError = true) }
        }
    }
    SectionLabel(stringResource(R.string.settings_pending_jsonl_title))
    TonalCard {
        PendingQueueTransfer(
            exportJsonl = viewModel::exportPendingJsonl,
            importJsonl = viewModel::importPendingJsonl,
        )
    }
}

@Composable
private fun AboutSettingsContent(
    versionName: String,
) {
    val uriHandler = LocalUriHandler.current
    val repositoryUrl = "https://github.com/ELogisss/MajoScrobbler"
    val openUrl: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TonalCard {
            Row(
                modifier = Modifier.padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrandMark(size = 56.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_version, versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_license),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        SectionLabel(stringResource(R.string.settings_about_author_section))
        ListGroup(
            entries = listOf(
                ListGroupEntry(
                    icon = Icons.Filled.Person,
                    title = "ELogisss",
                    summary = stringResource(R.string.settings_about_author_summary),
                    onClick = { openUrl("https://github.com/ELogisss") },
                ),
            ),
            firstTone = 0,
        )
        SectionLabel(stringResource(R.string.settings_about_links_section))
        ListGroup(
            entries = listOf(
                ListGroupEntry(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    title = stringResource(R.string.settings_about_github_title),
                    summary = stringResource(R.string.settings_about_github_summary),
                    onClick = { openUrl(repositoryUrl) },
                ),
                ListGroupEntry(
                    icon = Icons.Filled.Star,
                    title = stringResource(R.string.settings_about_star_title),
                    summary = stringResource(R.string.settings_about_star_summary),
                    onClick = { openUrl(repositoryUrl) },
                ),
                ListGroupEntry(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.settings_about_support_title),
                    summary = stringResource(R.string.settings_about_support_summary),
                    onClick = { openUrl("$repositoryUrl/issues") },
                ),
            ),
            firstTone = 1,
        )
        SectionLabel(stringResource(R.string.settings_about_licenses_section))
        TonalCard {
            Text(
                text = stringResource(R.string.settings_about_app_license),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            listOf(
                R.string.settings_about_dep_compose,
                R.string.settings_about_dep_material,
                R.string.settings_about_dep_kotlin,
                R.string.settings_about_dep_network,
                R.string.settings_about_dep_images,
                R.string.settings_about_dep_yaml,
                R.string.settings_about_dep_viewer,
            ).forEach { line ->
                Text(
                    text = stringResource(line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeaderEditor(
    header: HeaderDraft,
    onNameChange: (String) -> Unit,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = header.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.settings_header_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = header.value,
                onValueChange = onValueChange,
                label = { Text(stringResource(R.string.settings_header_value)) },
                singleLine = true,
                visualTransformation = if (visible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (visible) KeyboardType.Text else KeyboardType.Password,
                ),
                trailingIcon = {
                    TextButton(onClick = { visible = !visible }) {
                        Text(
                            stringResource(
                                if (visible) R.string.settings_header_hide else R.string.settings_header_show,
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRemove) {
                    Text(stringResource(R.string.settings_header_remove))
                }
            }
        }
    }
}

private fun packageVersionName(context: Context): String = runCatching {
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0),
        )
    } else {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    packageInfo.versionName
}.getOrNull() ?: "—"

@Composable
private fun ResultText(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}
