package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.TextFitProbe
import dev.elogisss.majoscrobbler.appearance.TextFitRole
import dev.elogisss.majoscrobbler.appearance.TextScaleRecommendation
import dev.elogisss.majoscrobbler.appearance.selectRecommendedTextScale
import kotlin.math.abs

private val PageHorizontalPadding = 24.dp
private val TitleLeadingSlot = 48.dp + 12.dp
private val CardHorizontalPadding = 16.dp
private val CompactRowSpacing = 8.dp
private val CompactButtonHorizontalPadding = 8.dp
private val NavHorizontalMargin = 16.dp
private val NavCapsulePadding = 8.dp
private val NavItemSpacing = 4.dp
private val NavItemMinWidth = 48.dp
private val NavLabelGap = 6.dp
private const val NAV_ITEM_COUNT = 4

private sealed interface TextScalePhase {
    data object Checking : TextScalePhase
    data class Measuring(val existingCustomScale: Float?) : TextScalePhase
    data class Applying(val recommendation: TextScaleRecommendation) : TextScalePhase
    data object Ready : TextScalePhase
}

/**
 * Espera invisiblemente al medir la escala recomendada la primera vez. Mientras mide o espera a
 * que `AppearanceOptions` refleje lo guardado, muestra el mismo indicador de carga que la app
 * ya usaba antes de arrancar, sin componer ninguna pantalla real ni provocar un parpadeo.
 */
@Composable
internal fun TextScaleRecommendationGate(
    appearance: AppearanceOptions,
    systemDensity: Density,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as MajoScrobblerApp).container.appearanceRepository
    }
    var phase by remember(repository) {
        mutableStateOf<TextScalePhase>(TextScalePhase.Checking)
    }
    LaunchedEffect(repository) {
        val state = repository.textScaleInitializationState()
        phase = if (state.initialized) {
            TextScalePhase.Ready
        } else {
            TextScalePhase.Measuring(state.existingCustomScale)
        }
    }

    when (val current = phase) {
        TextScalePhase.Checking -> LoadingScreen()
        TextScalePhase.Ready -> content()
        is TextScalePhase.Measuring -> {
            MeasureAndInitializeTextScale(
                densityScale = appearance.densityScale,
                systemDensity = systemDensity,
                existingCustomScale = current.existingCustomScale,
            ) { recommendation ->
                repository.initializeRecommendedTextScale(recommendation)
                phase = TextScalePhase.Applying(recommendation)
            }
        }

        is TextScalePhase.Applying -> {
            val target = current.recommendation
            val appearanceMatches = abs(
                appearance.recommendedTextScale - target.recommendedTextScale,
            ) <= TEXT_SCALE_EPSILON && abs(appearance.textScale - target.textScale) <= TEXT_SCALE_EPSILON
            if (appearanceMatches) {
                // En cuanto el tema ya usa lo guardado, el gate queda listo para siempre: los
                // cambios posteriores del usuario (slider de texto, YAML, etc.) no vuelven a
                // mostrar la pantalla de carga.
                LaunchedEffect(Unit) { phase = TextScalePhase.Ready }
                content()
            } else {
                LoadingScreen()
            }
        }
    }
}

private const val TEXT_SCALE_EPSILON = 0.0001f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MeasureAndInitializeTextScale(
    densityScale: Float,
    systemDensity: Density,
    existingCustomScale: Float?,
    onRecommendation: suspend (TextScaleRecommendation) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val currentDensity = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val typography = MaterialTheme.typography
    val titleStyle = typography.headlineMedium
    val tabStyle = typography.labelLarge
    val buttonStyle = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight)
    val compactButtonStyle = typography.labelMedium
    val navStyle = typography.labelLarge
    val appDensity = remember(systemDensity, densityScale) {
        Density(
            density = systemDensity.density * densityScale,
            fontScale = systemDensity.fontScale,
        )
    }
    val buttonPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight)
    val tabPadding = ToggleButtonDefaults.contentPaddingFor(ButtonDefaults.ExtraSmallContainerHeight)
    val buttonHorizontalPaddingPx = horizontalPaddingPx(buttonPadding, currentDensity, layoutDirection)
    val tabHorizontalPaddingPx = horizontalPaddingPx(tabPadding, currentDensity, layoutDirection)
    val titles = rememberTextScaleTitles()
    val tabs = rememberTextScaleTabs()
    val buttons = rememberTextScaleButtons()
    val compactButtons = listOf(
        stringResource(R.string.settings_import_from_file),
        stringResource(R.string.settings_pending_import_confirm),
    )
    val navLabels = listOf(
        stringResource(R.string.nav_home),
        stringResource(R.string.nav_charts),
        stringResource(R.string.nav_history),
        stringResource(R.string.nav_settings),
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val contentWidthPx = constraints.maxWidth.toFloat()
        LaunchedEffect(
            contentWidthPx,
            appDensity,
            layoutDirection,
            titleStyle,
            tabStyle,
            buttonStyle,
            compactButtonStyle,
            navStyle,
            titles,
            tabs,
            buttons,
            compactButtons,
            navLabels,
            buttonHorizontalPaddingPx,
            tabHorizontalPaddingPx,
            existingCustomScale,
        ) {
            val probes = buildRecommendedTextScaleProbes(
                contentWidthPx = contentWidthPx,
                appDensity = appDensity,
                titleStyle = titleStyle,
                tabStyle = tabStyle,
                buttonStyle = buttonStyle,
                compactButtonStyle = compactButtonStyle,
                navStyle = navStyle,
                titleTexts = titles,
                tabTexts = tabs,
                buttonTexts = buttons,
                compactButtonTexts = compactButtons,
                navTexts = navLabels,
                buttonHorizontalPaddingPx = buttonHorizontalPaddingPx,
                tabHorizontalPaddingPx = tabHorizontalPaddingPx,
            ) { text, style ->
                textMeasurer.measure(
                    text = text,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    density = appDensity,
                ).size.width.toFloat()
            }
            val recommendation = selectRecommendedTextScale(
                probes = probes,
                existingManualScale = existingCustomScale,
            )
            onRecommendation(recommendation)
        }
        LoadingIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

private fun horizontalPaddingPx(
    padding: PaddingValues,
    density: Density,
    layoutDirection: LayoutDirection,
): Float = with(density) {
    (padding.calculateStartPadding(layoutDirection) +
        padding.calculateEndPadding(layoutDirection)).toPx()
}

/**
 * Construye las medidas reales de las categorías de texto que deben caber en una línea. Las
 * medidas se toman a escala de texto 1.0 e incluyen el `fontScale` del sistema y la densidad de
 * la app; [selectRecommendedTextScale] prueba las candidatas en pasos del 5 %.
 */
internal fun buildRecommendedTextScaleProbes(
    contentWidthPx: Float,
    appDensity: Density,
    titleStyle: TextStyle,
    tabStyle: TextStyle,
    buttonStyle: TextStyle,
    compactButtonStyle: TextStyle,
    navStyle: TextStyle,
    titleTexts: List<String>,
    tabTexts: List<String>,
    buttonTexts: List<String>,
    compactButtonTexts: List<String>,
    navTexts: List<String>,
    buttonHorizontalPaddingPx: Float,
    tabHorizontalPaddingPx: Float,
    measureWidth: (String, TextStyle) -> Float,
): List<TextFitProbe> {
    val density = appDensity.density
    val width = contentWidthPx.coerceAtLeast(1f)
    fun dpPx(value: Float): Float = value * density

    val titleAvailable = (width - dpPx(PageHorizontalPadding.value * 2f + TitleLeadingSlot.value))
        .coerceAtLeast(1f)
    val tabAvailable = (width - dpPx(PageHorizontalPadding.value * 2f) - tabHorizontalPaddingPx)
        .coerceAtLeast(1f)
    val buttonAvailable = (
        width - dpPx(PageHorizontalPadding.value * 2f + CardHorizontalPadding.value * 2f) -
            buttonHorizontalPaddingPx
        ).coerceAtLeast(1f)
    val compactButtonAvailable = (
        (width - dpPx(
            PageHorizontalPadding.value * 2f + CardHorizontalPadding.value * 2f +
                CompactRowSpacing.value,
        )) / 2f - dpPx(CompactButtonHorizontalPadding.value * 2f)
        ).coerceAtLeast(1f)
    val navAvailable = (
        width - dpPx(NavHorizontalMargin.value * 2f) -
            dpPx(NavCapsulePadding.value * 2f + NavItemSpacing.value * (NAV_ITEM_COUNT - 1)) -
            dpPx(NavItemMinWidth.value * NAV_ITEM_COUNT) - dpPx(NavLabelGap.value)
        ).coerceAtLeast(1f)

    fun probe(
        role: TextFitRole,
        text: String,
        style: TextStyle,
        availableWidthPx: Float,
    ) = TextFitProbe(
        role = role,
        text = text,
        widthAtBasePx = measureWidth(text, style),
        availableWidthPx = availableWidthPx,
    )

    return buildList {
        titleTexts.forEach { add(probe(TextFitRole.TITLE, it, titleStyle, titleAvailable)) }
        tabTexts.forEach { add(probe(TextFitRole.TAB, it, tabStyle, tabAvailable)) }
        buttonTexts.forEach { add(probe(TextFitRole.BUTTON, it, buttonStyle, buttonAvailable)) }
        compactButtonTexts.forEach {
            add(probe(TextFitRole.BUTTON, it, compactButtonStyle, compactButtonAvailable))
        }
        navTexts.forEach { add(probe(TextFitRole.NAV_BAR, it, navStyle, navAvailable)) }
    }
}

@Composable
private fun rememberTextScaleTitles(): List<String> = listOf(
    stringResource(R.string.settings_title),
    stringResource(R.string.charts_title),
    stringResource(R.string.history_title),
    stringResource(R.string.pending_title),
    stringResource(R.string.rules_title),
    stringResource(R.string.onboarding_title),
    stringResource(R.string.appearance_title),
    stringResource(R.string.settings_label_connection),
    stringResource(R.string.settings_scrobble_title),
    stringResource(R.string.settings_apps_title),
    stringResource(R.string.settings_screens_title),
    stringResource(R.string.settings_group_data),
    stringResource(R.string.settings_about_title),
    stringResource(R.string.rules_editor_new),
    stringResource(R.string.rules_editor_edit),
    stringResource(R.string.detail_artist_title),
    stringResource(R.string.detail_track_title),
    stringResource(R.string.detail_album_title),
)

@Composable
private fun rememberTextScaleTabs(): List<String> = listOf(
    stringResource(R.string.settings_section_server),
    stringResource(R.string.settings_tab_headers),
    stringResource(R.string.settings_tab_session),
    stringResource(R.string.settings_tab_theme),
    stringResource(R.string.settings_tab_background),
    stringResource(R.string.settings_tab_bar),
    stringResource(R.string.settings_tab_cache),
    stringResource(R.string.settings_tab_backup),
    stringResource(R.string.settings_apps_tab_allowed),
    stringResource(R.string.settings_apps_tab_blocked),
    stringResource(R.string.rules_tab_rules),
    stringResource(R.string.rules_tab_presets),
    stringResource(R.string.rules_tab_tester),
    stringResource(R.string.appearance_color_dynamic),
    stringResource(R.string.appearance_color_brand),
    stringResource(R.string.appearance_theme_system),
    stringResource(R.string.appearance_theme_light),
    stringResource(R.string.appearance_theme_dark),
    stringResource(R.string.appearance_shapes_subtle),
    stringResource(R.string.appearance_shapes_balanced),
    stringResource(R.string.appearance_shapes_bold),
    stringResource(R.string.appearance_motion_expressive),
    stringResource(R.string.appearance_motion_standard),
    stringResource(R.string.appearance_haptics_none),
    stringResource(R.string.appearance_haptics_subtle),
    stringResource(R.string.appearance_haptics_normal),
    stringResource(R.string.appearance_custom_palette_tonal_spot),
    stringResource(R.string.appearance_custom_palette_vibrant),
    stringResource(R.string.appearance_custom_palette_expressive),
    stringResource(R.string.appearance_custom_palette_fruit_salad),
    stringResource(R.string.appearance_custom_palette_rainbow),
    stringResource(R.string.appearance_custom_palette_monochrome),
    stringResource(R.string.appearance_custom_contrast_low),
    stringResource(R.string.appearance_custom_contrast_medium),
    stringResource(R.string.appearance_custom_contrast_high),
    stringResource(R.string.appearance_ambient_off),
    stringResource(R.string.appearance_ambient_subtle),
    stringResource(R.string.appearance_ambient_normal),
    stringResource(R.string.appearance_festive_auto),
    stringResource(R.string.appearance_festive_on),
    stringResource(R.string.appearance_festive_off),
    stringResource(R.string.appearance_ambient_rotation_clockwise),
    stringResource(R.string.appearance_ambient_rotation_counterclockwise),
    stringResource(R.string.appearance_ambient_rotation_alternating),
    stringResource(R.string.settings_nav_style_capsule),
    stringResource(R.string.settings_nav_style_legacy),
    stringResource(R.string.settings_nav_tone_tonal),
    stringResource(R.string.settings_nav_tone_primary),
    stringResource(R.string.settings_nav_tone_secondary),
    stringResource(R.string.settings_nav_labels_auto),
    stringResource(R.string.settings_nav_labels_always),
    stringResource(R.string.settings_nav_labels_active_only),
    stringResource(R.string.settings_nav_labels_never),
    stringResource(R.string.settings_import_replace),
    stringResource(R.string.settings_import_merge),
)

@Composable
private fun rememberTextScaleButtons(): List<String> = listOf(
    stringResource(R.string.settings_export),
    stringResource(R.string.settings_data_queue_clear),
    stringResource(R.string.settings_data_cache_clear),
    stringResource(R.string.settings_import),
    stringResource(R.string.settings_pending_export),
    stringResource(R.string.settings_pending_import),
    stringResource(R.string.settings_test),
    stringResource(R.string.settings_save),
    stringResource(R.string.settings_profiles_add),
    stringResource(R.string.settings_admin_login),
    stringResource(R.string.settings_header_add),
    stringResource(R.string.settings_basic_add),
    stringResource(R.string.rules_save),
    stringResource(R.string.rules_apps_save),
    stringResource(R.string.pending_retry_all),
    stringResource(R.string.appearance_custom_random),
)
